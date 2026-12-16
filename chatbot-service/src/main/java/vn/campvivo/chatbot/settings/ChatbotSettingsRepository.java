package vn.campvivo.chatbot.settings;

import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import vn.campvivo.chatbot.common.util.Times;

import java.time.OffsetDateTime;

/** Bảng 1 dòng `chatbot_settings` (D-55). */
@Repository
public class ChatbotSettingsRepository {

    public record Settings(boolean enabled, OffsetDateTime updatedAt) {}

    private static final RowMapper<Settings> MAPPER =
            (rs, i) -> new Settings(rs.getBoolean("enabled"), Times.vn(rs, "updated_at"));

    private final JdbcClient jdbc;

    public ChatbotSettingsRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public Settings get() {
        return jdbc.sql("SELECT enabled, updated_at FROM chatbot_settings WHERE id = 1").query(MAPPER).single();
    }

    public Settings updateEnabled(boolean enabled, long adminId) {
        return jdbc.sql("""
                        UPDATE chatbot_settings SET enabled = ?, updated_by = ?, updated_at = now()
                        WHERE id = 1 RETURNING enabled, updated_at
                        """)
                .params(enabled, adminId)
                .query(MAPPER).single();
    }
}
