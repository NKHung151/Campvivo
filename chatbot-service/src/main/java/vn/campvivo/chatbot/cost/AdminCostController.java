package vn.campvivo.chatbot.cost;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.campvivo.chatbot.common.dto.ApiResponse;
import vn.campvivo.chatbot.cost.OpenAiCostService.CostReport;

/** Chi phí OpenAI thật theo ngày cho dashboard — api.md 4.13 (D-55). Quyền ADMIN (SecurityConfig). */
@RestController
public class AdminCostController {

    private final OpenAiCostService service;

    public AdminCostController(OpenAiCostService service) {
        this.service = service;
    }

    @GetMapping("/api/admin/chatbot/costs")
    public ApiResponse<CostReport> costs(@RequestParam(required = false) String from,
                                         @RequestParam(required = false) String to) {
        return ApiResponse.of(service.dailyCosts(from, to));
    }
}
