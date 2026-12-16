# chatbot-service — Chatbot AI Campvivo (FR-28)

Service Spring Boot riêng (cổng **8090**) dùng **chung database `campvivo`** với backend: chỉ đọc sản phẩm, combo, danh
mục, user; chỉ ghi các bảng `chatbot_*`. Quyết định và lý do: `docs/99-ghi-chu/decisions.md` D-48, D-49. API:
`docs/02-ky-thuat/api.md` mục 4.13. Bảng: `docs/02-ky-thuat/database.md` mục 3.24.

- Spring Boot 3.5.16, Spring AI 1.1.8 (OpenAI chat + `text-embedding-3-small`), PostgreSQL 16 + pgvector.
- Chat chỉ cho **CUSTOMER** (JWT do backend cấp, chung `JWT_SECRET`); quản lý tài liệu chỉ **ADMIN**.
- Model không viết SQL: chỉ gọi tool có tham số (`tools/`), giá/tồn kho luôn lấy từ DB. Tư vấn combo tính bằng code
  (`advisor/TripAdvisorService`), mẫu nhu cầu ở `src/main/resources/chatbot/trip-templates.yml`.

## Chạy local

1. **PostgreSQL có pgvector**: `docker compose up -d` ở thư mục gốc (image `pgvector/pgvector:pg16`).
2. **Backend chạy trước** (tạo bảng + seed): xem `docs/04-van-hanh/local-development.md`.
3. **Cấu hình**: copy `src/main/resources/application-dev.yml.example` thành `application-dev.yml` (không commit), điền:
   - `app.jwt.secret` — **giống hệt** `app.jwt.secret` của backend;
   - OpenAI key: điền `OPENAI_API_KEY` trong file `.env` ở **gốc repo** (copy từ `.env.example`) — chatbot-service tự
     nạp file này như backend (D-55). Đừng đặt `spring.ai.openai.api-key` trong `application-dev.yml` (sẽ đè `.env`).
     Đổi model: `OPENAI_CHAT_MODEL`.
   - Chi phí OpenAI trên dashboard admin (tuỳ chọn): `OPENAI_ADMIN_KEY` = Admin key `sk-admin-…` (chủ tổ chức OpenAI
     tạo ở https://platform.openai.com/settings/organization/admin-keys), `OPENAI_PROJECT_ID` để chỉ tính 1 project.
4. **Chạy**: `cd chatbot-service` rồi `mvn spring-boot:run` (lần đầu Flyway tạo bảng `chatbot_*`, lịch sử ở
   `flyway_schema_history_chatbot`). Swagger: http://localhost:8090/swagger-ui.html.
5. **Frontend**: `NEXT_PUBLIC_CHATBOT_API_URL=http://localhost:8090/api` (mặc định đã đúng). Đăng nhập tài khoản
   khách → nút "Hỏi trợ lý" góc phải storefront. Admin → menu **Chatbot AI → Tài liệu cho chatbot**; thẻ **Chi phí
   OpenAI** trên Dashboard có công tắc bật/tắt chatbot.

Không có `OPENAI_API_KEY` app vẫn chạy: chat trả sự kiện lỗi `AI_UNAVAILABLE`, tài liệu tải lên báo `FAILED` (nạp lại
sau khi có key); tìm sản phẩm vẫn chạy bằng chữ.

## Tài liệu mẫu để demo

`sample-docs/` có 3 tài liệu Markdown (đổi trả/bảo hành, giao hàng/thanh toán, hướng dẫn chọn đồ) — nội dung MẪU khớp
cấu hình hiện tại; tải lên ở trang admin.

Đoạn tài liệu có chồng lấn (`app.chatbot.knowledge.chunk-overlap`) và vector có kèm tiêu đề tài liệu từ 2026-12-11.
Tài liệu đã nạp trước đó vẫn dùng được; muốn áp dụng thì bấm **"Nạp lại"** từng tài liệu ở trang admin (không tự nạp lại
hàng loạt lúc khởi động để khỏi tốn hạn mức OpenAI). Đổi tiêu đề tài liệu cũng cần "Nạp lại".

## Test

```bash
mvn test        # hoặc ./scripts/agent-test.sh ở thư mục gốc
```

Testcontainers (`pgvector/pgvector:pg16`, cần Docker) chạy **migration + seed thật của backend** rồi migration chatbot;
model AI là bản giả (`src/test/.../support/Fake*Model`) nên không cần key, không tốn tiền.

## Đánh giá với OpenAI thật

Khi backend + chatbot đang chạy có key và đã nạp `sample-docs/`:

```bash
node chatbot-service/eval/run-eval.mjs            # tài khoản mẫu customer@campvivo.local
EVAL_ONLY=7,11 node chatbot-service/eval/run-eval.mjs           # chỉ chạy câu 7, 11 → report-<ngày>-partial.md
CHATBOT_URL=http://localhost:8091/api node chatbot-service/eval/run-eval.mjs   # chạy trên bản chatbot khác cổng
```

Một lượt đủ 55 câu (một số câu hỏi 2–3 tin) tốn ~70 tin; chạy nhiều lượt trong ngày sẽ chạm giới hạn 200 tin/ngày của
tài khoản (eval chờ tới hôm sau) → chạy bản thử với `--app.chatbot.rate-limit.per-day=2000`. Xem tham số model gọi
tool: `--logging.level.vn.campvivo.chatbot.tools=DEBUG`.

30 câu (`eval/questions.json`: tư vấn chuyến đi, tra sản phẩm, hỏi tài liệu, hỏi lại khi thiếu thông tin, từ chối
ngoài phạm vi) → báo cáo `eval/report-<ngày>.md` (tỷ lệ đạt, thời gian, token, số tiền cần xem lại).

## Cấu trúc

```
src/main/java/vn/campvivo/chatbot/
  conversation/   hội thoại, gửi tin dạng SSE, giới hạn tần suất
  tools/          tool cho model: tìm sản phẩm/combo, tư vấn chuyến đi, tra tài liệu
  advisor/        đánh giá combo lúc hỏi (ComboFitAnalyzer) + chọn món trong ngân sách (TripAdvisorService)
  knowledge/      tài liệu: lưu, nạp nền (đọc PDF/DOCX/MD/TXT, chia đoạn, embed), truy hồi; admin/ = API admin
  catalog/        CatalogReadPort (chỉ đọc) + JdbcCatalogReader — khi gộp vào backend thay bằng service của catalog/combo
  embedding/      job embed sản phẩm/combo (chỉ embed lại khi đổi)
  security/       đọc JWT của backend (chép tạm logic JwtAuthenticationFilter — bỏ khi gộp)
  common/         ApiResponse, ErrorCode, GlobalExceptionHandler... (cùng format với backend)
```

Gộp vào backend sau này: `.agents/plans/active/chatbot-rag.md` task CB-30.
