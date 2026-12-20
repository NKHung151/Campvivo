package vn.campvivo.chatbot.cost;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import vn.campvivo.chatbot.common.config.ChatbotProperties.Cost;
import vn.campvivo.chatbot.common.exception.BusinessException;
import vn.campvivo.chatbot.cost.OpenAiCostService.CostReport;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/** Client Costs API (D-55): gom theo ngày UTC, lấp ngày trống, phân trang, cache, lỗi key. */
class OpenAiCostServiceTest {

    private static final String BASE = "https://api.openai.test/v1";
    /** 2026-12-03 01:00 UTC */
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-03T01:00:00Z"), ZoneOffset.UTC);
    private static final long DEC_1 = 1796083200L; // 2026-12-01T00:00Z
    private static final long DEC_2 = DEC_1 + 86_400;
    private static final long DEC_4 = DEC_1 + 3 * 86_400;

    private MockRestServiceServer server;
    private RestClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = builder.build();
    }

    private OpenAiCostService service(String projectId, Duration cacheTtl) {
        return new OpenAiCostService(new Cost("sk-admin-test", projectId, BASE, Duration.ofSeconds(5), cacheTtl),
                client, CLOCK);
    }

    private static String bucket(long start, String... values) {
        StringBuilder results = new StringBuilder();
        for (String v : values) {
            if (!results.isEmpty()) results.append(',');
            results.append("""
                    {"object":"organization.costs.result","amount":{"value":%s,"currency":"usd"},
                     "line_item":null,"project_id":null}""".formatted(v));
        }
        return """
                {"object":"bucket","start_time":%d,"end_time":%d,"results":[%s]}"""
                .formatted(start, start + 86_400, results);
    }

    @Test
    void sumsPerUtcDayFillsMissingDaysAndClampsEndToTomorrow() {
        assertThat(DEC_1).isEqualTo(LocalDate.of(2026, 12, 1).atStartOfDay(ZoneOffset.UTC).toEpochSecond());
        server.expect(requestTo(org.hamcrest.Matchers.startsWith(BASE + "/organization/costs")))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("Authorization", "Bearer sk-admin-test"))
                .andExpect(queryParam("start_time", String.valueOf(DEC_1)))
                // to = 05/12 ở tương lai → end_time chỉ tới đầu ngày 04/12 (UTC)
                .andExpect(queryParam("end_time", String.valueOf(DEC_4)))
                .andExpect(queryParam("bucket_width", "1d"))
                .andExpect(queryParam("project_ids", "proj_abc"))
                .andRespond(withSuccess("""
                        {"object":"page","data":[%s,%s],"has_more":false,"next_page":null}"""
                        .formatted(bucket(DEC_1, "0.12", "0.03"), bucket(DEC_2)), MediaType.APPLICATION_JSON));

        CostReport report = service("proj_abc", Duration.ZERO).dailyCosts("2026-12-01", "2026-12-05");

        assertThat(report.configured()).isTrue();
        assertThat(report.currency()).isEqualTo("usd");
        assertThat(report.days()).hasSize(5);
        assertThat(report.days().get(0).amount()).isEqualByComparingTo("0.15");
        assertThat(report.days().get(1).amount()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(report.total()).isEqualByComparingTo("0.15");
        server.verify();
    }

    @Test
    void followsNextPageAndCaches() {
        server.expect(requestTo(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("page="))))
                .andRespond(withSuccess("""
                        {"object":"page","data":[%s],"has_more":true,"next_page":"page_2"}"""
                        .formatted(bucket(DEC_1, "1.5")), MediaType.APPLICATION_JSON));
        server.expect(queryParam("page", "page_2"))
                .andRespond(withSuccess("""
                        {"object":"page","data":[%s],"has_more":false,"next_page":null}"""
                        .formatted(bucket(DEC_2, "0.25")), MediaType.APPLICATION_JSON));

        OpenAiCostService service = service("", Duration.ofMinutes(5));
        CostReport first = service.dailyCosts("2026-12-01", "2026-12-02");
        CostReport cached = service.dailyCosts("2026-12-01", "2026-12-02");

        assertThat(first.total()).isEqualByComparingTo("1.75");
        assertThat(cached).isSameAs(first);
        server.verify();
    }

    @Test
    void invalidAdminKeyBecomesCostUnavailable() {
        server.expect(requestTo(org.hamcrest.Matchers.startsWith(BASE)))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED).contentType(MediaType.APPLICATION_JSON)
                        .body("{\"error\":{\"message\":\"bad key\"}}"));

        assertThatThrownBy(() -> service("", Duration.ZERO).dailyCosts("2026-12-01", "2026-12-02"))
                .isInstanceOfSatisfying(BusinessException.class, e -> {
                    assertThat(e.getErrorCode()).isEqualTo("OPENAI_COST_UNAVAILABLE");
                    assertThat(e.getMessage()).contains("OPENAI_ADMIN_KEY");
                });
    }

    @Test
    void rejectsBadRangeWithoutCallingOpenAi() {
        OpenAiCostService service = service("", Duration.ZERO);
        assertThatThrownBy(() -> service.dailyCosts("2025-01-01", "2026-12-01"))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo("VALIDATION_ERROR"));
        assertThatThrownBy(() -> service.dailyCosts("01/12/2026", "2026-12-02"))
                .isInstanceOf(BusinessException.class);
        server.verify();
    }
}
