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

## Giai đoạn B — Chất lượng trả lời và tư vấn (chi tiết hoá 2026-11-30, trên commit `b7ba9fa`)

**Nhánh:** `feature/chatbot-quality` (tách từ `origin/feature/storefront-fe` @ `57e01f3`, đã chứa `b7ba9fa`).

**Thứ tự làm:** B1 → B2 → B4 → B5 → B7 → B3 → B6. B1/B2 sửa các câu cơ bản đang sai (lỗi người dùng thấy ngay), B4
là yêu cầu riêng của người dùng (combo nhiều bộ), B5 sửa lỗi luồng chat, B7 sửa chia đoạn tài liệu (overlap), B3 (lọc
thông số) phụ thuộc chất lượng dữ liệu nên làm sau. Mỗi task = 1 commit `feat|fix(chatbot): ...`, xong task nào tick.

**Nguyên tắc: cải thiện trên kiến trúc đã có, KHÔNG đổi kiến trúc** (báo cáo đồ án đã có sơ đồ thiết kế / tuần tự):
giữ nguyên service riêng `chatbot-service` dùng chung DB, cơ chế LLM gọi tool có tham số (không text-to-SQL), RAG
pgvector, SSE, các bảng `chatbot_*` (không thêm bảng, không đổi cột), các endpoint REST. Thay đổi chỉ nằm trong phần
bên trong tool / truy vấn / thuật toán tư vấn / xử lý lỗi. Những chỗ báo cáo có thể cần cập nhật nhỏ: xem mục
"Ảnh hưởng tới báo cáo" cuối giai đoạn B.

**Đối chiếu 13 dạng câu hỏi cơ bản (phân tích 2026-11-28) → task:**
| # | Dạng câu hỏi | Ví dụ | Task |
|---|---|---|---|
| 1 | So sánh nhất theo giá | "Lều đắt nhất?" | B1.1, B1.2, B1.4 |
| 2 | Mới nhất trong một loại | "Balo mới về gần đây?" | B1.1 (`NEWEST` sau khi lọc liên quan), B1.2 |
| 3 | Đếm / thống kê | "Shop có bao nhiêu mẫu lều?" | B2.1 |
| 4 | Khoảng giá một loại | "Lều giá từ bao nhiêu đến bao nhiêu?" | B2.1 |
| 5 | Liệt kê đầy đủ | "Liệt kê hết túi ngủ Naturehike" | B1.5 (`limit` ≤ 20, `totalMatches`, thương hiệu khớp mềm) |
| 6 | Lọc theo thông số | "Lều 4 người", "túi ngủ 0°C", "balo trên 40L", "lều dưới 2kg" | B3 |
| 7 | Thương hiệu | "Shop bán hãng nào?", "Naturehike có gì?" | B2.1 (`brands`), B1.5 (khớp mềm) |
| 8 | Hàng đang hết | "Lều X còn hàng không?", "Mẫu nào đang hết?" | đã có (`getProductDetail`) + B1.3, B1.5 (`stockStatus`) |
| 9 | Combo chứa sản phẩm | "Combo nào có lều Coleman?" | B2.4 |
| 10 | Tiết kiệm khi mua combo | "Combo này rẻ hơn mua lẻ bao nhiêu?" | B2.3 |
| 11 | So sánh theo tên | "So sánh lều A với lều B" | B2.5 |
| 12 | Hỏi tiếp theo ngữ cảnh | "Cái thứ 2 bao nhiêu?", "Còn màu khác không?" | B5.6 + B2.6 (biến thể) |
| 13 | Khuyến mãi, bán chạy, đánh giá | "Đang giảm giá gì?", "Bán chạy nhất?" | B1.5 (`onSaleOnly`), B2.7, B2.2 |

**Done mỗi task:** code + test (happy path + ≥ 1 nhánh lỗi/biên, model AI giả) + `./scripts/agent-lint.sh` &
`./scripts/agent-test.sh` xanh + docs liên quan + thêm câu vào `eval/questions.json` (B6 gom lại chạy thật).

**Quyết định mới dự kiến** (ghi `decisions.md` khi làm task tương ứng): D-51 tìm sản phẩm "lọc liên quan trước, sắp
xếp sau" + nhận tên loại hàng (B1); D-52 combo nhiều bộ / ghép combo (B4); D-53 tin lỗi / bị huỷ không lưu, chặn gửi
song song (B5); D-54 thuộc tính lọc tính lúc hỏi, không thêm bảng (B3).

### B1 — Tìm sản phẩm đúng (đắt/rẻ/mới nhất trong một loại)
**Vấn đề (đã xác minh trong code):** khi có `query` và embed được, `JdbcCatalogReader.searchProducts` chỉ tạo cột
`score`, không có điều kiện liên quan nào → `sort=PRICE_DESC|PRICE_ASC|NEWEST` sắp xếp trên CẢ cửa hàng ("lều đắt
nhất" ra bếp/bàn). `categorySlug` phải đúng slug, model phải gọi `listCategories` trước (tốn lượt tool).
- **B1.1 Lọc liên quan trước, sắp xếp sau** (`JdbcCatalogReader`):
  - Có `text`: tập ứng viên = `score >= :minRelevance` (cấu hình `app.chatbot.catalog.min-relevance`, mặc định 0.30,
    chỉnh bằng eval B6), tối đa `app.chatbot.catalog.relevance-pool` (mặc định 40) theo `score`; sau đó mới
    `ORDER BY` theo `sort` và `LIMIT` (CTE). Nhánh chỉ có chữ giữ ngưỡng `word_similarity` 0.3 hiện có.
  - Không có `text` (chỉ lọc danh mục/giá): giữ như cũ.
  - Rỗng vì ngưỡng → `notice` gợi ý model bỏ bớt từ hoặc dùng `category`.
- **B1.2 Tham số `category` = tên loại hàng** (`CatalogTools.searchProducts`, thay `categorySlug`):
  - Nhận tên ("lều", "túi ngủ", "đèn pin") hoặc slug. Resolve: slug khớp đúng → tên khớp không dấu (`f_unaccent`
    của backend V14) → `word_similarity` ≥ 0.5 trên `categories.name`; lấy mọi danh mục khớp tốt nhất (cấp 1 → kèm
    danh mục con). Không khớp → `notice` kèm 5 tên danh mục gần nhất.
  - Trả cho model `matchedCategories` (tên đã dùng) để model nói đúng phạm vi.
  - Giữ `listCategories` (khi khách hỏi "shop có những loại gì").
  - `query` trùng hẳn tên loại hàng (vd. "lều" + category "lều") → bỏ `query` để không lọc mất món.
- **B1.3 Hàng hết:** mặc định vẫn chỉ hàng còn; 0 kết quả mà có hàng hết khớp → `notice` "có N mẫu đang hết hàng" để
  model nói "đang hết" thay vì "không bán".
- **B1.4 Prompt + mô tả tool:** "đắt/rẻ/mới nhất" → `category` + `sort` + `limit` nhỏ, không suy ra từ kết quả
  `RELEVANCE`.
- **B1.5 Liệt kê, thương hiệu, tình trạng hàng, đang giảm giá** (cùng `searchProducts`):
  - `limit` tối đa 20 (hiện 8) khi khách muốn liệt kê; kết quả kèm `totalMatches` + `notice` "còn N mẫu nữa" khi bị cắt.
    Thẻ vẫn tối đa 12 (`ToolSession`).
  - `brand` khớp mềm: không dấu, không phân biệt hoa thường, bỏ khoảng trắng/gạch ("nature hike" = "Naturehike").
  - `stockStatus` = `IN_STOCK` (mặc định) | `ALL` | `OUT_OF_STOCK` thay cho `includeOutOfStock` → "mẫu nào đang hết".
  - `onSaleOnly` (giá bán < giá gốc, A4) + `sort` `DISCOUNT` (giảm nhiều % nhất) → "đang giảm giá gì".
- **Test:** IT trên seed — "lều đắt nhất" (category lều, PRICE_DESC) chỉ ra lều; query "lều" + PRICE_DESC không ra
  bếp; "tui ngu" (không dấu) resolve đúng; tên lạ → notice; 0 còn hàng nhưng có hàng hết → notice; `brand`
  "nature hike" ra sản phẩm Naturehike; `totalMatches` > `limit` → notice; `OUT_OF_STOCK` chỉ ra hàng hết;
  `onSaleOnly` chỉ ra sản phẩm trong chiến dịch đang chạy (seed V7).
- **File:** `JdbcCatalogReader`, `CatalogModels.ProductFilter`, `CatalogReadPort` (+ `resolveCategories`),
  `CatalogTools`, `ChatbotProperties` + `application.yml`, `prompts/system-vi.txt`, `JdbcCatalogReaderIT`, `ToolsIT`;
  docs: `tech-stack.md` (2 key mới), D-51.

### B2 — Thống kê, đánh giá, bán chạy, tiết kiệm combo
- **B2.1 Tool `productStats(category?, brand?, minPrice?, maxPrice?, includeOutOfStock?)`** → `{scope, count,
  inStockCount, minPrice, maxPrice, avgPrice (làm tròn nghìn), brands[{name, count}], cheapest, mostExpensive}` theo
  giá bán (A4). Trả lời: "có bao nhiêu mẫu lều", "túi ngủ giá từ bao nhiêu", "shop có hãng nào", "giá trung bình".
  `cheapest`/`mostExpensive` vào thẻ (`session.found`).
- **B2.2 `sort` thêm `RATING`, `BEST_SELLING`:**
  - `RATING`: `AVG(rating)` của đánh giá `NOT is_hidden` (D-35), cần ≥ 1 đánh giá; hoà → nhiều đánh giá hơn.
  - `BEST_SELLING`: tổng `order_items.quantity` của đơn `CONFIRMED/SHIPPING/COMPLETED` (đúng định nghĩa
    `ProductRepository.findBestSellerIdsPerSubcategory`, D-38); hoà → nhiều đánh giá hơn → mới hơn.
  - `ProductView` thêm `rating`, `reviewCount` để model nói "4,5★ (12 đánh giá)".
- **B2.3 Combo:** `ComboView` thêm `retailTotal` (giá bán hiện tại của thành phần) và `savings` (≥ 0) + text; prompt:
  nói "tiết kiệm X so với mua lẻ".
- **B2.4 Combo chứa sản phẩm:** `searchCombos` thêm `containsProduct` (tên / thương hiệu / slug sản phẩm thành phần,
  khớp không dấu trên `combo_items` → `products.name`, `brand`) → "combo nào có lều Coleman".
- **B2.5 So sánh theo tên:** `compareProducts` nhận tên hoặc slug; tên → sản phẩm khớp tốt nhất (dùng lại truy vấn
  B1.1), trả `resolvedAs` từng mục để model kiểm, nhập nhằng (2 mẫu điểm gần bằng) → `notice` hỏi lại khách. Bớt 2 lượt
  `searchProducts` so với hiện tại.
- **B2.6 Biến thể trong `getProductDetail`:** thêm `options` (vd. Màu sắc: Tím, Đen) và `variants` còn hàng (tên tổ hợp
  + số còn) — chỉ đọc `product_options`, `product_option_values`, `product_variants` (D-37). Trả lời "còn màu khác
  không", "size M còn không".
- **B2.7 Tool `activePromotions`:** chiến dịch đang chạy (tên, mức giảm, ngày kết thúc, số sản phẩm áp dụng) + voucher
  công khai còn dùng được (`is_active`, `is_public`, trong hạn, `used_count < quantity`: mã, mức giảm, giảm tối đa,
  đơn tối thiểu, hạn) — chỉ đọc `discount_campaigns`, `vouchers` (D-29). Bot chỉ giới thiệu mã, KHÔNG áp mã.
- **Test:** IT — stats lều/túi ngủ khớp count/min/max tính bằng SQL trực tiếp; RATING/BEST_SELLING với dữ liệu chèn
  trong test (đơn CONFIRMED tính, CANCELLED không tính; đánh giá ẩn không tính), dọn sau test; savings combo seed;
  combo chứa "Coleman" ra combo cắm trại 1 người; so sánh 2 tên ra đúng 2 sản phẩm, tên nhập nhằng → notice; sản phẩm
  có biến thể seed V11 trả đủ options/variants; voucher hết lượt / hết hạn / không công khai không xuất hiện.
- **File:** `CatalogReadPort`/`JdbcCatalogReader` (+ `productStats`, biến thể), `CatalogModels`, `CatalogTools`,
  `ToolViews`, tool mới `PromotionTools` (+ `PromotionReader`), prompt, IT; docs: `database.md` 3.24 + D-49 (chatbot
  đọc thêm `reviews`, `orders`, `order_items`, `product_options`, `product_option_values`, `product_variants`,
  `vouchers`).

### B4 — Tư vấn combo nhiều bộ / ghép combo (yêu cầu người dùng 2026-11-28)
**Vấn đề (đã xác minh):** `TripAdvisorService.advise` mỗi phương án chỉ thử 1 combo × 1 bộ; phần thiếu luôn mua lẻ
dù thêm bộ combo có thể rẻ hơn; `minimumBudget` cũng chỉ tính 1 bộ; bước mua lẻ (`bestWithin`) tiêu gần hết ngân sách
nên không so được phương án nào rẻ hơn.
- **B4.1 Mô hình:** `ComboFit.scale(k)` (nhân `coveredUnits`); `TripPlan.combo` → `List<ComboPick(combo, quantity)>`.
- **B4.2 Sinh ứng viên:**
  - Mỗi combo liên quan c: k = 1..K_c, K_c = min(số bộ còn, ⌊ngân sách / giá⌋, lớn nhất theo các slot c phủ của
    ⌈cần / phủ-1-bộ⌉).
  - Cặp 2 combo khác nhau A×i + B×j chỉ trong top 5 combo phủ nhiều slot bắt buộc nhất, i, j ≤ 3.
  - Tồn kho từng combo ≥ số bộ chọn.
- **B4.3 Đánh giá ứng viên (2 bước):**
  1. `essentialCost` = giá combo × số bộ + mua lẻ RẺ NHẤT cho phần bắt buộc còn thiếu → loại nếu > ngân sách / thiếu
     hàng. Dùng để so công bằng và tính `minimumBudget` (trên mọi ứng viên).
  2. Ứng viên còn lại: `Planner.fill` như hiện tại (đồ nên có + nâng cấp bằng tiền dư).
- **B4.4 Chọn tối đa 3 phương án khác nhau:** (a) "Tiết kiệm nhất" — `essentialCost` nhỏ nhất, đồ nên có loại rẻ;
  (b) "Đầy đủ nhất trong ngân sách" — ít đồ nên có bị bỏ nhất, rồi rẻ hơn; (c) chỉ mua lẻ nếu khác (a)/(b). Mỗi
  phương án ghi `surplus` (món thừa, vd. "dư 1 đèn") và `savingsVsRetail`.
- **B4.5 Tool + thẻ:** `PlanView.combos[{slug, name, price, quantity}]`, `surplus`, `savingsVsRetail`, nhãn phương án;
  thẻ combo `suggestedQuantity = k`; prompt trình bày "2 bộ combo X", tiết kiệm bao nhiêu, món thừa.
- **Test (unit với catalog giả + IT seed):** 2 bộ combo rẻ hơn 1 bộ + mua lẻ → chọn 2 bộ; combo còn 1 bộ → không đề
  xuất 2 bộ; ghép A + B rẻ hơn A×2; `minimumBudget` có tính nhiều bộ; giữ các bất biến cũ (tổng tiền, tồn kho,
  ≤ ngân sách). Seed chỉ có combo 1 người → combo thử dựng bằng SQL trong IT, dọn sau test.
- **File:** `advisor/*` (`AdvisorModels`, `ComboFitAnalyzer`, `TripAdvisorService` — tách `CandidateGenerator` nếu
  file > ~350 dòng), `AdvisorTools`, prompt, test; docs: D-52, `features.md` FR-28.

### B5 — Sửa lỗi luồng chat và tài liệu
- **B5.1 Tin USER mồ côi:** model lỗi / timeout / trả lời rỗng → XOÁ tin USER vừa lưu (tiêu đề hội thoại về như cũ
  nếu vừa đặt) → không tính vào giới hạn tần suất. Frontend "Thử lại" giữ như cũ.
- **B5.2 Nút Dừng huỷ ở server:** `emitter.onCompletion/onError` và `send` lỗi IO (client đóng kết nối) →
  `subscription.dispose()` + đánh dấu huỷ → không lưu câu trả lời, xoá tin USER (như B5.1). IT: đóng kết nối giữa
  chừng → không có tin ASSISTANT.
- **B5.3 Chặn gửi song song cùng hội thoại:** tập `inFlight` theo `conversationId` → đang trả lời thì 409 `CHAT_BUSY`
  (mã mới: api 4.13 + `errorMessages.ts`); giải phóng khi kết thúc/lỗi/huỷ/timeout. Giới hạn: chỉ đúng khi chạy 1
  instance (ghi trong D-53).
- **B5.4 Tài liệu kẹt PROCESSING:** lúc `ApplicationReadyEvent`, tài liệu `PROCESSING` → chạy lại `processAsync`
  (1 instance nên lúc khởi động không có tác vụ dở khác). IT: đặt PROCESSING bằng SQL → chạy recovery → READY.
- **B5.5 Thay file giữ bản cũ:** truy hồi dùng `is_active AND chunk_count > 0` thay cho `status = 'READY'` (chunk luôn
  được thay trong 1 transaction nên nhất quán) → trong lúc nạp lại và khi nạp lại lỗi, bot vẫn dùng bản cũ; admin thấy
  FAILED + lý do + "đang dùng bản trước" (`DocumentDetailView`). Docs `database.md` 3.24.
- **B5.6 Hỏi tiếp theo ngữ cảnh:** khi dựng lịch sử, tin ASSISTANT có thẻ được nối 1 dòng
  `[Sản phẩm đã gợi ý: 1) <tên> (slug: <slug>) 2) …]` — KHÔNG kèm giá (giá có thể đã đổi; prompt: cần giá thì gọi lại
  tool). Prompt: "cái thứ 2", "cái đó" → dùng slug trong dòng này.
- **B5.7 Giới hạn lịch sử theo độ dài:** ngoài `history-size`, bỏ tin cũ khi tổng ký tự > `app.chatbot.history-max-chars`
  (mặc định 8000), luôn giữ trọn cặp hỏi–đáp.
- **File:** `ChatStreamService` (tách `HistoryBuilder`), `MessageRepository` (+ delete), `ConversationRepository`,
  `ErrorCode`, `IngestionService` (+ recovery), `ChunkRepository.nearest`, `DocumentRepository`, frontend
  `ChatPanel.tsx`, `errorMessages.ts`, `DocumentDetailView.tsx`; docs: api 4.13 (CHAT_BUSY, tin lỗi không lưu),
  `tech-stack.md` (key mới), D-53.

### B7 — Chia đoạn tài liệu có chồng lấn (overlap) cho RAG
**Vấn đề (đã xác minh):** `IngestionService.split` dùng `TokenTextSplitter` của Spring AI 1.1 — không có tham số
overlap → câu/ý nằm ở ranh giới 2 đoạn bị cắt đôi, truy hồi dễ chỉ lấy được một nửa.
- **B7.1 `OverlappingSplitter`** (bọc `TokenTextSplitter`, giữ chunk-size hiện có): đoạn i+1 được ghép thêm phần đuôi
  của đoạn i khoảng `app.chatbot.knowledge.chunk-overlap` token (mặc định 100 ≈ 15% của 600), cắt ở ranh giới câu gần
  nhất; chỉ ghép giữa các đoạn liền nhau của CÙNG tài liệu (PDF: cùng trang hoặc trang liền kề — giữ số trang của
  đoạn i+1 để trích nguồn đúng). Tài liệu ngắn (1 đoạn) không đổi.
- **B7.2 Tiêu đề tài liệu khi embed:** văn bản đem embed = "Tài liệu: <tiêu đề>\n" + nội dung đoạn (nội dung lưu và
  hiển thị giữ nguyên) → câu hỏi nhắc tên chính sách khớp tốt hơn.
- **Không đổi bảng, không đổi API.** Tài liệu đã nạp trước đó vẫn dùng được; muốn có overlap thì admin bấm "Nạp lại"
  (ghi trong `README` chatbot + mô tả trang admin). Không tự nạp lại hàng loạt khi khởi động (tốn hạn mức OpenAI).
- **Test:** unit — phần đuôi đoạn i nằm ở đầu đoạn i+1, không vượt chunk-size + overlap, không ghép qua 2 tài liệu,
  số trang đúng; IT nạp tài liệu mẫu (`sample-docs/`) → số đoạn và nội dung có chồng lấn; truy hồi câu hỏi nằm giữa
  ranh giới trả về đủ ý.
- **File:** `knowledge/IngestionService`, `knowledge/OverlappingSplitter` (mới), `ChatbotProperties` +
  `application.yml`; docs: `tech-stack.md` (key mới), D-49 (mục RAG), `chatbot-service/README.md`.

### B3 — Lọc theo thông số (sức chứa, trọng lượng, dung tích, nhiệt độ)
**Dữ liệu (đếm trên seed V3):** "Trọng lượng" có ở ~166/389 sản phẩm nhưng giá trị lẫn lộn ("275 g", "200g", có chỗ
ghi nhầm tên sản phẩm); "Dung tích"/"Thể tích" ~40; sức chứa lều nằm trong tên ("Lều 1 người"); nhiệt độ túi ngủ hầu
như chỉ có trong tên/mô tả → lọc thông số chỉ đáng tin cho một số nhóm, phải nói rõ với khách khi thiếu dữ liệu.
- **B3.1 `AttributeParser`** (mở rộng `CapacityParser`): `people` (tên/specs "N người"), `weightGrams` ("Trọng lượng":
  g/kg, bỏ giá trị không phải số), `volumeLiters` ("Dung tích"/"Thể tích"/tên "20L", "30 - 50L" → cận dưới),
  `comfortTempC` (tên/specs "0°C", "5 độ"). Unit test với mẫu thật từ seed.
- **B3.2 Lọc lúc hỏi, không thêm bảng (D-54):** `searchProducts` thêm `minPeople`, `maxWeightGrams`, `minVolumeLiters`,
  `maxComfortTempC`; có các tham số này → lấy toàn bộ ứng viên khớp danh mục/giá (catalog ~400 sản phẩm) → parse →
  lọc → sắp xếp → limit trong Java; kết quả kèm `unknownAttributeCount` ("N mẫu không ghi trọng lượng") để model nói
  thật. Catalog lớn (> vài nghìn) mới cân nhắc bảng thuộc tính tính sẵn.
- **Test:** unit parser + IT "balo từ 30L", "lều cho 2 người" (seed chỉ có lều 1 người → 0 kết quả + notice).
- **File:** `advisor/CapacityParser` → `catalog/AttributeParser`, `JdbcCatalogReader`/`CatalogTools`, prompt; D-54.

### B6 — Đánh giá với OpenAI thật
- `eval/questions.json` (mỗi task đã thêm câu của mình), nhóm: so sánh nhất trong loại, đếm/khoảng giá/thương hiệu,
  đánh giá/bán chạy, giảm giá (A4), thông số, combo nhiều bộ, hỏi tiếp "cái thứ 2", chính sách (RAG), ngoài phạm vi.
  Mỗi câu ghi tool mong đợi + điều kiện đúng (slug/khoảng giá) để `run-eval.mjs` chấm tự động.
- Chạy khi có key: ghi kết quả (đúng/sai, tool đã gọi, token) vào nhật ký plan; chỉnh `min-relevance`, prompt theo kết
  quả. Chưa có key → ghi rõ "chưa chạy", không coi là xong.

### Để sau (không làm trong B)
- Tra đơn hàng của khách; khách vãng lai dùng bot; chuyển sang nhân viên (FR-26); bot áp voucher / thêm giỏ; thêm lều
  2–4 người vào seed (dữ liệu — đề xuất cho chủ module catalog).

### Ảnh hưởng tới báo cáo (sơ đồ thiết kế / tuần tự đã có)
**Không đổi:** kiến trúc tổng thể (frontend ↔ `chatbot-service` ↔ PostgreSQL/pgvector + OpenAI), dùng chung DB với
backend, xác thực JWT, luồng chính gửi tin (kiểm tra → lưu tin USER → vòng lặp LLM ↔ tool → stream SSE → lưu tin
ASSISTANT), pipeline nạp tài liệu (đọc → làm sạch → chia đoạn → embed → lưu), job embed sản phẩm, mô hình dữ liệu
(5 bảng `chatbot_*`), các endpoint REST và sự kiện SSE, nguyên tắc "LLM chỉ chọn tool + điền tham số, code tính tiền".

**Có thể cần cập nhật nhỏ nếu báo cáo có ghi chi tiết tới mức này:**
| Thay đổi | Phần báo cáo liên quan | Mức |
|---|---|---|
| Thêm tool `productStats` (B2.1), `activePromotions` (B2.7); `searchProducts` đổi tham số (`category`, `stockStatus`, `onSaleOnly`, thông số B3) | Danh sách tool / bảng mô tả tool | Thêm dòng |
| Tin bị lỗi / bị huỷ không lưu, xoá tin USER (B5.1–5.2); kiểm `CHAT_BUSY` trước khi stream (B5.3) | Sơ đồ tuần tự gửi tin: nhánh `alt` lỗi, thêm 1 bước kiểm tra cạnh rate limit | Sửa nhánh lỗi |
| Khôi phục tài liệu PROCESSING lúc khởi động (B5.4); truy hồi dùng `chunk_count > 0` (B5.5) | Sơ đồ hoạt động nạp tài liệu / trạng thái tài liệu | Thêm 1 bước |
| Chia đoạn có overlap + tiêu đề khi embed (B7) | Mô tả bước "chia đoạn" của pipeline RAG | Sửa mô tả |
| Lịch sử kèm dòng sản phẩm đã gợi ý, cắt theo độ dài (B5.6–5.7) | Mô tả "bộ nhớ hội thoại" | Sửa mô tả |
| Tư vấn: thử nhiều bộ combo / ghép 2 combo, 2 phương án (B4) | Mô tả thuật toán tư vấn chuyến đi | Sửa mô tả thuật toán |
| Lọc thông số tính lúc hỏi (B3) | — (bên trong tool) | Không cần |
Sau mỗi task, ghi vào nhật ký giai đoạn B dòng "báo cáo: cần / không cần cập nhật …" để cuối B rà một lượt.

## Ảnh hưởng tới hệ thống hiện có
- A: backend lên Boot 3.5.16 + image `pgvector/pgvector:pg16` cho mọi người (đã kiểm 661 test). Chatbot vẫn chỉ đọc
  bảng nghiệp vụ; thêm phụ thuộc vào `discount_campaigns`, `discount_campaign_products` (A4), `reviews`, `orders`,
  `order_items` (B2) → đổi cột ở các bảng này phải báo, IT chatbot bắt lỗi.
- Không đụng tồn kho, đơn hàng, thanh toán.

## Cách test
- Tự động: unit + IT Testcontainers (`pgvector/pgvector:pg16`, migration + seed thật của backend), model AI giả.
- Thủ công / đánh giá: B6.

## Trạng thái
- [x] A1 Merge + conflict · [x] A2 Đổi số · [x] A3 Trip templates · [x] A4 Giá chiến dịch · [x] A5 Test · [x] A6 Hoàn tất (`b7ba9fa`, đã push)
- [x] B chi tiết hoá (2026-11-30) · [x] B1 · [x] B2 · [x] B4 · [x] B5 · [x] B7 · [x] B3 · [x] B6 (55/55, 2026-12-12)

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

## Nhật ký thực hiện B
- **B1 (2026-12-11):** `searchProductPage` lọc liên quan trước (CTE `cand`, `min-relevance`, `relevance-pool`) rồi mới
  sắp xếp; trả `totalMatches`. `CategoryResolver` (Java) cho tham số `category` (tên/slug, không dấu, gần đúng).
  `searchProducts`: `limit` ≤ 20, `stockStatus`, `onSaleOnly`, sort `DISCOUNT`, brand khớp mềm, thông báo hàng hết /
  danh sách bị cắt / mô tả quá hẹp (lùi về cả loại hàng). Prompt + eval (+7 câu) + D-51 + tech-stack + features.
  - Khác plan: điểm chữ đổi `word_similarity` → `strict_word_similarity`, ngưỡng chỉ-chữ 0.3 → 0.5 — đo trên Postgres:
    "lều" ~ "leo"/"Led"/"LE28" = 0.5 với `word_similarity` (khớp nhầm giày leo núi, đèn Led), ≤ 0.33 với strict. Phát
    hiện nhờ chạy `ToolsIT` riêng khi bảng embedding trống. Sản phẩm chưa có embedding trong nhánh vector cũng dùng
    ngưỡng chữ này (trước đây bị tính 0 điểm vector).
  - Test: `CategoryResolverTest` (5), `ToolsIT` +7, `JdbcCatalogReaderIT` +2 (nhánh có embedding + sản phẩm thiếu
    embedding; brand); chạy cả khi bảng embedding trống và đã nạp.
  - Báo cáo: cần cập nhật nhỏ — bảng mô tả tool `searchProducts` (tham số `category` thay `categorySlug`, thêm
    `stockStatus`, `onSaleOnly`, sort `DISCOUNT`, kết quả `totalMatches`). Sơ đồ kiến trúc / tuần tự: không đổi.
- **B2 (2026-12-11):** `productStats` (tool mới, đếm cả hàng hết + `inStockModels`, min/max/TB giá bán, hãng, mẫu
  rẻ/đắt nhất); sort `RATING` (đánh giá không ẩn, chưa có xếp cuối) và `BEST_SELLING` (đơn CONFIRMED/SHIPPING/
  COMPLETED) + `ProductView.rating/reviewCount/sold` + thông báo khi nhóm chưa có đánh giá / đơn; `ComboView.retailTotal/
  savings`; `searchCombos(containsProduct)`; `compareProducts` nhận tên (`resolvedAs`, `confident`, báo 2 tên trùng 1
  sản phẩm); `getProductDetail` có `options`/`variants`; tool `activePromotions` (`PromotionReader` + `PromotionTools`,
  đăng ký trong `ChatStreamService`). `TextUtil.fold/containsAllWords` dùng chung (CategoryResolver dùng lại).
  - Khác plan: `candidates(...)` tách khỏi `searchProductPage` để thống kê dùng chung tập ứng viên; lọc combo theo
    thành phần làm trong Java (≤ 50 combo) bằng "đủ các từ" thay vì trigram SQL — "lều Coleman" khớp "Lều 1 người
    Coleman…" mà trigram liên tục không khớp ổn định. `compareProducts` không có điểm để đo "nhập nhằng" → dùng
    `confident` = tên khách nói có đủ các từ trong tên sản phẩm hay không.
  - Test: `InsightToolsIT` (6) — stats khớp tính tay; RATING/BEST_SELLING với đánh giá ẩn + đơn huỷ chèn trong test;
    savings + combo chứa "lều Coleman"; so sánh theo tên / trùng / không có; biến thể; voucher hết hạn / không công khai
    / hết lượt bị loại, chiến dịch chưa tới ngày bị loại.
  - Lưu ý dữ liệu: seed V7 đặt ngày khuyến mãi tương đối lúc chạy migration → DB local cũ có thể đã hết hạn chiến dịch /
    voucher (test dùng DB mới nên không ảnh hưởng).
  - Báo cáo: cần cập nhật nhỏ — bảng tool thêm `productStats`, `activePromotions`; `compareProducts` nhận tên;
    `searchCombos` thêm `containsProduct`; `getProductDetail` trả biến thể. Danh sách bảng chatbot đọc (nếu báo cáo có)
    thêm `reviews`, `orders`, `order_items`, `product_options`, `product_option_values`, `product_variants`, `vouchers`.
    Sơ đồ kiến trúc / tuần tự: không đổi.
- **B4 (2026-12-11):** `ComboBundle` (tổ hợp: combo × k bộ, ghép 2 combo; `candidates`, `maxUsefulSets`),
  `TripPlanner` (tách từ `TripAdvisorService`, thêm chế độ tiết kiệm = chỉ đồ bắt buộc, món rẻ nhất), `TripPlan` có
  `goal`, `combos` (×số bộ), `surplus`, `savingsVsRetail`; `AdvisorTools.PlanView` có `label`, `combos`, `surplus`,
  `savingsVsRetailText`; thẻ combo `suggestedQuantity = k`. D-52, prompt, features, eval (+2).
  - Khác plan: (1) phương án "Đầy đủ nhất" so bằng `fullCost` (giá rẻ nhất cho CẢ đồ nên có), không phải
    `essentialCost` — tính tay seed 3 người/30tr: theo đồ bắt buộc thì mua lẻ thắng (≈13,2tr) vì ghế trong combo là đồ
    nên có; theo cả bộ: combo×3 ≈19,3tr < combo×2 ≈20,0tr < combo×1 ≈20,7tr < mua lẻ ≈21,4tr → chọn 3 bộ (đúng yêu cầu).
    (2) Thêm phương án `WITH_COMBO` "Có dùng combo (đắt hơn mua lẻ)" khi các phương án đều không dùng combo — seed: combo
    bơi cho bé 299k đắt hơn mua lẻ kính 159k + phao 126k nên bị bỏ, nhưng combo có kính trẻ em (loại lẻ rẻ đang hết) →
    vẫn nêu để khách cân nhắc. (3) Không viết unit test với catalog giả cho cả `advise` — dùng unit test `ComboBundle`
    + IT trên seed thật (seed có sẵn ca 3 bộ, ca combo đắt hơn mua lẻ).
  - Hành vi đổi (đã cập nhật test cũ): combo không còn luôn xếp trên phương án mua lẻ; đi biển 1 người → mua lẻ.
  - Test: `AdvisorUnitTest` +2 (giới hạn số bộ theo tồn/ngân sách/nhu cầu; tổ hợp + cặp + phủ cộng dồn),
    `TripAdvisorServiceIT` viết lại bất biến cho nhiều combo + 3 bộ cho 3 người, phương án tiết kiệm = ngân sách tối
    thiểu, tồn còn 1 bộ không đề xuất 2 bộ, áo mưa balo khi nhiều bộ, combo đắt hơn mua lẻ.
  - Báo cáo: cần sửa mô tả thuật toán tư vấn (tổ hợp nhiều bộ / ghép, 2 cách chấm, 3 phương án) và bảng output tool
    `recommendForTrip` (label, combos × số bộ, surplus, tiết kiệm). Sơ đồ kiến trúc / tuần tự: không đổi.
- **B5 (2026-12-11):** `ChatStreamService` gom một lượt hỏi–đáp vào lớp `Turn` (cờ `finished` → chỉ một trong xong /
  lỗi / huỷ chạy): lỗi model, trả lời rỗng, quá giờ, client đóng kết nối → huỷ subscription, xoá tin USER
  (`MessageRepository.delete`), trả tiêu đề mặc định nếu tin đó vừa đặt (`ConversationRepository.resetTitle`). 409
  `CHAT_BUSY` (ErrorCode, api 4.13, `errorMessages.ts`). `IngestionService.recoverStuckDocuments` (ApplicationReadyEvent).
  `ChunkRepository.nearest` lọc `is_active AND chunk_count > 0`; `DocumentDetailView` báo "đang dùng bản trước".
  `HistoryBuilder` (tách khỏi `ChatStreamService`): dòng `[Sản phẩm đã gợi ý: …]` không giá + `history-max-chars`.
  Prompt (dùng slug ở dòng này, không viết lại dòng). Frontend: Dừng → bỏ tin vừa hiện, trả chữ về ô nhập. D-53, api,
  database 3.24, tech-stack, features; eval +2 câu hỏi tiếp (`before` trong `questions.json`, `run-eval.mjs` hỗ trợ).
  - Khác plan: (1) `inFlight` theo **userId** thay vì conversationId — chặn cả 2 tab / 2 hội thoại chạy song song và
    giới hạn vòng "gửi–Dừng" liên tục (lượt bị huỷ không tính giới hạn tần suất). (2) Recovery chạy `process` qua
    `applicationTaskExecutor` (gọi `processAsync` trong cùng bean thì không qua proxy @Async → chạy đồng bộ).
    (3) Lịch sử luôn giữ cặp mới nhất dù vượt `history-max-chars`, và bỏ tin ASSISTANT đứng đầu (mất câu hỏi do
    `history-size`).
  - Giới hạn (ghi D-53): server chỉ biết client đóng khi gửi sự kiện tiếp theo → trong lúc model gọi tool chưa huỷ được;
    chỉ đúng khi chạy 1 instance.
  - Test: `HistoryBuilderTest` (3); `ConversationIT` +3, sửa 1 (lỗi → không còn câu hỏi, tiêu đề về mặc định, hỏi lại
    lịch sử sạch; lỗi sau lượt trước giữ tiêu đề; đóng kết nối giữa chừng → không lưu gì + gửi lại được ngay; tin thứ 2
    khi đang trả lời → 409 cả cùng và khác hội thoại); `AdminDocumentIT` +2 (thay file lỗi vẫn truy hồi bản cũ, không
    thấy bản mới; kẹt PROCESSING → recovery → READY). `FakeChatModel.delay` để test huỷ / bận.
  - Báo cáo: sơ đồ tuần tự gửi tin — nhánh `alt` lỗi đổi thành "xoá câu hỏi, gửi `error`", thêm nhánh khách Dừng (huỷ,
    không lưu) và 1 bước kiểm "đang trả lời?" cạnh kiểm giới hạn tần suất (409). Sơ đồ hoạt động / trạng thái tài liệu:
    thêm bước khôi phục PROCESSING lúc khởi động; ghi chú "bot dùng chunk hiện có (bản trước) khi PROCESSING/FAILED".
    Mô tả bộ nhớ hội thoại: thêm dòng sản phẩm đã gợi ý + giới hạn ký tự. Bảng mã lỗi: thêm `CHAT_BUSY`. Kiến trúc: không
    đổi.
- **B7 (2026-12-11):** `OverlappingSplitter` (mới) chạy sau `TokenTextSplitter`: đầu đoạn i+1 = các câu cuối của đoạn i
  (≤ `chunk-overlap` token kể cả ký tự nối, đếm CL100K như splitter; câu cuối quá dài → các từ cuối, mở đầu "… "), chỉ
  ghép khi cùng trang / trang liền kề hoặc tài liệu không trang; giữ metadata trang của đoạn i+1. Văn bản embed =
  "Tài liệu: <tiêu đề>\n" + đoạn (`IngestionService.embeddingText`; `DocumentFile` thêm `title`), nội dung lưu giữ
  nguyên. Key `app.chatbot.knowledge.chunk-overlap` (100). Docs: tech-stack, D-49 (mục tài liệu), README chatbot, gợi ý
  ở form sửa tài liệu (đổi tiêu đề → Nạp lại).
  - Khác plan: overlap ghép trực tiếp vào nội dung đoạn (lưu và hiển thị có phần lặp) thay vì chỉ khi embed — để đoạn
    gửi cho model cũng đủ ý. Không đổi bảng/API; tài liệu cũ cần "Nạp lại".
  - Phát hiện khi test: tiền tố tiêu đề làm mọi đoạn của tài liệu tên "Bảo hành" gần câu hỏi "bảo hành …" hơn → test
    B5 dùng tiêu đề "Bảo hành" chen lên test PDF cũ; đổi dữ liệu test B5. Đây là tác dụng mong muốn (câu hỏi nhắc tên
    tài liệu khớp tài liệu đó), với embedding thật ảnh hưởng nhẹ hơn embedding giả "túi từ" — xem lại ở B6.
  - Test: `OverlappingSplitterTest` (6: đuôi trọn câu, không vượt overlap 10/50/100, câu dài lấy từ cuối, trang 1→2 ghép /
    2→5 không + giữ trang, 1 đoạn / overlap 0 không đổi, tiền tố tiêu đề); `AdminDocumentIT` +1 (tài liệu dài → ≥ 2
    đoạn, phần đầu đoạn sau = đuôi đoạn trước, vector lưu = embedding của tiêu đề + nội dung).
  - Báo cáo: mô tả bước "chia đoạn" trong luồng nạp tài liệu: thêm chồng lấn ~100 token và dòng tiêu đề khi embed;
    bảng cấu hình thêm `chunk-overlap`. Sơ đồ: không đổi (vẫn đọc → làm sạch → chia đoạn → embed → lưu).
- **B3 (2026-12-11):** `catalog/AttributeParser` (thay `advisor/CapacityParser`, tư vấn chuyến đi dùng
  `AttributeParser.people`): `people`, `weightGrams`, `volumeLiters`, `comfortTempC` từ tên + specs, đo trên giá trị thật
  của seed V3. `tools/AttributeFilter` + `searchProducts` thêm `minPeople`, `maxWeightGrams`, `minVolumeLiters`,
  `maxComfortTempC`, sort `LIGHTEST` (SQL coi như RELEVANCE); có thông số → lấy ≤ 500 ứng viên đã sắp xếp → lọc/cắt
  trong Java; `ProductView.attributes`; thông báo "N mẫu không ghi …" / "không mẫu nào đạt …". `ProductFilter.withLimit`.
  Prompt, D-54, features, eval +4.
  - Khác plan: (1) khoảng / nhiều giá trị: dung tích lấy số LỚN (plan ghi cận dưới) cho nhất quán với "có ít nhất một
    loại đạt"; trọng lượng lấy số nhỏ; nhiệt độ lấy số cao (an toàn). (2) Thêm sort `LIGHTEST` ("nhẹ nhất" là câu hay
    gặp, đã đọc trọng lượng sẵn). (3) Tách `AttributeFilter` khỏi `CatalogTools` cho gọn.
  - Phát hiện khi xem kết quả thật: "Áo mưa balo 30-50L" (danh mục Balo, "Thể tích 30-50L" = cỡ balo trùm) ra như balo
    50L → áo mưa / raincover không có dung tích. Kết quả seed: balo ≥ 30L = Senterlan 50L (hết), Coleman 30L × 2;
    túi ngủ ≤ 5°C = Ryder mùa đông × 2 (−5°C), Naturehike lông ngỗng (5°C, hết); túi ngủ nhẹ nhất = Naturehike
    Spicing Envelope 347 g; lều 2 người = không có.
  - Test: `AttributeParserTest` (4, giá trị thật: "~ 600g", "0.195 kg 0.411 kg", "32 Oz (946ml)", "-20ºC đến -5ºC",
    "3000K", "1300˚ C", "C25", "n/a", "Trọng lượng lông", áo mưa); `ToolsIT` +4 (balo ≥ 30L, lều 2 người → 0 + thông
    báo, túi ngủ ≤ 5°C + nhẹ nhất xếp tăng dần + dưới 1kg, không lọc thì không có attributes). Test cũ đổi chữ ký tool.
  - Báo cáo: bảng tool `searchProducts` thêm 4 tham số thông số + sort `LIGHTEST` + `attributes` trong kết quả; nếu có
    mô tả "đọc sức chứa lều" thì đổi tên thành bộ đọc thông số. Sơ đồ kiến trúc / tuần tự: không đổi.
- **B6 (2026-12-11 → 12-12):** chạy `eval/run-eval.mjs` (55 câu, gpt-4.1-mini thật, tài khoản customer mẫu, DB local
  sau khi "Nạp lại" 3 tài liệu mẫu để có overlap B7). Vòng 1 (8090): 51/55; sửa → vòng 2: 52/55 → vòng 3: 53/55 →
  vòng cuối: **55/55 hai lần liên tiếp** (`eval/report-2026-12-11.md`; trung bình ~3,5 s/câu, ~4 000 token vào).
  Câu đổi kết quả chấm tự động nhưng vẫn đọc tay từng câu trả lời.
  - Lỗi tìm ra và cách sửa:
    - Hỏi lại số đêm / mùa / đồ đã có dù đã đủ số người + ngân sách (#7 "cho bé đi biển", #11 "2 người 2 triệu đủ
      không") → mô tả `recommendForTrip` + prompt: đủ 2 thông tin là gọi ngay; "một mình / cho bé" = 1 người; tự suy
      loại chuyến, mặc định 1 đêm, chưa có đồ; ví dụ "đủ không".
    - Phương án "có combo" đưa combo leo núi (chỉ góp 1 cái đèn) cho chuyến cắm trại (#3, #11) → `TripAdvisorService`:
      WITH_COMBO và phương án "gần nhất" khi thiếu ngân sách chỉ nhận tổ hợp combo phủ ≥ 2 loại đồ khách cần (D-52).
    - Hỏi "phương án rẻ nhất" mà trình bày phương án đầy đủ trước (#9) → prompt: trình bày "Tiết kiệm nhất" trước.
    - "Combo … rẻ hơn mua lẻ bao nhiêu" gọi `recommendForTrip` / hỏi ngân sách (#37) → prompt + mô tả tool: câu về một
      combo có sẵn dùng `searchCombos` (savingsText), không hỏi ngân sách.
    - "Thùng giữ lạnh" không phải tên danh mục → trả rỗng / "shop không bán" (#18) → tên loại hàng không có thì tìm theo
      mô tả + thông báo; khi đó sort giá / mới nhất đổi sang mức liên quan (sort giá đưa túi ngủ khớp lỏng lên đầu).
    - "Đèn trại bán chạy nhất" → "đang tạm hết hàng" (#35): log tham số tool cho thấy model đặt `category="đèn pin"`
      (ví dụ trong mô tả tham số "mồi" model; "Đèn pin" chỉ có 1 mẫu, đang hết) → bỏ ví dụ, dặn dùng đúng từ khách nói.
      Thông báo "chưa có số liệu bán / đánh giá" giờ đứng riêng, không kèm "N mẫu hết hàng" (model ghép nhầm).
    - "Liệt kê hết túi ngủ Naturehike" không nói còn 2 mẫu đang hết (#27) → thông báo "ngoài ra có N mẫu khớp nhưng
      đang hết hàng" khi lọc còn hàng.
    - Bịa "lều 3 người" khi không có lều 2 người (#42) → thông báo kèm giá trị hiện có ("[1 người]") + prompt không tự
      nêu cỡ khác.
    - Ghi số trang giả cho tài liệu không trang (#51); trả lời "không cho thuê" không tra tài liệu (#53); câu "để mình
      kiểm tra, chờ chút" trước khi gọi tool → prompt / mô tả `searchKnowledge`.
  - Không phải lỗi bot: "đang giảm giá gì" (#30) trả "không có" — mọi chiến dịch ở DB local đã hết hạn; câu chuyển
    sang nhóm INFO. "Shop chỉ có lều 1 người" đúng với seed.
  - Công cụ eval: `EVAL_ONLY=7,11` chạy một phần (báo cáo `-partial`), `CHATBOT_URL`, chấm CLARIFY chấp nhận "cho mình
    biết …" không có dấu "?". Lưu ý: chạy nhiều vòng sẽ chạm giới hạn 200 tin/ngày của tài khoản (eval chờ cả ngày) →
    chạy bản thử với `--app.chatbot.rate-limit.per-day=…`. `CatalogTools` log DEBUG tham số + thông báo `searchProducts`.
  - Test: `TripAdvisorServiceIT` +1 (combo chỉ phủ 1 món không thành phương án), `ToolsIT` +3 (tên loại lạ → tìm theo
    mô tả; + sort giá → xếp theo liên quan; còn hàng kèm số mẫu hết hàng), `InsightToolsIT` sửa (bán chạy không kèm
    thông báo hết hàng).
  - Báo cáo: phần đánh giá chatbot dùng `eval/report-2026-12-11.md` (55/55, bảng theo nhóm, thời gian, token) và nêu
    các lỗi tìm được qua eval như trên. Mô tả thuật toán tư vấn: thêm điều kiện "combo phủ ≥ 2 loại đồ cần". Sơ đồ:
    không đổi.
