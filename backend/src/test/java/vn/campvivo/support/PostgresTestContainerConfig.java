package vn.campvivo.support;

import org.springframework.boot.test.util.TestPropertyValues;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Dùng PostgreSQL thật qua Testcontainers cho test liên quan transaction/locking —
 * theo .agents/rules/testing.md: KHÔNG mock DB cho các test này.
 * Đăng ký trong test bằng @ContextConfiguration(initializers = PostgresTestContainerConfig.class)
 * hoặc @DynamicPropertySource tương đương.
 */
public class PostgresTestContainerConfig
        implements ApplicationContextInitializer<ConfigurableApplicationContext> {

    static final PostgreSQLContainer<?> POSTGRES =
            // Cùng image với docker-compose.yml: PostgreSQL 16 + pgvector (D-48)
            new PostgreSQLContainer<>(DockerImageName.parse("pgvector/pgvector:pg16")
                    .asCompatibleSubstituteFor("postgres"))
                    .withDatabaseName("campvivo_test")
                    .withUsername("campvivo")
                    .withPassword("campvivo")
                    // Mỗi context test được cache giữ một pool riêng (5 kết nối, xem bên dưới); số lớp test tăng dần nên 100 kết
                    // nối mặc định không đủ ("too many clients already" ở các lớp chạy cuối).
                    .withCommand("postgres", "-c", "max_connections=200");

    static {
        POSTGRES.start();
    }

    @Override
    public void initialize(ConfigurableApplicationContext context) {
        TestPropertyValues.of(
                "spring.datasource.url=" + POSTGRES.getJdbcUrl(),
                "spring.datasource.username=" + POSTGRES.getUsername(),
                "spring.datasource.password=" + POSTGRES.getPassword(),
                // Mỗi lớp test tích hợp có Spring context riêng và được giữ trong cache tới hết lần chạy; mặc định mỗi context
                // giữ 10 kết nối nên cả bộ test vượt max_connections (100) của PostgreSQL ("too many clients already").
                "spring.datasource.hikari.maximum-pool-size=5",
                // Context test được cache vẫn chạy job theo lịch trên DB dùng chung: job công bố khuyến mãi của lớp này có thể
                // gửi VOUCHER_NEW cho khách của lớp đang chạy. Test của job gọi announceDue() trực tiếp.
                "app.notification.announce-job-delay=1h"
        ).applyTo(context.getEnvironment());
    }
}
