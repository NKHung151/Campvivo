# Plan: chatbot — chi phí OpenAI trên dashboard, bật/tắt chatbot, key trong `.env`

Nhánh `feature/chatbot-admin` (từ `origin/dev`). Quyết định: D-55 (`docs/99-ghi-chu/decisions.md`).

## Mục tiêu
1. Dashboard admin (`/admin`) có thẻ "Chi phí OpenAI" — số tiền thật OpenAI tính, theo ngày / tháng / năm, cùng khoảng
   ngày với các số liệu khác. Lấy từ OpenAI Costs API (`GET /v1/organization/costs`, cần Admin key).
2. Góc trên bên phải thẻ đó: công tắc bật/tắt chatbot. Tắt → khách không thấy nút chat, chatbot-service từ chối tạo hội
   thoại / gửi tin (503 `CHATBOT_DISABLED`) → không phát sinh chi phí chat.
3. `OPENAI_API_KEY` (và `OPENAI_ADMIN_KEY`, `OPENAI_PROJECT_ID`) đặt ở `.env` gốc repo — chatbot-service tự nạp như backend.

## Thay đổi
- chatbot-service
  - `V3__chatbot_settings.sql`: bảng 1 dòng `chatbot_settings(id=1, enabled, updated_by, updated_at)`.
  - `settings/`: repository, service (`requireEnabled()`), `GET /api/chatbot/status` (công khai),
    `GET|PUT /api/admin/chatbot/settings` (ADMIN).
  - `cost/`: client gọi Costs API (phân trang, cache ngắn), `GET /api/admin/chatbot/costs?from&to` (ADMIN).
  - `ConversationController`: tạo hội thoại / gửi tin kiểm `requireEnabled()`.
  - `application.yml`: `spring.config.import` thêm `.env`; `app.chatbot.cost.*`.
  - Mã lỗi mới: `CHATBOT_DISABLED` (503), `OPENAI_COST_UNAVAILABLE` (502).
- frontend: `adminChatbotService` (settings, costs), `chatbotService.getStatus`, `ChatLauncher` ẩn khi tắt,
  `OpenAiCostCard` + `OpenAiCostChart` trong `DashboardView`.
- docs: api.md 4.13, database.md 3.24, tech-stack.md (cấu hình chatbot), decisions D-55, `.env.example`, README.

## Kiểm tra
- IT: bật/tắt + quyền, status công khai, 503 khi tắt; unit test client chi phí bằng `MockRestServiceServer`.
- `./scripts/agent-lint.sh`, `./scripts/agent-test.sh`.
