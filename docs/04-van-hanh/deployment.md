# Deployment

> Điền khi nhóm chốt nền tảng deploy (vd. Render/Railway/VPS...). Tối thiểu cần ghi rõ:

- Nơi deploy backend, frontend, database.
- Biến môi trường cần cấu hình ở production (backend; KHÔNG đặt key nào có tiền tố `NEXT_PUBLIC_`): DB connection, `JWT_SECRET`,
  `VNP_TMN_CODE`, `VNP_HASH_SECRET`, `VNP_URL` (production VNPay khi chạy thật), `VNP_RETURN_URL=https://<frontend>/payment/vnpay-return`,
  `GHN_*` (production: `GHN_BASE_URL=https://online-gateway.ghn.vn` + token/shop production), SMTP, `CLOUDINARY_*`,
  `APP_CORS_ALLOWED_ORIGINS=https://<frontend>`, `APP_FRONTEND_URL`, `PORT` (nếu nền tảng cấp). Frontend: `NEXT_PUBLIC_API_URL`,
  `NEXT_PUBLIC_WS_URL`. (`MOMO_*` khi làm FR-27.) Danh sách key: `docs/02-ky-thuat/tech-stack.md`.
- VNPay: khai báo IPN URL `https://<backend>/api/vnpay/ipn` ở cổng merchant (đường xử lý chính khi deploy, D-28).
- Backend sau reverse proxy: đã bật `server.forward-headers-strategy=framework`; proxy phải gửi `X-Forwarded-For`, `X-Forwarded-Proto`.
- Chạy nhiều instance backend: job huỷ đơn quá hạn chạy ở mọi instance — an toàn (khoá đơn + kiểm lại trạng thái) nhưng lặp
  công việc; cân nhắc ShedLock nếu scale lớn.
- Reverse proxy phải hỗ trợ WebSocket (upgrade header) cho `/ws`.
- Quy trình deploy: tự động qua CI khi merge vào `main`, hay deploy thủ công.
- Domain/URL demo dùng khi báo cáo đồ án. Không seed tài khoản mẫu dev ở môi trường demo công khai.

## Chạy cả hệ thống bằng Docker (máy local / demo)
`docker-compose.full.yml` đóng gói web, backend, AI service, database và hộp thư giả. Không đổi `docker-compose.yml` (chỉ database +
mailpit cho lúc code); hai file dùng container và volume riêng.

1. Có file `.env` ở gốc repo (mẫu `.env.example`), tối thiểu `JWT_SECRET` (≥ 32 ký tự); chatbot cần `OPENAI_API_KEY`.
2. `docker compose -f docker-compose.full.yml up -d --build` — lần đầu vài phút; Docker cần khoảng 4 GB RAM lúc build, ~1,5 GB lúc chạy.
3. Mở http://localhost:3000. Backend 8080, AI service 8090, email http://localhost:8025, database 127.0.0.1:5434.
4. Database mới đã có sản phẩm / combo mẫu nhưng chưa có tài khoản: tạo theo mục tài khoản ở `local-development.md`, chạy SQL bằng
   `docker compose -f docker-compose.full.yml exec -T db psql -U campvivo -d campvivo`.

- Trùng cổng: đặt `WEB_PORT`, `BACKEND_PORT`, `CHATBOT_PORT`, `FULL_DB_PORT`, `MAILPIT_PORT` trong `.env`. Đổi cổng backend / AI service, hoặc
  `NEXT_PUBLIC_ZALO_PHONE` / `NEXT_PUBLIC_MESSENGER_ID`, phải build lại `web` vì các giá trị này ghi cứng lúc build.
- Dừng: `docker compose -f docker-compose.full.yml down` (giữ dữ liệu). Thêm `-v` sẽ XOÁ database.
- Image không chứa khoá: `.dockerignore` loại `.env` và `application-dev.yml`.
- Lên môi trường thật: bỏ `classpath:db/seed` ở `SPRING_FLYWAY_LOCATIONS`, đặt `FULL_DB_PASSWORD`, domain thật cho CORS và `NEXT_PUBLIC_*`.

## VPS (Ubuntu, Docker)
Thêm `docker-compose.vps.yml` lên trên `docker-compose.full.yml`: chỉ Caddy mở cổng 80/443 và tự lo HTTPS; `/be/*` → backend, `/ai/*` → AI
service, còn lại → web (`infra/vps/Caddyfile`). Database, backend, AI service không mở cổng ra ngoài.

- `.env` trên VPS thêm: `SITE_DOMAIN`, `FULL_DB_PASSWORD`, `JWT_SECRET` riêng (không dùng lại của máy dev).
- Chạy / cập nhật: `docker compose -f docker-compose.full.yml -f docker-compose.vps.yml up -d --build`. Build cần khoảng 4 GB RAM.
- Chưa có tên miền: dùng `<tên>.<IP-thay-chấm-bằng-gạch>.sslip.io`. Đổi tên miền: sửa `SITE_DOMAIN` rồi build lại `web`.
- IPN VNPay: `https://<SITE_DOMAIN>/be/api/vnpay/ipn`.
- Đổi mật khẩu mọi tài khoản mẫu trước khi mở cho người ngoài.

### Sao lưu DB trên VPS

`infra/vps/backup.sh` chạy 3 giờ 30 sáng mỗi ngày qua `/etc/cron.d/campvivo-backup` (bản `daily-*`) và trước mỗi lần deploy
(bản `truoc-deploy-*`), mỗi loại giữ 7 bản gần nhất
trong `/opt/campvivo/backup`. Các bản này nằm cùng máy với DB, nên thỉnh thoảng cần tải một bản về nơi khác.

### Tự động deploy khi merge vào master

`.github/workflows/deploy-vps.yml` chạy mỗi lần có code mới trên `master` (bỏ qua khi chỉ sửa tài liệu), hoặc chạy tay
ở tab Actions → deploy-vps → Run workflow. Nó gửi mã nguồn lên VPS qua SSH; trên VPS `infra/vps/deploy.sh`:

1. So với bản đang chạy để biết phần nào đổi (`backend`, `chatbot-service`, `frontend`; đổi compose hoặc `infra/` thì làm lại tất cả).
2. Sao lưu DB, giữ lại mã và image đang chạy.
3. Build lần lượt từng phần đổi, khởi động lại phần đó.
4. Chờ backend, AI healthy rồi gọi thử trang chủ, `/be/api/categories`, `/ai/api/chatbot/status` qua HTTPS.
   Lỗi ở bước build hoặc kiểm tra thì quay về bản trước và báo đỏ trên GitHub.

Migration DB đã chạy thì không quay ngược được; khi cần dùng bản `truoc-deploy-*` trong `/opt/campvivo/backup`.
Dữ liệu sửa ở máy local và khoá mới trong `.env` không tự lên VPS.

**Secret của repo** (Settings → Secrets and variables → Actions):

| Secret | Giá trị |
|---|---|
| `VPS_HOST` | IP của VPS |
| `VPS_SSH_KEY` | khoá riêng dùng để deploy (cả nội dung file, kể cả dòng BEGIN/END) |
| `VPS_KNOWN_HOSTS` | dòng khoá của VPS, lấy bằng `ssh-keygen -F <IP>` trên máy đã từng SSH vào |

Khoá công khai tương ứng nằm trong `/root/.ssh/authorized_keys` của VPS dạng
`restrict,command="/opt/campvivo/infra/vps/deploy.sh" ssh-ed25519 ...`: khoá này chỉ chạy được việc deploy.
Thiếu secret thì workflow bỏ qua, không báo lỗi. Ai merge được vào `master` là thay đổi được web thật.
