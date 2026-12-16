package vn.campvivo.chatbot.settings;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import vn.campvivo.chatbot.support.IntegrationTest;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Bật/tắt chatbot (D-55): chỉ ADMIN đổi; trạng thái công khai; tắt → không tạo hội thoại / gửi tin. */
class ChatbotSettingsIT extends IntegrationTest {

    private static final String SETTINGS = "/api/admin/chatbot/settings";
    private static final String STATUS = "/api/chatbot/status";
    private static final String CHAT = "/api/chatbot/conversations";

    @AfterEach
    void enableAgain() {
        jdbc.sql("UPDATE chatbot_settings SET enabled = true WHERE id = 1").update();
    }

    @Test
    void statusIsPublicAndEnabledByDefault() throws Exception {
        mvc.perform(get(STATUS)).andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.enabled").value(true));
    }

    @Test
    void onlyAdminCanReadOrChangeSettings() throws Exception {
        long customer = createUser("CUSTOMER");
        long employee = createUser("EMPLOYEE");
        mvc.perform(get(SETTINGS)).andExpect(status().isUnauthorized());
        mvc.perform(get(SETTINGS).header("Authorization", bearer(customer))).andExpect(status().isForbidden());
        mvc.perform(put(SETTINGS).header("Authorization", bearer(employee))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"enabled\":false}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminDisablesThenChatIsRejectedAndEnablesAgain() throws Exception {
        long admin = createUser("ADMIN");
        long customer = createUser("CUSTOMER");
        String conversationId = com.jayway.jsonpath.JsonPath.read(
                mvc.perform(post(CHAT).header("Authorization", bearer(customer)))
                        .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString(),
                "$.data.id");

        mvc.perform(put(SETTINGS).header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"enabled\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.enabled").value(false))
                .andExpect(jsonPath("$.data.updatedAt").exists());
        mvc.perform(get(STATUS)).andExpect(jsonPath("$.data.enabled").value(false));

        mvc.perform(post(CHAT).header("Authorization", bearer(customer)))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.errorCode").value("CHATBOT_DISABLED"));
        mvc.perform(post(CHAT + "/" + conversationId + "/messages").header("Authorization", bearer(customer))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"content\":\"Xin chào\"}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.errorCode").value("CHATBOT_DISABLED"));
        // Lịch sử vẫn xem được
        mvc.perform(get(CHAT).header("Authorization", bearer(customer))).andExpect(status().isOk());

        mvc.perform(put(SETTINGS).header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"enabled\":true}"))
                .andExpect(jsonPath("$.data.enabled").value(true));
        mvc.perform(post(CHAT).header("Authorization", bearer(customer))).andExpect(status().isCreated());
    }

    @Test
    void missingEnabledIsValidationError() throws Exception {
        long admin = createUser("ADMIN");
        mvc.perform(put(SETTINGS).header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
    }

    @Test
    void costsWithoutAdminKeyReportNotConfigured() throws Exception {
        long admin = createUser("ADMIN");
        mvc.perform(get("/api/admin/chatbot/costs?from=2026-12-01&to=2026-12-07")
                        .header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.configured").value(false));
        mvc.perform(get("/api/admin/chatbot/costs?from=2026-12-07&to=2026-12-01")
                        .header("Authorization", bearer(admin)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
        long customer = createUser("CUSTOMER");
        mvc.perform(get("/api/admin/chatbot/costs?from=2026-12-01&to=2026-12-07")
                        .header("Authorization", bearer(customer)))
                .andExpect(status().isForbidden());
    }
}
