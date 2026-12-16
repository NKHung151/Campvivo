# Tech Stack

| Thành phần | Công nghệ | Ghi chú |
|---|---|---|
| Backend | Java 17 + Spring Boot 3.5.16 (Web, Data JPA, Security, Validation, WebSocket, Mail) | REST API `/api` + STOMP `/ws`. Swagger: springdoc 2.8.17 (D-48) |
| Frontend | Next.js 14 (App Router) + React 18 + TypeScript | SSR trang public, CSR giỏ hàng/checkout/tài khoản/admin |
| HTTP client FE | axios (`services/apiClient.ts`) | |
| Realtime FE | `@stomp/stompjs` + `sockjs-client` | Thông báo, chat hỗ trợ |
| Database | PostgreSQL 16 + pgvector (image `pgvector/pgvector:pg16`) | Flyway cho migration; pgvector cho chatbot (D-48) |
| Auth | JWT HS256 (jjwt) + BCrypt | Stateless, `token_version` để thu hồi (D-11) |
| OTP / Email | Spring Boot Mail (SMTP) + Thymeleaf template | OTP gửi đồng bộ; email nghiệp vụ `@Async` sau commit |
| Thanh toán | VNPay sandbox + COD | IPN idempotent; MoMo giai đoạn sau qua `PaymentGateway` (D-08) |
| Vận chuyển | GHN staging (`dev-online-gateway.ghn.vn`) qua `RestClient` | Địa chỉ 3 cấp, phí ship, vận đơn (D-27); chỉ backend gọi GHN |
| Lưu trữ ảnh | Cloudinary | Upload qua backend (`/admin/uploads/images`) |
| Sanitize HTML | OWASP Java HTML Sanitizer | Mô tả sản phẩm, nội dung bài viết |
| Biểu đồ | Recharts | Dashboard |
| Giao diện admin | Ant Design 5 (`antd` 5.29.3, `@ant-design/icons` 5.6.1, `@ant-design/nextjs-registry` 1.3.0) | Chỉ nạp trong root layout `(admin)` (D-18) |
| Soạn thảo nội dung (admin) | TipTap 3.31.3 (`@tiptap/react`, `@tiptap/starter-kit`, `@tiptap/extension-image`, `@tiptap/extensions`, `@tiptap/pm`, `@tiptap/core`) | Mô tả sản phẩm (sau này: nội dung bài viết). Xuất HTML; ảnh chèn vào tải lên Cloudinary; backend vẫn làm sạch bằng `HtmlSanitizer` |
| CSS storefront | CSS thuần `styles/shop/*` (chỉ nạp trong root layout `(store)`) | Không SCSS; Tailwind có trong package.json nhưng chưa dùng |
| Chatbot AI (FR-28) | `chatbot-service`: Spring Boot 3.5.16 + Spring AI 1.1.8 (OpenAI chat + `text-embedding-3-small`, Tika/PDF document reader) + pgvector | Service riêng cổng 8090, dùng chung DB (D-49). Key OpenAI: env `OPENAI_API_KEY` |
| CI | GitHub Actions | Build + lint khi tạo PR vào `dev`/`main` |
| Test backend | JUnit 5 + Spring Boot Test + Testcontainers (PostgreSQL thật) | Bắt buộc cho transaction/locking |
| Test frontend | ESLint + `next build`; e2e (Playwright) cho luồng mua hàng nếu kịp | |

## Cấu hình (`application.yml`, biến môi trường cho secret)
| Key | Mặc định | Ý nghĩa |
|---|---|---|
| `app.jwt.secret` / `app.jwt.ttl` | env `JWT_SECRET` / `24h` | |
| `app.otp.ttl` / `app.otp.max-attempts` / `app.otp.resend-interval` | `10m` / `5` / `60s` | BR-11 |
| `app.order.payment-timeout` | `15m` | BR-3 |
| `app.return.window-days` | `7` | BR-9 |
| `app.shipping.free-threshold` | `1000000` | Miễn phí ship từ ngưỡng này (D-27, thay D-17) |
| `app.ghn.token` / `shop-id` / `base-url` / `from-district-id` / `from-ward-code` / `service-type-id` / `default-weight` | env `GHN_*` | D-27. `default-weight` = gram mỗi món |
| `app.ghn.parcel-length` / `parcel-width` / `parcel-height` / `required-note` / `master-data-cache-ttl` / `timeout` | `20` / `15` / `10` (cm) / `CHOXEMHANGKHONGTHU` / `12h` / `10s` | D-27 |
| `app.inventory.low-stock-threshold` | `5` | FR-08; cũng là ngưỡng thông báo `LOW_STOCK` (D-44) |
| `app.notification.announce-job-delay` | `60s` | Chu kỳ job công bố voucher / chiến dịch (D-45) |
| `app.notification.fan-out-batch-size` | `500` | Số dòng `notifications` mỗi lô khi gửi cho nhiều người (D-42) |
| `app.vnpay.tmn-code` / `hash-secret` / `pay-url` / `return-url` / `ipn-url` | env `VNP_TMN_CODE`, `VNP_HASH_SECRET`, `VNP_URL`, `VNP_RETURN_URL`, `VNP_IPN_URL` | D-28. `return-url` = trang frontend `/payment/vnpay-return` |
| `app.vnpay.locale` / `order-type` | `vn` / `other` | Tham số `vnp_Locale`, `vnp_OrderType` |
| `app.order.timeout-job-delay` | `60s` | Chu kỳ job huỷ đơn quá hạn (BR-3) |
| `app.ghn.auto-create-shipment` | env `GHN_AUTO_CREATE_SHIPMENT`, mặc định `true` | Tự tạo vận đơn GHN khi đơn CONFIRMED (D-28) |
| `app.mail.from` / `app.mail.from-name` | `no-reply@campvivo.local` / `Campvivo` | Người gửi email OTP/thông báo |
| `spring.mail.*` (env `SMTP_HOST`, `SMTP_PORT`, `SMTP_USERNAME`, `SMTP_PASSWORD`, `SMTP_AUTH`, `SMTP_STARTTLS`) | `localhost`, `1025`, rỗng, rỗng, `false`, `false` | Mặc định trỏ Mailpit (docker compose). Gmail: `smtp.gmail.com`, `587`, `SMTP_AUTH` và `SMTP_STARTTLS` = `true`. Timeout kết nối 5 giây, đọc/ghi 10 giây |
| `app.cors.allowed-origins` | env `APP_CORS_ALLOWED_ORIGINS`, mặc định `http://localhost:3000` | Nhiều origin cách nhau dấu phẩy |
| `app.frontend-url` | env `APP_FRONTEND_URL`, mặc định `http://localhost:3000` | Link trong email |
| `server.port` / `server.forward-headers-strategy` | env `PORT` (8080) / `framework` | Sau reverse proxy lấy IP thật (vnp_IpAddr) |

Biến môi trường mẫu: `.env.example` (không commit giá trị thật). Backend tự nạp file `.env` ở gốc repo
(`spring.config.import: optional:file:../.env[.properties]`); biến môi trường của hệ điều hành vẫn được ưu tiên. Giá trị
chuỗi `GHN_*` viết trong nháy (`KEY="..."`) được tự bỏ nháy; giá trị số (`GHN_FROM_DISTRICT_ID`...) không để trong nháy. Biến `MOMO_*` để trống đến khi làm FR-27.

### Cấu hình `chatbot-service` (`chatbot-service/src/main/resources/application.yml`, D-49)
| Key | Mặc định | Ý nghĩa |
|---|---|---|
| `spring.ai.openai.api-key` | env `OPENAI_API_KEY` | Bắt buộc khi chạy thật; test dùng model giả |
| `spring.ai.openai.chat.options.model` | env `OPENAI_CHAT_MODEL`, mặc định `gpt-4.1-mini` | Đổi model không cần sửa code |
| `spring.ai.openai.embedding.options.model` | `text-embedding-3-small` | 1536 chiều — đổi model phải đổi cột `vector(1536)` và nạp lại |
| `app.jwt.secret` / `app.cors.allowed-origins` | env `JWT_SECRET` / `http://localhost:3000` | Giống backend |
| `app.chatbot.message-max-length` | `1000` | Ký tự mỗi tin của khách |
| `app.chatbot.history-size` | `20` | Số tin gần nhất gửi kèm cho model |
| `app.chatbot.history-max-chars` | `8000` | Tổng ký tự lịch sử gửi kèm tối đa; vượt thì bỏ cặp hỏi–đáp cũ nhất, luôn giữ cặp mới nhất (D-53) |
| `app.chatbot.max-tool-calls` | `5` | Số lượt gọi tool tối đa mỗi câu hỏi |
| `app.chatbot.rate-limit.per-minute` / `per-day` | `20` / `200` | Mỗi khách |
| `app.chatbot.knowledge.max-file-size` | `10MB` | |
| `app.chatbot.knowledge.chunk-size` | `600` | Token mỗi đoạn |
| `app.chatbot.knowledge.chunk-overlap` | `100` | Token đuôi đoạn trước ghép vào đầu đoạn sau (trọn câu); 0 = tắt. Nên < chunk-size / 2 |
| `app.chatbot.knowledge.top-k` / `similarity-threshold` | `5` / `0.3` | Truy hồi tài liệu (độ giống cosine; xem điểm ở "Hỏi thử" để chỉnh) |
| `app.chatbot.embedding.enabled` / `refresh-interval` | `true` / `10m` | Job embed lại sản phẩm/combo đã đổi (chạy khi khởi động rồi lặp theo chu kỳ) |
| `app.chatbot.catalog.min-relevance` / `relevance-pool` | `0.3` / `40` | Tìm sản phẩm theo câu tìm: điểm liên quan tối thiểu (0..1) và số mẫu liên quan nhất được giữ trước khi sắp xếp (D-51) |
| `app.chatbot.cost.admin-key` | env `OPENAI_ADMIN_KEY`, mặc định trống | Admin key OpenAI (`sk-admin-…`) cho Costs API — dashboard xem chi phí thật (D-55). Trống → dashboard báo chưa cấu hình |
| `app.chatbot.cost.project-id` | env `OPENAI_PROJECT_ID`, mặc định trống | Chỉ tính chi phí 1 project OpenAI; trống = cả tổ chức |
| `app.chatbot.cost.timeout` / `cache-ttl` | `20s` / `5m` | Thời gian chờ OpenAI; giữ kết quả theo khoảng ngày (0 = không cache) |

Chatbot-service tự nạp file `.env` ở gốc repo giống backend (`spring.config.import:
optional:file:../.env[.properties]`, D-55): đặt `OPENAI_API_KEY`, `OPENAI_ADMIN_KEY` ở đó. `application-dev.yml` (không
commit, mẫu `application-dev.yml.example`) chỉ còn datasource và `app.jwt.secret`; KHÔNG đặt
`spring.ai.openai.api-key` trong đó (sẽ đè giá trị ở `.env`) — xem `chatbot-service/README.md`.

Lý do các lựa chọn: `docs/99-ghi-chu/decisions.md`.
