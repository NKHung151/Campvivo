package vn.campvivo.chatbot.settings;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import vn.campvivo.chatbot.common.exception.BusinessException;
import vn.campvivo.chatbot.common.exception.ErrorCode;
import vn.campvivo.chatbot.settings.ChatbotSettingsRepository.Settings;

/**
 * Bật/tắt chatbot lúc chạy (D-55). Tắt → không tạo hội thoại, không gửi tin (không tốn tiền OpenAI cho chat).
 * Đọc thẳng DB mỗi lần (1 dòng theo khoá chính) để admin tắt là có hiệu lực ngay.
 */
@Service
public class ChatbotSettingsService {

    private static final Logger log = LoggerFactory.getLogger(ChatbotSettingsService.class);

    private final ChatbotSettingsRepository repository;

    public ChatbotSettingsService(ChatbotSettingsRepository repository) {
        this.repository = repository;
    }

    public Settings get() {
        return repository.get();
    }

    public boolean isEnabled() {
        return repository.get().enabled();
    }

    public Settings setEnabled(boolean enabled, long adminId) {
        Settings saved = repository.updateEnabled(enabled, adminId);
        log.info("Admin {} {} chatbot", adminId, enabled ? "bật" : "tắt");
        return saved;
    }

    /** Ném 503 `CHATBOT_DISABLED` khi admin đã tắt chatbot. */
    public void requireEnabled() {
        if (!isEnabled()) {
            throw new BusinessException(ErrorCode.CHATBOT_DISABLED);
        }
    }
}
