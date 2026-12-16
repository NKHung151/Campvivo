package vn.campvivo.chatbot.settings;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import vn.campvivo.chatbot.common.dto.ApiResponse;
import vn.campvivo.chatbot.security.CurrentUserId;
import vn.campvivo.chatbot.settings.ChatbotSettingsRepository.Settings;

import java.time.OffsetDateTime;

/**
 * Bật/tắt chatbot — api.md 4.13 (D-55). `/api/chatbot/status` công khai (widget storefront hỏi trước khi hiện nút
 * chat, kể cả khách chưa đăng nhập); `/api/admin/chatbot/settings` chỉ ADMIN (SecurityConfig).
 */
@RestController
public class ChatbotSettingsController {

    public record StatusResponse(boolean enabled) {}

    public record SettingsResponse(boolean enabled, OffsetDateTime updatedAt) {
        static SettingsResponse of(Settings s) {
            return new SettingsResponse(s.enabled(), s.updatedAt());
        }
    }

    public record UpdateSettingsRequest(@NotNull(message = "Vui lòng chọn bật hoặc tắt.") Boolean enabled) {}

    private final ChatbotSettingsService service;

    public ChatbotSettingsController(ChatbotSettingsService service) {
        this.service = service;
    }

    @GetMapping("/api/chatbot/status")
    public ApiResponse<StatusResponse> status() {
        return ApiResponse.of(new StatusResponse(service.isEnabled()));
    }

    @GetMapping("/api/admin/chatbot/settings")
    public ApiResponse<SettingsResponse> get() {
        return ApiResponse.of(SettingsResponse.of(service.get()));
    }

    @PutMapping("/api/admin/chatbot/settings")
    public ApiResponse<SettingsResponse> update(@Valid @RequestBody UpdateSettingsRequest request,
                                                @CurrentUserId Long adminId) {
        return ApiResponse.of(SettingsResponse.of(service.setEnabled(request.enabled(), adminId)));
    }
}
