package vn.campvivo.chatbot.cost;

import com.fasterxml.jackson.databind.JsonNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.UriComponentsBuilder;
import vn.campvivo.chatbot.common.config.ChatbotProperties;
import vn.campvivo.chatbot.common.config.ChatbotProperties.Cost;
import vn.campvivo.chatbot.common.exception.BusinessException;
import vn.campvivo.chatbot.common.exception.ErrorCode;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Chi phí OpenAI thật theo ngày cho dashboard admin (D-55): gọi `GET /organization/costs` (Costs API, cần Admin key),
 * gom theo ngày. OpenAI chia ngày theo **UTC** (bucket `1d`) nên `date` trong kết quả là ngày UTC.
 * Số liệu OpenAI cập nhật trễ (vài giờ) — hôm nay có thể chưa đủ.
 */
@Service
public class OpenAiCostService {

    public record DailyCost(LocalDate date, BigDecimal amount) {}

    /** `configured = false`: chưa đặt `OPENAI_ADMIN_KEY` — các trường còn lại rỗng. */
    public record CostReport(boolean configured, String currency, BigDecimal total, List<DailyCost> days) {}

    private record Cached(CostReport report, Instant expiresAt) {}

    private static final Logger log = LoggerFactory.getLogger(OpenAiCostService.class);
    /** Giống giới hạn "theo ngày" của dashboard. */
    static final int MAX_DAYS = 366;
    /** OpenAI cho tối đa 180 bucket `1d` mỗi trang. */
    private static final int PAGE_LIMIT = 180;
    private static final int MAX_PAGES = 10;
    private static final int MAX_CACHE_ENTRIES = 50;

    private final Cost cost;
    private final RestClient client;
    private final Clock clock;
    private final Map<String, Cached> cache = new ConcurrentHashMap<>();

    @Autowired
    public OpenAiCostService(ChatbotProperties props, RestClient.Builder builder, Clock clock) {
        this(props.chatbot().cost(), builder.requestFactory(requestFactory(props.chatbot().cost())).build(), clock);
    }

    /** Test truyền RestClient gắn MockRestServiceServer. */
    OpenAiCostService(Cost cost, RestClient client, Clock clock) {
        this.cost = cost;
        this.client = client;
        this.clock = clock;
    }

    private static SimpleClientHttpRequestFactory requestFactory(Cost cost) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(cost.timeout());
        factory.setReadTimeout(cost.timeout());
        return factory;
    }

    /** `from`, `to`: `YYYY-MM-DD` (gồm cả 2 đầu), tối đa {@value #MAX_DAYS} ngày. */
    public CostReport dailyCosts(String fromRaw, String toRaw) {
        LocalDate from = parseDate("from", fromRaw);
        LocalDate to = parseDate("to", toRaw);
        if (to.isBefore(from)) {
            throw invalid("to", "Ngày kết thúc phải từ ngày bắt đầu trở đi.");
        }
        if (ChronoUnit.DAYS.between(from, to) + 1 > MAX_DAYS) {
            throw invalid("to", "Chỉ xem được tối đa " + MAX_DAYS + " ngày.");
        }
        if (!cost.configured()) {
            return new CostReport(false, null, BigDecimal.ZERO, List.of());
        }

        String key = from + "/" + to;
        Instant now = clock.instant();
        Cached hit = cache.get(key);
        if (hit != null && hit.expiresAt().isAfter(now)) {
            return hit.report();
        }
        CostReport report = fetch(from, to);
        if (!cost.cacheTtl().isZero()) {
            if (cache.size() >= MAX_CACHE_ENTRIES) cache.clear();
            cache.put(key, new Cached(report, now.plus(cost.cacheTtl())));
        }
        return report;
    }

    private CostReport fetch(LocalDate from, LocalDate to) {
        long start = from.atStartOfDay(ZoneOffset.UTC).toEpochSecond();
        // end_time không vượt quá đầu ngày mai (UTC): khoảng có ngày tương lai vẫn hỏi được
        LocalDate tomorrow = LocalDate.ofInstant(clock.instant(), ZoneOffset.UTC).plusDays(1);
        LocalDate endDay = to.plusDays(1).isAfter(tomorrow) ? tomorrow : to.plusDays(1);
        long end = Math.max(start + 1, endDay.atStartOfDay(ZoneOffset.UTC).toEpochSecond());

        Map<LocalDate, BigDecimal> byDay = new TreeMap<>();
        String currency = null;
        String page = null;
        for (int i = 0; i < MAX_PAGES; i++) {
            JsonNode body = callApi(start, end, page);
            for (JsonNode bucket : body.path("data")) {
                LocalDate day = LocalDate.ofInstant(Instant.ofEpochSecond(bucket.path("start_time").asLong()),
                        ZoneOffset.UTC);
                for (JsonNode result : bucket.path("results")) {
                    JsonNode amount = result.path("amount");
                    if (!amount.path("value").isNumber()) continue;
                    byDay.merge(day, amount.path("value").decimalValue(), BigDecimal::add);
                    if (currency == null && amount.hasNonNull("currency")) {
                        currency = amount.path("currency").asText();
                    }
                }
            }
            page = body.path("has_more").asBoolean(false) ? body.path("next_page").asText(null) : null;
            if (page == null || page.isBlank()) break;
        }

        List<DailyCost> days = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
            BigDecimal amount = byDay.getOrDefault(d, BigDecimal.ZERO);
            days.add(new DailyCost(d, amount));
            total = total.add(amount);
        }
        return new CostReport(true, currency == null ? "usd" : currency, total, days);
    }

    private JsonNode callApi(long start, long end, String page) {
        try {
            UriComponentsBuilder uri = UriComponentsBuilder.fromUriString(cost.baseUrl() + "/organization/costs")
                    .queryParam("start_time", start)
                    .queryParam("end_time", end)
                    .queryParam("bucket_width", "1d")
                    .queryParam("limit", PAGE_LIMIT);
            if (!cost.projectId().isBlank()) uri.queryParam("project_ids", cost.projectId().strip());
            if (page != null) uri.queryParam("page", page);
            JsonNode body = client.get()
                    .uri(uri.encode().build().toUri())
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + cost.adminKey())
                    .retrieve()
                    .body(JsonNode.class);
            if (body == null) throw new RestClientException("Phản hồi rỗng");
            return body;
        } catch (RestClientResponseException e) {
            int status = e.getStatusCode().value();
            log.warn("OpenAI Costs API trả {}: {}", status, e.getResponseBodyAsString());
            String message = status == 401 || status == 403
                    ? "Admin key OpenAI không hợp lệ hoặc không đủ quyền xem chi phí (kiểm tra OPENAI_ADMIN_KEY)."
                    : ErrorCode.OPENAI_COST_UNAVAILABLE.getMessage();
            throw new BusinessException(ErrorCode.OPENAI_COST_UNAVAILABLE, message, Map.of("status", status));
        } catch (RestClientException e) {
            log.warn("Không gọi được OpenAI Costs API: {}", e.getMessage());
            throw new BusinessException(ErrorCode.OPENAI_COST_UNAVAILABLE);
        }
    }

    private static LocalDate parseDate(String field, String raw) {
        if (raw == null || raw.isBlank()) throw invalid(field, "Vui lòng chọn ngày.");
        try {
            return LocalDate.parse(raw.strip());
        } catch (DateTimeParseException e) {
            throw invalid(field, "Ngày phải có dạng YYYY-MM-DD.");
        }
    }

    private static BusinessException invalid(String field, String message) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        fieldErrors.put(field, message);
        return new BusinessException(ErrorCode.VALIDATION_ERROR, ErrorCode.VALIDATION_ERROR.getMessage(),
                Map.of("fieldErrors", fieldErrors));
    }
}
