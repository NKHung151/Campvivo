package vn.campvivo.chatbot.common.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.util.unit.DataSize;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;
import java.util.List;

/**
 * Cấu hình `app.*` của chatbot-service — docs/02-ky-thuat/tech-stack.md (mục cấu hình chatbot-service).
 * Secret (JWT) chỉ lấy từ biến môi trường / application-dev.yml.
 */
@Validated
@ConfigurationProperties("app")
public record ChatbotProperties(
        @Valid @DefaultValue Jwt jwt,
        @Valid @DefaultValue Cors cors,
        @Valid @DefaultValue Chatbot chatbot
) {

    /** Chung secret với backend; ≥ 32 ký tự (HS256). */
    public record Jwt(@Size(min = 32, message = "app.jwt.secret phải có ít nhất 32 ký tự") String secret) {}

    public record Cors(@NotEmpty @DefaultValue("http://localhost:3000") List<String> allowedOrigins) {}

    public record Chatbot(
            @Min(1) @DefaultValue("1000") int messageMaxLength,
            @Min(0) @DefaultValue("20") int historySize,
            /** Tổng ký tự lịch sử gửi kèm tối đa — vượt thì bỏ cặp hỏi–đáp cũ nhất (D-53). */
            @Min(500) @DefaultValue("8000") int historyMaxChars,
            @Min(1) @DefaultValue("5") int maxToolCalls,
            @Valid @DefaultValue RateLimit rateLimit,
            @Valid @DefaultValue Knowledge knowledge,
            @Valid @DefaultValue Embedding embedding,
            @Valid @DefaultValue Catalog catalog,
            @Valid @DefaultValue Cost cost
    ) {}

    /**
     * Chi phí OpenAI thật cho dashboard (D-55) — gọi Costs API bằng Admin key (`OPENAI_ADMIN_KEY`, khác key chat).
     * `adminKey` trống → dashboard báo "chưa cấu hình". `projectId` trống → cộng mọi project của tổ chức.
     */
    public record Cost(
            @DefaultValue("") String adminKey,
            @DefaultValue("") String projectId,
            @NotEmpty @DefaultValue("https://api.openai.com/v1") String baseUrl,
            @DefaultValue("20s") Duration timeout,
            /** Giữ kết quả theo khoảng ngày để tải lại dashboard không gọi OpenAI liên tục; 0 = không cache. */
            @DefaultValue("5m") Duration cacheTtl
    ) {
        public boolean configured() {
            return adminKey != null && !adminKey.isBlank();
        }
    }

    /**
     * Tìm sản phẩm theo câu tìm (D-51): chỉ giữ sản phẩm có điểm liên quan ≥ `minRelevance` (0..1, điểm = 0.7 × giống
     * embedding + 0.3 × giống chữ), tối đa `relevancePool` mẫu liên quan nhất, rồi mới sắp xếp theo yêu cầu.
     */
    public record Catalog(
            @DecimalMin("0.0") @DecimalMax("1.0") @DefaultValue("0.3") double minRelevance,
            @Min(1) @DefaultValue("40") int relevancePool
    ) {}

    public record RateLimit(@Min(1) @DefaultValue("20") int perMinute, @Min(1) @DefaultValue("200") int perDay) {}

    public record Knowledge(
            @DefaultValue("10MB") DataSize maxFileSize,
            @Min(100) @DefaultValue("600") int chunkSize,
            /** Token phần đuôi đoạn trước ghép vào đầu đoạn sau (B7); 0 = không chồng lấn. */
            @Min(0) @DefaultValue("100") int chunkOverlap,
            @Min(1) @DefaultValue("5") int topK,
            @DecimalMin("0.0") @DecimalMax("1.0") @DefaultValue("0.3") double similarityThreshold
    ) {}

    /** `enabled = false`: không chạy job embed sản phẩm/combo (test chạy tay). */
    public record Embedding(@DefaultValue("true") boolean enabled, @DefaultValue("10m") Duration refreshInterval) {}
}
