# Plan: Chatbot v2 — đồng bộ với `dev` mới nhất (A) và nâng chất lượng trả lời / tư vấn (B)

- **Ngày tạo:** 2026-11-29
- **Người/agent phụ trách:** Nguyen Nhu Khanh (+ Claude Code)
- **Tier:** 3 (FR-28) — tiếp nối `.agents/plans/active/chatbot-rag.md` (v1, commit `f41a7de`)
- **Nhánh:** `feature/chatbot-rag` (merge `origin/dev` @ `e27666c` vào)
- **Module backend liên quan:** `chatbot-service/` (catalog reader, tools, advisor, conversation, knowledge); backend chỉ
  đổi `pom.xml` / `CampvivoApplication` / test support (đã có ở v1 — D-48). Chỉ ĐỌC bảng của `catalog`, `combo`,
  `promotion`, `review`, `order`.
- **Module/feature frontend liên quan:** `(store)/layout.tsx`, `lib/errorMessages.ts`, `components/features/chatbot/`.

## Mục tiêu
- **A — Đồng bộ:** đưa nhánh chatbot lên code `dev` mới nhất (69 commit: biến thể, danh mục 2 cấp, khuyến mãi, đánh giá,
  đơn hàng…) mà chatbot vẫn chạy ĐÚNG: tư vấn chuyến đi theo cây danh mục mới, giá theo giá sau chiến dịch, docs không
  trùng số. Không thêm tính năng mới.
- **B — Chất lượng:** trả lời được các câu cơ bản đang sai (đắt/rẻ nhất, đếm, khoảng giá, theo thông số, bán chạy, đánh
  giá…), tư vấn combo nhiều bộ / ghép combo để rẻ hơn, sửa các lỗi luồng chat đã phân tích ngày 2026-11-28.

## Phạm vi (trong/ngoài)
- **Trong:** như Mục tiêu.
- **Ngoài:** bot thao tác giỏ/đơn thay khách; chuyển sang nhân viên (FR-26); tra đơn hàng của khách (cân nhắc sau B);
  gộp chatbot vào backend (CB-30 của v1); Spring Boot 4 / Spring AI 2; thay `@MockBean` ở test backend (chỉ cảnh báo).

## Kết quả kiểm tra trước khi lên plan (2026-11-29)
- Merge thử `origin/dev`: 5 file conflict chữ — `.agents/progress.md`, `docs/02-ky-thuat/api.md`,
  `docs/02-ky-thuat/tech-stack.md`, `frontend/src/app/(store)/layout.tsx`, `frontend/src/lib/errorMessages.ts`.
- Conflict ngữ nghĩa (git không báo):
  - `decisions.md`: dev đã dùng D-27 (GHN), D-28 (VNPay), tới D-47 → chatbot đổi D-27 → **D-48**, D-28 → **D-49**.
  - `api.md` mục 4.12 trùng (dev: shipping GHN) → chatbot thành **4.13**. `database.md` 3.24 không trùng.
  - Cây danh mục mới (D-38, seed V11): **27/34 slug** trong `chatbot/trip-templates.yml` không còn → slot rỗng, tư vấn
    báo "hết hàng". `balo-tui` thành nhóm cấp 1 (gồm vali). Không còn danh mục túi ngủ mùa đông.
  - Giá bán là giá sau chiến dịch (D-30, `Product.salePrice`); chatbot đang đọc `products.price`. Combo không có giá
    chiến dịch (chỉ sản phẩm).
- Boot 3.5.16 trên code `dev`: **661/661 test backend xanh** (1 skip do worktree thiếu `docs/`).

---

## Giai đoạn A — Đồng bộ với `dev`

### A1 — Merge `origin/dev` + giải conflict chữ
| File | Cách giải |
|---|---|
| `frontend/src/app/(store)/layout.tsx` | Giữ cả `chatbot.css` và `notification.css`; giữ `ChatLauncher` |
| `frontend/src/lib/errorMessages.ts` | Giữ mã chatbot + `REVIEW_HIDDEN` |
| `docs/02-ky-thuat/tech-stack.md` | Giữ bảng cấu hình chatbot-service + đoạn `.env` của dev (bỏ dòng `.env.example` trùng) |
| `docs/02-ky-thuat/api.md` | Bảng lỗi: giữ cả hai. Mục 4.12 shipping giữ nguyên, mục chatbot đổi thành 4.13 |
| `.agents/progress.md` | Giữ cả hai; mục chatbot 2026-10-25 xếp sau các mục 2026-11-* của dev |
- Kiểm tra thêm các file tự merge: `decisions.md`, `database.md`, `architecture.md`, `features.md`, `pages.md`,
  `docker-compose.yml`, `PostgresTestContainerConfig.java`, `frontend/src/lib/admin/nav.ts`.

### A2 — Đổi số quyết định và mục docs
- `decisions.md`: D-27 (Boot/pgvector) → D-48, D-28 (chatbot service) → D-49; đặt 2 mục lên đầu theo quy ước file.
- Sửa mọi tham chiếu `D-27`/`D-28` thuộc chatbot, `api.md 4.12` → `4.13` trong `chatbot-service/`, `frontend/src/`
  (chatbot), `backend/pom.xml`, `PostgresTestContainerConfig.java`, `docker-compose.yml`, `docs/`. KHÔNG đổi tham chiếu
  D-27/D-28 của GHN/VNPay. Kiểm bằng grep từng chỗ.

### A3 — `trip-templates.yml` theo cây danh mục mới
Bảng ánh xạ slot → danh mục mới (seed V11):
| Slot | Cũ | Mới |
|---|---|---|
| Lều | `leu-trai` | `leu` |
| Túi ngủ | `tui-ngu`, `do-du-lich-tui-ngu`, `do-leo-nui-tui-ngu` (bỏ `tui-ngu-tre-em`) | `tui-ngu` (trẻ em lọc bằng tên) |
| Đèn | `den-cam-trai`, `den-den-pin` | `den-trai`, `den-pin`, `den-doi-dau` |
| Bếp | `bep-cam-trai` (bỏ nhiên liệu, phụ kiện) | `bep` (nhiên liệu đã là `nhien-lieu`; bếp nướng lọc bằng tên cho trekking) |
| Đệm | `dem-chan-goi-vong` | `dem` |
| Ghế | `ban-ghe-cam-trai` (bỏ bàn/giá/giường) | `ghe` |
| Bàn | `ban-cam-trai` | `ban` |
| Giữ lạnh | `bao-quan-thuc-pham` (bỏ `da-gel`) | `bao-quan-thuc-pham` (đá gel lọc bằng tên) |
| Dụng cụ nấu | `dung-cu-nau-an` | `dung-cu-nau-an` |
| Balo | `balo-tui` (bỏ phụ kiện) | `balo` |
| Gậy | `gay-leo-nui` (bỏ phụ kiện) | `gay-leo-nui` |
| Áo mưa | `phu-kien-balo-tui`, `ao-mua-*` | `ao-mua` (+ che mưa balo nếu có danh mục — kiểm trên seed) |
| Nước | `*-dung-nuoc-loc-nuoc` | `binh-nuoc`, `dung-cu-dung-nuoc` |
| Tấm trải (picnic) | `tam-trai-tam-lot` | kiểm seed: sản phẩm tấm trải đang nằm ở danh mục nào (dự kiến `phu-kien-da-ngoai` hoặc `dem`) + `name-keywords` |
| Kính bơi / phao | `kinh-boi`, `phao-boi` | giữ |
| Túi chống nước | `do-chong-nuoc` | `tui-chong-nuoc` |
| Đồ bơi | `trang-phuc-boi` | `do-boi` |
- Thêm khả năng **loại theo từ khoá tên** (`exclude-name-keywords`, vd. "trẻ em", "đá gel", "nướng") thay cho loại
  theo danh mục con — `ResolvedSlot` + `TripTemplateProperties`.
- Mùa đông: bỏ `winter-categories`, thay bằng `winter-keywords` (tên/thông số chứa "mùa đông", "winter", nhiệt độ
  ≤ 5°C nếu đọc được) — `ResolvedSlot.isWinter`, `ComboFitAnalyzer`.
- Khi khởi động: log cảnh báo nếu slug trong template không có trong DB (để lần sau đổi danh mục phát hiện ngay).

### A4 — Giá sau chiến dịch cho sản phẩm (D-30)
- `JdbcCatalogReader`: thêm biểu thức `sale_price` (cùng công thức `Product.salePrice`) cho mọi query sản phẩm và
  thành phần combo; lọc `minPrice/maxPrice`, sắp xếp `PRICE_*` theo `sale_price`.
- `ProductCard`: thêm `salePrice` (giữ `price` = giá gốc); `ToolViews` trả cả giá gốc và giá bán + cờ đang giảm;
  `TripAdvisorService` tính tiền bằng giá bán; `ChatCard.price` = giá bán (thêm `originalPrice` nếu khác).
- Công thức chép từ backend → ghi rõ nguồn trong comment, thêm IT so sánh với `GET /products`-tương đương
  (chiến dịch PERCENTAGE và FIXED_AMOUNT, hết hạn, tắt).
- Docs: `api.md` 4.13 (`ChatCard`), `database.md` 3.24 (chatbot đọc thêm `discount_campaign*`), D-49.

### A5 — Test và kiểm tra tay
- Sửa test chatbot theo danh mục mới (`TripAdvisorServiceIT`, `ToolsIT`, `JdbcCatalogReaderIT`…) — test chạy migration
  + seed thật của backend (gồm V11).
- `./scripts/agent-lint.sh`, `./scripts/agent-test.sh` (backend 661 + chatbot) xanh.
- Kiểm tay (nếu có key OpenAI): 3 câu demo của v1 + 1 câu sản phẩm đang có chiến dịch giảm giá.
- Kiểm UI: nút chatbot không đè nút chat hỗ trợ (N4-06) ở desktop và điện thoại.

### A6 — Hoàn tất A
- Commit merge + commit sửa (Conventional Commits), cập nhật `progress.md`, tick plan. **Push chỉ khi người dùng đồng ý.**

---

## Giai đoạn B — Chất lượng (chi tiết hoá trước khi bắt đầu B, sau khi A xong)

### B1 — Tìm sản phẩm đúng với câu so sánh nhất
- Nhánh có vector phải có ngưỡng liên quan; `sort ≠ RELEVANCE` → lọc theo độ liên quan trước, sắp xếp sau.
- `searchProducts` nhận **tên loại hàng** (map sang danh mục bằng `f_unaccent` + trigram trên `categories.name`),
  `categorySlug` thành danh sách.
- Prompt: đắt/rẻ nhất → `sort` + `limit`; hàng hết → nói "đang hết", không nói "không bán".

### B2 — Tool thống kê và xếp hạng
- `productStats(category?, brand?, priceRange?)`: số mẫu, min/max/trung bình giá bán, thương hiệu, món rẻ nhất/đắt
  nhất.
- `sort` thêm `RATING` (D-35, chỉ đánh giá không bị ẩn) và `BEST_SELLING` (cùng định nghĩa D-38: đơn
  CONFIRMED/SHIPPING/COMPLETED).
- Tuỳ chọn: tool khuyến mãi/voucher đang hiệu lực; biến thể (màu/size còn hàng) trong `getProductDetail`.

### B3 — Lọc theo thông số
- Trích sẵn thuộc tính hay hỏi (sức chứa, dung tích, trọng lượng, nhiệt độ) lúc chạy `ItemEmbeddingJob` vào bảng chatbot
  (bảng mới → cập nhật `database.md` trước); tham số lọc tương ứng ở `searchProducts`.

### B4 — Tư vấn combo nhiều bộ
- Ứng viên = combo × k (k ≤ tồn bộ, ≤ ngân sách / giá, ≤ số bộ còn có ích) + cặp 2 combo khác nhau (top-N).
- So sánh trên chi phí đủ đồ bắt buộc với món rẻ nhất; trả "Tiết kiệm nhất" và "Tốt nhất trong ngân sách"; ghi món
  thừa; `minimumBudget` tính trên mọi ứng viên; `savingsVsRetail`.
- `TripPlan` chứa danh sách `{combo, quantity}`; thẻ combo có `suggestedQuantity = k`; cập nhật prompt + test.

### B5 — Sửa luồng chat
- Tin USER mồ côi khi model lỗi / thử lại; nút Dừng huỷ stream ở server; chặn gửi song song cùng hội thoại.
- Tài liệu kẹt PROCESSING sau restart (quét lúc khởi động); thay file giữ bản cũ tới khi bản mới READY.
- Lịch sử gửi model kèm tóm tắt thẻ (slug, tên) để hỏi tiếp "cái thứ 2"; giới hạn lịch sử theo token.

### B6 — Đánh giá
- Thêm các câu vào `chatbot-service/eval/questions.json`: đắt/rẻ nhất, đếm, khoảng giá, theo thông số, bán chạy, đánh
  giá, combo nhiều bộ, hỏi tiếp theo ngữ cảnh. Chạy với OpenAI thật khi có key.

## Ảnh hưởng tới hệ thống hiện có
- A: backend lên Boot 3.5.16 + image `pgvector/pgvector:pg16` cho mọi người (đã kiểm 661 test). Chatbot vẫn chỉ đọc
  bảng nghiệp vụ; thêm phụ thuộc vào `discount_campaigns`, `discount_campaign_products` (A4), `reviews`, `orders`,
  `order_items` (B2) → đổi cột ở các bảng này phải báo, IT chatbot bắt lỗi.
- Không đụng tồn kho, đơn hàng, thanh toán.

## Cách test
- Tự động: unit + IT Testcontainers (`pgvector/pgvector:pg16`, migration + seed thật của backend), model AI giả.
- Thủ công / đánh giá: B6.

## Trạng thái
- [x] A1 Merge + conflict · [x] A2 Đổi số · [x] A3 Trip templates · [x] A4 Giá chiến dịch · [~] A5 Test · [ ] A6 Hoàn tất
- [ ] B (chi tiết hoá) · [ ] B1 · [ ] B2 · [ ] B3 · [ ] B4 · [ ] B5 · [ ] B6

## Nhật ký thực hiện A (2026-11-29)
- A1: merge `origin/dev` @ `e27666c`, giải 5 conflict như bảng. Chat hỗ trợ (N4-06) là tab trong `/account`, không phải
  nút nổi → không đè nút chatbot; toast thông báo (`.cv-ntf-toast`, z-index cao hơn) có thể che tạm nút chatbot vài giây.
- A2: KHÔNG sửa comment D-27/D-28 trong `db/chatbot/V1__chatbot_extensions.sql` (đổi nội dung = đổi checksum Flyway, DB
  local đã chạy sẽ lỗi validate) — ghi chú ở đầu mục Chatbot của `decisions.md`. Phát hiện (không sửa, không phải của
  chatbot): `adminAnalyticsService.ts`, `types/api/analytics.ts` của dev ghi "api.md mục 4.12" cho dashboard.
- A3: dựng DB tạm từ migration + seed backend để xem dữ liệu thật: cả shop chỉ có 2 lều (đều 1 người); combo leo núi có
  "Áo mưa balo" xếp trong danh mục Balo; `den-trai` lẫn đèn chống muỗi / đèn thùng đá; tấm trải picnic = "Tấm lót ngồi"
  trong `dem`; túi ngủ mùa đông chỉ nhận ra qua tên. → thêm `exclude-name-keywords` (áp cả thành phần combo),
  `winter-keywords` (thay `winter-categories`), `TripTemplateCheck` cảnh báo slug không tồn tại lúc khởi động (+ IT).
- A4: `ProductCard.price` = giá bán sau chiến dịch, thêm `originalPrice`; `ChatCard.originalPrice` (null khi không giảm,
  tin cũ không có trường → null); prompt nói về giá giảm; thẻ chat có giá gạch ngang. Combo không có giá chiến dịch.
- A5: `ChatbotSchemaIT` so cứng 400 sản phẩm → V11 xoá Xe máy/Ô tô còn 389; đổi sang kiểm lịch sử Flyway backend không
  lỗi + còn sản phẩm. Chatbot 52/52 test; frontend lint + tsc sạch.
- A5: `ErrorCodeTest` (backend, của dev) đòi bảng mã lỗi `api.md` mục 2 khớp 1-1 enum backend → 6 mã chatbot chuyển
  sang bảng riêng ở mục 4.13 (chatbot-service có enum riêng). Lần thử Boot trước không bắt được vì worktree thiếu `docs/`.
- A5 (người dùng báo 2026-11-30): tab Hỗ trợ ở `/account` vỡ giao diện — chat hỗ trợ của dev (`styles/chat.css`, khối
  `.cv-chat` + `.cv-chat__*`) trùng class gốc `.cv-chat` của widget chatbot (`position: fixed` góc phải, nạp toàn cục ở
  `(store)/layout.tsx`). Đổi toàn bộ class + keyframes của chatbot sang tiền tố `cv-bot` (4 file trong
  `components/features/chatbot` + `styles/shop/chatbot.css`); không đụng code của dev. Bài học: CSS nạp toàn cục phải
  dùng tiền tố riêng theo feature.
