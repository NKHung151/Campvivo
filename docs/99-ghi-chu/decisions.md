# Quyết định kỹ thuật (Architecture Decision Log)

Ghi lại mọi quyết định kỹ thuật/nghiệp vụ quan trọng để agent (và người) sau này không hỏi
lại hoặc vô tình làm ngược lại quyết định đã chốt. Quyết định mới đặt lên trên; quyết định cũ
không xoá, chỉ đánh dấu "Đã bị thay thế".

## Mẫu
### <Ngày> — <Tên quyết định>
- **Bối cảnh:**
- **Quyết định:**
- **Lý do:**
- **Phương án khác đã cân nhắc:**

---

### 2026-12-04 — D-50: Trang thông tin / chính sách là bài viết loại PAGE; cửa hàng không còn đọc dữ liệu mẫu
- **Bối cảnh:** cửa hàng còn đọc `frontend/src/mocks/` (chép wetrek) cho trang chủ, menu thương hiệu, trang thương hiệu, danh
  mục, 11 trang chính sách `/pages/*` và khối chính sách ở trang sản phẩm / giỏ hàng. Nhóm muốn hạn chế sửa báo cáo (22 bảng).
- **Quyết định:**
  - KHÔNG thêm bảng/cột: trang chủ, menu, thương hiệu, danh mục, `/products` dựng hoàn toàn từ API có sẵn (chiến dịch có
    `banner_url`, sản phẩm bán chạy, `products.brand`, cây danh mục). Mất logo hãng, banner riêng, ảnh bìa danh mục (dùng ảnh
    sản phẩm bán chạy thay).
  - Trang chính sách = bài viết loại mới **`PAGE`** (V19 chỉ sửa ràng buộc `CHECK` của `articles.category`; cột này vốn là phần
    bổ sung so với báo cáo). Admin sửa ở trang Bài viết; không bắt buộc ảnh đại diện. `GET /articles` không lọc loại chỉ trả
    bài kiến thức. Seed `V20__seed_info_pages.sql` (dev) tạo 11 trang viết lại cho Campvivo, khớp cấu hình (đổi trả 7 ngày,
    miễn phí giao hàng từ 1.000.000đ, VNPay 15 phút).
  - Luồng xem chính sách: link "Hỗ trợ & chính sách" trên header → trang tổng hợp `/pages`; 3 dòng cam kết ở trang sản phẩm
    dẫn thẳng tới trang tương ứng; tìm kiếm ra trang chính sách.
  - Seed `V21__clean_product_descriptions.sql` (dev): bỏ ảnh lấy từ wetrek.vn và link tới cấu trúc trang cũ trong mô tả sản
    phẩm (giữ nguyên chữ).
  - `ItemSummary` thêm `categoryId` (lọc danh mục ở trang thương hiệu). Bỏ khối "bình luận" giả (localStorage) ở trang danh
    sách. Thư mục `mocks/` và `public/assets/pic` vẫn giữ trong repo nhưng không còn được đọc.
- **Lý do:** dữ liệu của dự án nằm trong DB, admin sửa được; không thêm bảng ngoài báo cáo.
- **Phương án khác đã cân nhắc:** bảng `brands`/`banners`/`static_pages` + cột ảnh danh mục (phải sửa sơ đồ lớp, CSDL, use case);
  trang chính sách tĩnh trong code (admin không sửa được).

---

## Chatbot AI (2026-10-25)

Hai quyết định dưới được viết trên nhánh `feature/chatbot-rag` với số D-27/D-28; khi merge `dev` (2026-11-29) số
này đã được GHN/VNPay dùng nên đổi thành D-48/D-49. Tham chiếu D-27/D-28 ở chỗ khác là GHN/VNPay — trừ comment trong
`chatbot-service/.../db/chatbot/V1__chatbot_extensions.sql` (giữ nguyên để không đổi checksum Flyway).

### 2026-12-16 — D-55: Chi phí OpenAI thật trên dashboard, admin bật/tắt chatbot, key OpenAI trong `.env` gốc
- **Bối cảnh:** admin cần biết chatbot tốn bao nhiêu tiền và tắt được chatbot khi cần (hết ngân sách, bảo trì) mà không
  phải dừng service; key OpenAI đang nằm trong `application-dev.yml` riêng của chatbot-service.
- **Quyết định:**
  - Chi phí lấy từ **OpenAI Costs API** (`GET /v1/organization/costs`, bucket `1d`) qua chatbot-service
    (`GET /api/admin/chatbot/costs`), cần Admin key `OPENAI_ADMIN_KEY` (khác key chat). Ngày theo UTC như OpenAI; cache
    5 phút. Không có key → trả `configured: false`, dashboard hướng dẫn cấu hình.
  - Thẻ "Chi phí OpenAI" nằm trên dashboard `/admin` (không thêm trang), dùng chung khoảng ngày / cách gom với doanh thu;
    công tắc bật/tắt chatbot ở góc phải thẻ (tắt có hỏi xác nhận).
  - Trạng thái lưu ở bảng 1 dòng `chatbot_settings` (bảng `chatbot_*`, ngoài 22 bảng — như D-49), đọc mỗi request nên có
    hiệu lực ngay. Tắt → tạo hội thoại / gửi tin trả 503 `CHATBOT_DISABLED`; widget hỏi `GET /api/chatbot/status`
    (công khai) để ẩn nút chat. Job embed sản phẩm vẫn chạy (chi phí rất nhỏ, giữ dữ liệu sẵn sàng khi bật lại).
  - chatbot-service nạp `.env` gốc repo như backend; `application-dev.yml` không còn chứa key OpenAI.
- **Lý do:** Costs API là số tiền thật OpenAI tính (gồm cả embedding), khỏi tự nhân bảng giá; lưu bật/tắt trong DB để đổi
  lúc chạy và kiểm ở server (khách gọi thẳng API cũng bị chặn).
- **Phương án khác đã cân nhắc:** ước tính từ `prompt_tokens`/`completion_tokens` × bảng giá (không cần Admin key nhưng
  chỉ là ước tính, thiếu embedding); cờ trong `application.yml` (phải khởi động lại); trang cài đặt chatbot riêng.

### 2026-12-11 — D-54: Chatbot lọc theo thông số (số người, trọng lượng, dung tích, nhiệt độ) lúc hỏi, không thêm bảng
- **Bối cảnh:** khách hỏi "lều cho 2 người", "balo từ 30L", "túi ngủ dưới 1kg", "túi ngủ đi núi 5 độ" — `searchProducts`
  chỉ lọc danh mục/giá/hãng, model phải đoán thông số từ tên. Thông số nằm trong `products.specs` (JSON tự do) và tên,
  ghi lẫn lộn: "~ 600g", "1,5 kg", "0.195 kg 0.411 kg" (nhiều biến thể), "30 - 50L", "32 Oz (946ml)", "-20ºC đến
  -5ºC", "n/a"; "Trọng lượng" có ở ~166/389 sản phẩm, dung tích ~40, nhiệt độ túi ngủ vài mẫu.
- **Quyết định:**
  - `AttributeParser` (thay `CapacityParser`, dùng chung cho tư vấn chuyến đi) đọc `people`, `weightGrams`,
    `volumeLiters`, `comfortTempC` từ tên + specs; không đọc được → để trống, KHÔNG đoán. Nhiều giá trị / khoảng: trọng
    lượng lấy nhỏ nhất, dung tích lấy lớn nhất (có ít nhất một loại đạt); nhiệt độ lấy số cao hơn (an toàn). Bỏ
    nhiệt độ màu / bếp (ngoài −40…40°C), "Trọng lượng lông", "Tải trọng", áo mưa balo ("30-50L" là cỡ balo trùm).
  - `searchProducts` thêm `minPeople`, `maxWeightGrams`, `minVolumeLiters`, `maxComfortTempC`, sort `LIGHTEST`. Có các
    tham số này → SQL lấy toàn bộ ứng viên đã lọc danh mục/giá/hãng/tồn và sắp xếp (≤ 500) → parse → lọc → cắt `limit`
    trong Java. Kết quả có `attributes` (thông số đã đọc) và thông báo số mẫu không ghi thông số / không mẫu nào đạt.
- **Lý do không thêm bảng thuộc tính:** catalog ~400 sản phẩm, parse mỗi lần hỏi vài ms; bảng tính sẵn phải đồng bộ
  khi admin sửa sản phẩm (đụng module catalog). Catalog lên vài nghìn mẫu mới cân nhắc.
- **Giới hạn:** chất lượng phụ thuộc dữ liệu nhập; sản phẩm không ghi thông số không bao giờ được lọc ra (model được
  báo để nói thật). Seed chỉ có lều 1 người → "lều 2 người" trả không có.
- **Không đổi:** kiến trúc, bảng, endpoint; vẫn là tool có tham số chạy query cố định (D-49).

### 2026-12-11 — D-53: Luồng chat không để lại câu hỏi mồ côi; một lượt trả lời mỗi khách; tài liệu nạp lại vẫn dùng bản trước
- **Bối cảnh:** model lỗi / khách bấm Dừng → tin USER vẫn nằm trong lịch sử không có câu trả lời (lần hỏi sau model
  thấy 2 câu hỏi liền nhau) và vẫn bị tính vào giới hạn tần suất; Dừng chỉ đóng kết nối, server vẫn gọi model tới hết
  và lưu câu trả lời. Gửi 2 tin cùng lúc (2 tab) → 2 lượt chạy song song, lịch sử lẫn lộn. Service dừng khi đang nạp
  tài liệu → tài liệu kẹt `PROCESSING` mãi. Thay file / nạp lại → bot không dùng tài liệu cho tới khi nạp xong, nạp lại
  lỗi thì mất hẳn. Hỏi tiếp "cái thứ 2" thì model không biết slug (lịch sử chỉ có chữ).
- **Quyết định:**
  - Lượt hỏi không có câu trả lời (model lỗi, trả lời rỗng, quá giờ, client đóng kết nối) → huỷ gọi model, XOÁ tin
    USER vừa lưu, trả tiêu đề hội thoại về mặc định nếu tin đó vừa đặt tiêu đề. Không tính vào giới hạn tần suất.
  - Mỗi khách một lượt đang trả lời (tập `inFlight` theo userId trong bộ nhớ); gửi tiếp khi chưa xong → 409
    `CHAT_BUSY`. Theo khách chứ không theo hội thoại để 2 tab / nhiều hội thoại cũng không chạy song song.
  - Lúc khởi động (`ApplicationReadyEvent`) nạp lại tài liệu còn `PROCESSING`.
  - Truy hồi dùng `is_active AND chunk_count > 0` thay cho `status = 'READY'`: chunk chỉ được thay trong một
    transaction khi nạp xong → đang nạp lại / nạp lại lỗi thì bot dùng bản trước; admin thấy "đang dùng bản trước".
  - Lịch sử gửi kèm model: tin ASSISTANT có thẻ nối dòng `[Sản phẩm đã gợi ý: 1) tên (slug: …) …]`, KHÔNG kèm giá (giá
    có thể đã đổi, cần thì gọi lại tool); ngoài `history-size` còn giới hạn tổng `history-max-chars` (8000), bỏ cặp
    hỏi–đáp cũ nhất, luôn giữ cặp mới nhất.
- **Giới hạn:** `inFlight` và recovery chỉ đúng khi chạy 1 instance (đúng với triển khai hiện tại); nhiều instance cần
  khoá chung (DB/Redis). Server chỉ biết khách đóng kết nối khi gửi sự kiện tiếp theo → trong lúc model đang gọi tool
  (vài giây) chưa huỷ được, gửi tin mới ngay lúc đó có thể nhận `CHAT_BUSY`. Lượt bị huỷ vẫn tốn token đã dùng.
- **Không đổi:** bảng, endpoint, sự kiện SSE; chỉ thêm mã lỗi `CHAT_BUSY` và key `app.chatbot.history-max-chars`.
- **Phương án khác:** lưu tin lỗi kèm cờ `failed` (cần migration, lịch sử vẫn phải lọc); endpoint huỷ riêng (thêm API,
  frontend phải gọi thêm); giữ bản chunk cũ ở bảng riêng (thừa — transaction thay chunk đã đủ nhất quán).

### 2026-12-11 — D-52: Tư vấn chuyến đi xét nhiều bộ combo / ghép 2 combo; so các tổ hợp trên giá rẻ nhất
- **Bối cảnh:** mỗi phương án chỉ thử 1 combo × 1 bộ, phần thiếu luôn mua lẻ — nhóm 3 người được đề xuất 1 bộ combo +
  mua lẻ 2 lều, 2 túi ngủ, 2 ghế trong khi 3 bộ combo rẻ hơn. Phương án có combo luôn xếp trên phương án mua lẻ kể cả
  khi đắt hơn; bước mua lẻ tiêu gần hết ngân sách nên không so được phương án nào thật sự rẻ hơn.
- **Quyết định:**
  - Sinh tổ hợp: chỉ mua lẻ; mỗi combo × k bộ (k ≤ số bộ còn, ≤ ngân sách / giá, ≤ số bộ còn có ích cho nhu cầu); ghép 2
    combo khác nhau A × i + B × j (chỉ trong 5 combo phủ nhiều đồ bắt buộc nhất, mỗi combo ≤ 3 bộ; tối đa 300 tổ hợp).
  - Chấm mỗi tổ hợp bằng giá combo + mua lẻ món RẺ NHẤT cho phần còn thiếu: `essentialCost` (chỉ đồ bắt buộc → ngân sách
    tối thiểu) và `fullCost` (thêm đồ nên có — combo kèm ghế được tính công). So trên giá rẻ nhất để công bằng.
  - Trả tối đa 3 phương án: "Đầy đủ nhất trong ngân sách" (ít đồ nên có bị bỏ nhất → `fullCost` nhỏ nhất; tiền dư mua
    đồ tốt hơn), "Tiết kiệm nhất" (`essentialCost` nhỏ nhất, chỉ đồ bắt buộc, món rẻ nhất), "Chỉ mua lẻ"; nếu các
    phương án đều không dùng combo thì thêm "Có dùng combo" để khách vẫn biết có combo phù hợp. Mỗi phương án có số bộ
    từng combo, đồ thừa (vd. "Đèn: dư 2") và tiền tiết kiệm so với mua lẻ.
  - "Có dùng combo" (và phương án "gần nhất" khi ngân sách không đủ) chỉ nhận tổ hợp combo phủ ≥ 2 loại đồ khách cần
    (eval B6, 2026-12-12: combo leo núi chỉ góp 1 cái đèn bị đề xuất cho chuyến cắm trại).
  - Combo KHÔNG còn được ưu tiên khi mua lẻ rẻ hơn (vd. seed: combo bơi cho bé 299.000đ đắt hơn mua lẻ kính + phao).
- **Không đổi:** kiến trúc, bảng, endpoint; LLM vẫn chỉ trích nhu cầu và diễn giải, code chọn món và cộng tiền (D-49).
- **Phương án khác:** quy hoạch nguyên (ILP) tối ưu toàn cục (phức tạp, khó giải thích cho khách, dữ liệu nhỏ không cần);
  để LLM tự ghép combo (sai tiền, không kiểm được).

### 2026-12-11 — D-51: Chatbot tìm sản phẩm "lọc liên quan trước, sắp xếp sau"; nhận tên loại hàng
- **Bối cảnh:** tool `searchProducts` khi có câu tìm chỉ dùng điểm liên quan để xếp hạng, không lọc → `sort=PRICE_DESC`
  xếp giá trên cả cửa hàng ("lều đắt nhất" ra bếp/bàn đắt). Lọc danh mục phải đúng slug nên model phải gọi
  `listCategories` trước (tốn lượt tool, hay chọn sai nhánh). Chỉ tìm bằng chữ (`word_similarity` ≥ 0.3) khớp nhầm từ
  ngắn ("lều" ~ "leo", "Led").
- **Quyết định:**
  - Có câu tìm: chỉ giữ sản phẩm có điểm ≥ `app.chatbot.catalog.min-relevance` (mặc định 0.3; điểm = 0.7 × giống
    embedding + 0.3 × `strict_word_similarity`), tối đa `relevance-pool` (40) mẫu liên quan nhất, RỒI mới sắp xếp theo
    giá / mới nhất / giảm giá và cắt `limit`. Sản phẩm chưa có embedding (mới thêm, job chưa chạy) chấm bằng chữ, ngưỡng
    `strict_word_similarity` ≥ 0.5 (so nguyên từ) thay cho `word_similarity` 0.3.
  - Tham số `category` nhận tên loại hàng ("lều", "tui ngu", "ba lô") → `CategoryResolver` (Java, trên cây danh mục 2 cấp
    D-38): slug → tên trùng → tên chứa / nằm trong câu theo từ → gần đúng (Dice ≥ 0.6); ưu tiên danh mục con. Câu tìm chỉ
    lặp lại tên loại hàng thì bỏ; câu tìm quá hẹp trong loại hàng đã chọn → trả các mẫu của loại hàng đó kèm thông báo.
  - Kết quả có `totalMatches`; `limit` tối đa 20; thương hiệu khớp mềm (không dấu, bỏ khoảng trắng); `stockStatus`
    (còn hàng / tất cả / đang hết), `onSaleOnly`, sắp xếp `DISCOUNT`. Không có mẫu còn hàng nhưng có mẫu đang hết →
    thông báo để bot nói "tạm hết hàng" thay vì "không bán".
- **Không đổi:** kiến trúc, bảng, endpoint; vẫn là tool có tham số chạy query cố định (D-49).
- **Phương án khác:** để model tự lọc kết quả (sai khi top-N không chứa món đúng); bảng ánh xạ từ khoá → danh mục (phải
  duy trì tay).

### 2026-10-25 — D-49: Chatbot AI (FR-28) là service riêng dùng chung DB, gộp vào backend sau
- **Bối cảnh:** FR-28 (Tier 3) được yêu cầu làm. Phần nghiệp vụ còn lại (giỏ, đơn, khuyến mãi) chưa xong; chatbot
  cần làm và demo được độc lập mà không chặn/đụng code của thành viên khác.
- **Quyết định:**
  - App Spring Boot riêng `chatbot-service/` (cổng 8090, package `vn.campvivo.chatbot`, cùng quy ước code và format
    lỗi với backend). Spring AI 1.1.x + OpenAI (chat + embedding `text-embedding-3-small`), pgvector.
  - **Dùng chung DB `campvivo`**, không có DB bản sao: chỉ **đọc** `users`, `categories`, `products`, `images`,
    `product_combos`, `combo_items`, `discount_campaigns`, `discount_campaign_products` (giá bán sản phẩm = giá sau
    chiến dịch, cùng công thức SQL với `Product.salePrice` — D-30; thêm 2026-11-29), `reviews`, `orders`,
    `order_items`, `product_options`, `product_option_values`, `product_variants`, `vouchers` (đánh giá, bán chạy,
    biến thể, mã giảm giá — thêm 2026-12-11); chỉ ghi các bảng riêng tiền tố `chatbot_` (`database.md` 3.24, ngoài 22
    bảng báo cáo). Lịch sử Flyway riêng `flyway_schema_history_chatbot`.
  - Dùng chung `JWT_SECRET`; filter của chatbot kiểm `is_active` + `token_version` trong `users` giống backend nên
    đăng xuất ở backend là token mất hiệu lực ở chatbot. Chỉ **CUSTOMER** chat; tài liệu do **ADMIN** quản lý.
  - LLM **không viết SQL**. LLM chỉ gọi tool có tham số định kiểu (tìm sản phẩm, xem combo, tư vấn chuyến đi, tìm
    tài liệu); tool chạy query cố định. Giá/tồn kho trong câu trả lời luôn lấy từ DB.
  - Tư vấn combo dùng **combo admin dựng trong DB**; mức phù hợp (số người, loại chuyến, mùa, món còn thiếu) được tính
    **mỗi lần khách hỏi** từ thành phần + tên/mô tả combo, không lưu bảng phụ. Thiếu thì bổ sung sản phẩm lẻ trong
    ngân sách còn lại; việc chọn món và cộng tiền làm bằng code Java, không để LLM tính.
  - Hội thoại bot lưu ở `chatbot_conversations`/`chatbot_messages`, tách khỏi `support_messages` (D-05 không đổi).
  - Tài liệu (RAG): chia đoạn ~`chunk-size` token; đoạn sau ghép ~`chunk-overlap` token đuôi đoạn trước (trọn câu,
    chỉ cùng trang / trang liền kề) để ý ở ranh giới không bị cắt đôi; văn bản đem embed có thêm dòng "Tài liệu: <tiêu
    đề>", nội dung lưu giữ nguyên (thêm 2026-12-11 — Spring AI 1.1 `TokenTextSplitter` không có overlap). Tài liệu nạp
    trước đó cần "Nạp lại" mới có; đổi tiêu đề cũng cần "Nạp lại" để vector cập nhật.
- **Lý do:** dùng chung DB thì giá, tồn kho, combo mới luôn đúng ngay, không phải đồng bộ; service riêng thì nhóm
  không phải chờ và chatbot không cần `OPENAI_API_KEY` để backend chạy.
- **Lộ trình gộp:** chuyển package vào `backend/`, migration chatbot thành `V<n>__chatbot.sql`, bỏ filter JWT chép
  lại, đọc catalog qua service public của `catalog`/`combo` (cần chủ module thêm hàm), lấy giá qua `PricingService` thay cho công thức SQL chép lại.
- **Phương án khác:** module trong backend ngay (phải chờ/đụng code chung); DB bản sao (giá/tồn kho lệch, phải đồng
  bộ); text-to-SQL (rủi ro bảo mật, kết quả khó kiểm).

### 2026-10-25 — D-48: Nâng Spring Boot 3.3.0 → 3.5.16; PostgreSQL dùng image có pgvector
- **Bối cảnh:** chatbot AI (FR-28, D-49) dùng Spring AI. Spring AI 1.x chạy trên Spring Boot 3.5; Spring AI 2.0 đòi
  Spring Boot 4 (Spring Framework 7, Jackson 3) — đổi lớn, không đáng cho đồ án. Embedding cần extension pgvector.
- **Quyết định:**
  - `spring-boot-starter-parent` 3.5.16; springdoc 2.8.17 (bản 2.6 làm Swagger lỗi `NoSuchMethodError` với
    Spring Framework 6.2). Không lên Boot 4.
  - PostgreSQL giữ bản 16, đổi image `postgres:16` → `pgvector/pgvector:pg16` (cùng PostgreSQL 16 + extension
    `vector`) ở compose, Testcontainers và CI. Volume dữ liệu cũ dùng tiếp được, không cần dump/restore.
- **Đã kiểm:** 123/123 test backend trên Boot 3.5.16 với `postgres:16`, `pgvector/pgvector:pg16` và `pg18`; chạy app
  với seed V1–V4: health UP, Swagger 200, API sản phẩm/combo đúng, `CREATE EXTENSION vector` chạy được. Đối chiếu
  thay đổi của Boot 3.4/3.5 (graceful shutdown mặc định, `@MockBean` deprecated, validate `@ConfigurationProperties`
  lồng nhau cần `@Valid`, chỉ còn bean `applicationTaskExecutor`…): code hiện có không bị ảnh hưởng.
- **Đã kiểm lại 2026-11-29** (trước khi merge `dev` @ `e27666c`): 661/661 test backend trên Boot 3.5.16 + image
  `pgvector/pgvector:pg16` (code mới: biến thể, đánh giá, khuyến mãi, đơn hàng, GHN, VNPay, thông báo, chat hỗ trợ).
- **Còn lại:** 4 cảnh báo deprecation `Specification.where(...)` (catalog, combo) — vẫn chạy; chủ module đổi sang
  `Specification.allOf(...)` khi tiện.

## Yêu thích (2026-11-27)

### 2026-11-27 — D-47: Trạng thái yêu thích lấy qua `/users/me/favorites/ids`, không gắn vào trang chi tiết
- **Bối cảnh:** api.md dự kiến `isFavorite?` trong `ProductDetail` / `ComboDetail` / `ArticleDetail` "khi có token". Nhưng
  storefront tải trang chi tiết ở server (`serverGet`, không gửi token của khách) nên trường đó không bao giờ có giá trị; trang
  giỏ hàng cũng cần biết mặt hàng nào đã thích.
- **Quyết định:**
  - Bỏ `isFavorite` khỏi ba kiểu chi tiết. Thêm `GET /users/me/favorites/ids` → `{productIds, comboIds, articleIds}` (mọi mục
    của khách, kể cả mặt hàng đang ẩn). Client tải một lần khi khách đăng nhập, cập nhật tại chỗ sau mỗi lần thêm / bỏ.
  - `POST /favorites` chỉ nhận mặt hàng đang hiển thị (sản phẩm / combo `is_active`, bài viết `is_published`), không thì
    `NOT_FOUND`; đã có → 200 + id cũ. Ghi bằng `INSERT … ON CONFLICT DO NOTHING` trên unique index một phần nên hai yêu cầu song
    song không lỗi và cùng trả một id.
  - `DELETE /favorites?…` idempotent (chưa thích vẫn 200); `DELETE /favorites/{id}` của người khác → `NOT_FOUND`. Bỏ được cả khi
    mặt hàng đang ẩn.
  - `GET /users/me/favorites` chỉ trả mặt hàng đang hiển thị, mới thích trước; mặt hàng bị ẩn không mất dòng (bật lại là hiện lại).
  - Người nhận `FAVORITE_ON_SALE` / `FAVORITE_BACK_IN_STOCK` = khách **đang hoạt động** có dòng yêu thích mặt hàng đó.
    `FAVORITE_ON_SALE`: mỗi khách MỘT thông báo cho mỗi chiến dịch — chỉ tính sản phẩm đang bán và thật sự rẻ hơn giá gốc lúc
    xử lý; một sản phẩm → chi tiết giá, nhiều sản phẩm → gộp "N sản phẩm bạn yêu thích đang giảm giá" (link trang chiến dịch).
    `FAVORITE_BACK_IN_STOCK`: lần đổi kho làm khả dụng từ ≤ 0 lên > 0, và lúc xử lý mặt hàng vẫn đang bán + còn hàng (đọc lại);
    gộp theo mặt hàng tới khi khách đọc (`group_key = BACK_IN_STOCK:{PRODUCT|COMBO}:{id}`).
- **Lý do:** giữ trang chi tiết dùng chung cho mọi người (không phụ thuộc phiên); một request nhỏ thay vì gọi riêng ở từng trang.
- **Phương án khác đã cân nhắc:** gửi token khi tải trang ở server (mất khả năng dùng chung kết quả, phải đọc cookie phiên ở
  server); `GET /favorites/status?productId=` ở mỗi trang (nhiều request, giỏ hàng phải gọi từng dòng).
- **Đánh đổi:** khách có rất nhiều mục yêu thích thì `/ids` lớn dần (chỉ là danh sách số; chưa giới hạn số mục).

## Thông báo (2026-11-27)

### 2026-11-27 — D-46: Listener thông báo chuyển việc sang hàng đợi một luồng
- **Bối cảnh:** listener `AFTER_COMMIT` ghi thông báo trong transaction mới (`REQUIRES_NEW`). Test 6 khách gửi tin cùng lúc (pool 5
  kết nối) bị treo: trong `AFTER_COMMIT` luồng nghiệp vụ vẫn giữ kết nối của transaction gốc nên mỗi luồng cần 2 kết nối cùng lúc.
- **Quyết định:** `NotificationDispatcher` (module `notification`) — `ExecutorService` một luồng, vào trước làm trước. Listener chỉ
  `submit` rồi trả về; NotificationService chạy trên luồng đó (mỗi lúc một kết nối). `drain()` chờ hàng đợi chạy hết (dùng trong
  test). Không phải bean `Executor`.
- **Lý do:** hết treo pool; luồng nghiệp vụ (đặt hàng, IPN, chat) không chờ việc tạo thông báo; giữ thứ tự sự kiện nên "đã xử lý"
  không bao giờ chạy trước "tạo" của cùng một đối tượng.
- **Phương án khác đã cân nhắc:** `@Async` mặc định (nhiều luồng → mất thứ tự, có thể để lại thông báo chưa xử lý sai); tăng pool
  (chỉ đẩy ngưỡng treo lên); outbox (quá phạm vi).
- **Đánh đổi:** thông báo tới trễ vài mili giây sau phản hồi REST; gửi hàng loạt (voucher cho mọi khách) làm các thông báo sau phải
  chờ; việc còn trong hàng đợi mất nếu máy chủ sập (thông báo không phải dữ liệu nghiệp vụ); chỉ đúng với một instance backend
  (như simple broker STOMP).

### 2026-11-27 — D-42: Danh mục thông báo theo role, lưu fan-out, Admin nhận như Staff
- **Bối cảnh:** FR-22 chỉ nói "thông báo in-app realtime"; api.md có 5 loại (`ORDER_STATUS`, `ORDER_NEW`, `RETURN_STATUS`,
  `RETURN_NEW`, `SUPPORT_MESSAGE`). Người dùng (Người 4) muốn mỗi role nhận đủ những gì họ cần biết hoặc cần làm.
- **Quyết định:**
  - **Customer:** `ORDER_STATUS` (đơn sang CONFIRMED, SHIPPING, COMPLETED, CANCELLED, PAYMENT_FAILED — không gửi lúc tạo, không gửi
    RETURNED vì đã có `RETURN_STATUS`, không gửi khi chính khách đổi), `RETURN_STATUS`, `SUPPORT_MESSAGE` (nhân viên trả lời),
    `VOUCHER_NEW` (mã công khai bắt đầu hiệu lực), `FAVORITE_ON_SALE` (sản phẩm yêu thích vào chiến dịch giảm giá),
    `FAVORITE_BACK_IN_STOCK` (mặt hàng yêu thích từ hết hàng có hàng lại).
  - **Staff (EMPLOYEE) và ADMIN — giống nhau:** `ORDER_NEW` (đơn COD mới), `ORDER_PAID` (đơn VNPay đã thanh toán — đơn VNPay chưa trả
    tiền KHÔNG báo), `RETURN_NEW`, `SUPPORT_NEW` (khách nhắn tin), `LOW_STOCK`, `REVIEW_FLAGGED` (đánh giá bị gắn SENSITIVE).
  - Không gửi thông báo cho chính người gây ra sự kiện.
  - **Fan-out:** mỗi người nhận một dòng `notifications` (giữ `user_id`, không thêm bảng). Thông báo cho nhân viên tạo một dòng cho
    mỗi EMPLOYEE/ADMIN đang hoạt động lúc sự kiện xảy ra.
- **Lý do:** giữ đúng schema và API sẵn có (`GET /notifications` dùng chung mọi role); trạng thái đã đọc riêng từng người; số nhân
  viên nhỏ nên số dòng không đáng kể.
- **Phương án khác đã cân nhắc:** một dòng cho cả role + bảng `notification_reads` (nhân viên mới vẫn thấy thông báo cũ, nhưng thêm
  bảng ngoài 22 bảng, truy vấn và `unreadCount` phức tạp hơn); Admin có loại riêng (chưa có nhu cầu).
- **Đánh đổi:** nhân viên tạo SAU sự kiện không thấy thông báo cũ. Voucher công khai gửi cho mọi khách → insert theo lô.

### 2026-11-27 — D-43: Thông báo cần xử lý có trạng thái "đã xử lý"; thông báo lặp được gộp
- **Bối cảnh:** với fan-out, khi nhân viên A đã xác nhận đơn thì nhân viên B vẫn thấy thông báo "đơn mới" như chưa ai làm; chat và
  tồn kho sinh nhiều sự kiện liên tiếp cho cùng một đối tượng.
- **Quyết định:**
  - Cột `ref_type`/`ref_id` (đối tượng liên quan), `resolved_at`/`resolved_by` (NULL + `resolved_at` có giá trị = Hệ thống). Loại
    **cần xử lý** và điều kiện: `ORDER_NEW` — đơn rời PENDING; `ORDER_PAID` — đơn CONFIRMED → SHIPPING; `RETURN_NEW` — yêu cầu
    APPROVED/REJECTED; `SUPPORT_NEW` — một nhân viên trả lời khách đó; `LOW_STOCK` — khả dụng > ngưỡng; `REVIEW_FLAGGED` — không còn
    đánh giá nào đang chờ (đúng bộ lọc `status=SENSITIVE` của `/admin/reviews`).
  - Xử lý xong → đánh dấu MỌI dòng đang mở cùng `(type, ref_type, ref_id)` và đẩy WS `RESOLVED` cho những người đó. `unreadCount`
    chỉ đếm dòng chưa đọc VÀ chưa xử lý. `resolved_by` chỉ ghi nhân viên; đơn bị khách tự huỷ hoặc job huỷ quá hạn → `resolved_by`
    NULL (hiện "Hệ thống").
  - **Gộp:** `group_key` khác NULL = dòng gộp đang mở, unique một phần `(user_id, group_key)`; sự kiện mới ghi bằng `INSERT … ON
    CONFLICT DO UPDATE` (`event_count + 1`, nội dung mới nhất, `created_at = now()`, `is_read = false`). Áp cho `SUPPORT_MESSAGE`
    (theo khách, đóng nhóm khi đọc), `FAVORITE_BACK_IN_STOCK` (theo mặt hàng, đóng nhóm khi đọc — kho dao động 0 ↔ 1 không sinh
    nhiều dòng; thêm 2026-11-27, D-47), `SUPPORT_NEW` (theo khách), `LOW_STOCK` (theo mặt hàng), `REVIEW_FLAGGED` (một nhóm) — ba
    loại sau đóng nhóm khi đã xử lý.
  - Chống hai người cùng thao tác vẫn nằm ở tầng nghiệp vụ (`INVALID_STATUS_TRANSITION` của đơn và trả hàng); thông báo chỉ giúp
    người khác biết sớm.
- **Lý do:** người nhận thấy ngay "Đã xử lý bởi X lúc …" mà không phải mở từng đơn; badge không đếm việc đã có người làm; một câu SQL
  nên hai sự kiện cùng lúc không tạo hai dòng gộp.
- **Phương án khác đã cân nhắc:** chỉ dựa vào trang đối tượng (badge vẫn đếm việc đã xong); hàng đợi việc dùng chung có "nhận xử lý"
  (quá phạm vi).

### 2026-11-27 — D-44: Sắp hết hàng dùng ngưỡng chung, theo dõi ở mức sản phẩm và combo
- **Bối cảnh:** cần quyết định ngưỡng cho `LOW_STOCK` và theo dõi tới mức nào.
- **Quyết định:** dùng `app.inventory.low-stock-threshold` (đã có, mặc định 5 — cùng ngưỡng với bộ lọc "sắp hết" của trang Tồn kho).
  Báo khi khả dụng (`stock − reserved`) của sản phẩm (tổng mọi biến thể) hoặc combo sau một lần đổi kho ≤ ngưỡng (0 = "hết hàng");
  hết báo khi > ngưỡng. `inventory` phát `StockLevelsChangedEvent` (khả dụng trước/sau) ở mọi chỗ đổi `stock`/`reserved` của
  sản phẩm/combo (gồm đóng gói / tháo combo); cũng dùng cho `FAVORITE_BACK_IN_STOCK` (trước ≤ 0 < sau).
  - Listener đọc lại khả dụng HIỆN TẠI lúc xử lý (hai lần đổi kho có thể tới hàng đợi lệch thứ tự commit): > ngưỡng → đã xử lý
    (người xử lý = nhân viên nhập/đóng gói/duyệt trả hàng; huỷ đơn → Hệ thống); ≤ ngưỡng và lần đổi làm GIẢM khả dụng (mặt hàng
    đang bán) → báo / gộp ("Còn N", chưa đọc lại); ≤ ngưỡng nhưng TĂNG → chỉ sửa số trên dòng đang mở, không báo lại.
  - Cùng cách "chỉ sửa số" cho `REVIEW_FLAGGED`: kiểm duyệt bớt hàng chờ (ẩn, đánh dấu an toàn, xoá, khách sửa bỏ từ nhạy cảm) →
    sửa "Có N đánh giá…" không báo lại; về 0 → đã xử lý; nhân viên hiện lại một đánh giá SENSITIVE → báo các nhân viên khác.
- **Lý do:** không thêm cột vào `products`/`product_combos`; một định nghĩa "sắp hết" cho cả trang Tồn kho và thông báo.
- **Phương án khác đã cân nhắc:** ngưỡng riêng từng sản phẩm (thêm cột + giao diện); báo theo từng biến thể màu/size (để sau);
  job quét định kỳ (trễ, không biết được lúc từ 0 lên có hàng).

### 2026-11-27 — D-45: Voucher / chiến dịch được công bố bằng job, đánh dấu `announced_at`
- **Bối cảnh:** voucher và chiến dịch có `start_date` trong tương lai; giá sau chiến dịch tính động (`@Formula`) nên không có sự kiện
  nào lúc chiến dịch bắt đầu.
- **Quyết định:** cột `announced_at` (nullable) ở `vouchers` và `discount_campaigns`. `PromotionAnnouncementJob` (module
  `promotion`, mỗi `app.notification.announce-job-delay` = 60s) khoá bằng `FOR UPDATE SKIP LOCKED` các voucher `is_public AND
  is_active AND start_date <= now < expiry_date AND used_count < quantity AND announced_at IS NULL` và chiến dịch `is_active AND
  start_date <= now < end_date AND announced_at IS NULL`, gán `announced_at` rồi phát `VoucherAnnouncedEvent` / `CampaignStartedEvent`.
  Migration gán `announced_at = now()` cho dữ liệu đã có (không gửi hàng loạt mã/chiến dịch cũ khi triển khai). Sửa voucher/chiến
  dịch sau khi đã công bố không gửi lại. Mã đang ẩn / tắt / hết lượt thì chưa gán `announced_at` — mở công khai / bật / còn lượt
  sau đó (trong hạn) mới được công bố. Mỗi lô 50 dòng một transaction; lần chạy đầu sau một chu kỳ kể từ khi khởi động. Fan-out
  `VOUCHER_NEW` tới mọi khách chạy trên hàng đợi thông báo (D-46), theo lô `fan-out-batch-size` — không dùng `@Async`.
- **Lý do:** một đường đi duy nhất cho cả "tạo xong là hiệu lực ngay" và "hẹn giờ"; công bố đúng một lần kể cả khi job chạy chồng.
- **Phương án khác đã cân nhắc:** phát sự kiện ngay khi admin tạo (bỏ sót voucher hẹn giờ); kiểm trùng bằng cách tìm trong
  `notifications` (chậm và sai khi chưa có khách nào).

## Trả hàng (2026-11-23)

### 2026-11-23 — D-41: Trả hàng có ảnh, lý do chọn sẵn; nhân viên duyệt là hoàn tất
- **Bối cảnh:** người dùng (Người 1) muốn luồng giống sàn TMĐT: sau khi nhận hàng, khách nhập thông tin, chụp hoặc tải 1–2 ảnh
  rồi gửi; nhân viên duyệt là xong. D-07 / BR-9 cũ có 3 bước (duyệt → nhận lại hàng → COMPLETED) và lý do là chữ tự do.
- **Quyết định:**
  - Khách (đơn của mình, COMPLETED, trong `app.return.window-days` = 7 ngày từ `completed_at`, chưa có yêu cầu) gửi multipart
    `POST /orders/{id}/returns`: `reason` (1 mã trong 9 lý do cố định — `ReturnReason`), `description?` (≤ 2000), `images` 1–2
    ảnh (JPG/PNG/WEBP ≤ 5MB, lưu Cloudinary thư mục `returns`). Phương án duy nhất: trả hàng và hoàn tiền, vẫn trả nguyên đơn.
  - `refund_amount` = tạm tính − giảm giá lúc gửi (phí vận chuyển không hoàn), chỉ để hiển thị; hoàn tiền vẫn làm ngoài hệ thống.
  - Trạng thái yêu cầu: `PENDING → APPROVED | REJECTED`; bỏ `COMPLETED`. Duyệt = cộng lại tồn kho từng dòng (theo biến thể —
    D-40; ghi nhật ký RETURN) + đơn `COMPLETED → RETURNED` trong cùng transaction. Từ chối bắt buộc ghi chú, đơn giữ COMPLETED,
    không gửi lại được.
  - Kiểm điều kiện trước khi tải ảnh lên, rồi khoá đơn và kiểm lại trước khi lưu (không giữ khoá trong lúc gọi Cloudinary).
    Thứ tự khoá khi duyệt: orders → return_requests → products → product_combos → product_variants.
  - Route mới: `/account/orders/[id]/return` (form), `/admin/returns/[id]` (chi tiết + duyệt / từ chối).
- **Lý do:** ảnh giúp nhân viên quyết định mà không cần trao đổi thêm; bỏ bước "đã nhận hàng" theo yêu cầu, đồ án không theo dõi
  vận đơn chiều trả.
- **Phương án khác đã cân nhắc:** giữ 3 bước của D-07 (người dùng không muốn); trả từng dòng hàng (quá phạm vi, giữ D-07: trả
  nguyên đơn).
- **Ảnh hưởng:** migration `V16__return_request_details.sql` (cột `description`, `image_urls`, `refund_amount`; CHECK lý do và
  trạng thái mới). Thông báo / email cho từng bước chưa làm (module notification chưa có). Cloudinary phải được cấu hình
  (`CLOUDINARY_*`) thì khách mới tải ảnh lên được (`IMAGE_UPLOAD_FAILED`).
- **Thay thế một phần D-07:** bỏ bước "xác nhận đã nhận hàng"; phần còn lại của D-07 (trả nguyên đơn, 1 yêu cầu/đơn, hoàn
  tiền thủ công) giữ nguyên.

## Giỏ hàng / đơn hàng theo biến thể (2026-11-23)

### 2026-11-23 — D-40: Giỏ hàng và đơn hàng lưu biến thể; giữ chỗ / trừ kho theo biến thể
- **Bối cảnh:** D-37 thêm biến thể nhưng giỏ / đơn chỉ lưu sản phẩm → giỏ không hiện màu / size khách chọn, nhân viên
  không biết giao size nào, đơn chỉ trừ tổng nên phải phân bổ tay, và có thể bán vượt một size hết hàng khi tổng còn hàng.
- **Quyết định:**
  - `cart_items.variant_id` (bắt buộc với dòng sản phẩm). Cùng sản phẩm khác màu / size là hai dòng giỏ; thêm lại cùng biến
    thể thì cộng dồn. `POST /cart/items` nhận `variantId`; bỏ trống chỉ được khi sản phẩm có đúng 1 biến thể.
  - Khả dụng của dòng giỏ / khi đặt = `min(stock − reserved của biến thể, available của sản phẩm)`; biến thể tắt bán coi như
    ngừng kinh doanh (PRODUCT_INACTIVE).
  - `order_items.variant_id` + `variant_title` (snapshot, BR-4). Hiện ở trang đặt thành công, chi tiết đơn của khách và admin,
    tên hàng gửi GHN.
  - Tồn kho (BR-2): dòng có biến thể đổi cả tổng sản phẩm và biến thể (giữ chỗ khi tạo, trừ khi CONFIRMED, trả khi huỷ /
    PAYMENT_FAILED). Biến thể duy nhất không giữ chỗ riêng (tồn và giữ chỗ là của sản phẩm). Khoá theo thứ tự sản phẩm →
    combo → biến thể → voucher.
  - Đơn cũ (trước V15, `variant_id` NULL) giữ cách cũ: chỉ đổi tổng, vẫn phân bổ tay ở trang Tồn kho.
  - Migration V15: dòng giỏ cũ của sản phẩm 1 biến thể được gán biến thể đó; dòng của sản phẩm nhiều biến thể bị xoá (không biết
    khách muốn màu / size nào). Xoá biến thể ở admin → dòng giỏ của nó bị xoá theo, dòng đơn giữ `variant_title`.
- **Lý do:** bán đúng hàng khách chọn mà không đổi giá (mọi biến thể cùng giá — D-37) và không phải sửa luồng thanh toán.
- **Phương án khác đã cân nhắc:** chỉ lưu tên biến thể vào dòng giỏ / đơn, vẫn trừ tổng → không chặn được bán vượt theo size,
  vẫn phải phân bổ tay.
- **Ảnh hưởng:** migration `V15__cart_order_variants.sql`; API `POST /cart/items`, `Cart`, `OrderPreview`, `OrderDetail`,
  `details.items` của OUT_OF_STOCK (api.md). Trang So sánh: sản phẩm có màu / size chuyển sang trang sản phẩm để chọn.

## Tìm kiếm (2026-11-14)

### 2026-11-14 — D-39: Tìm kiếm dùng PostgreSQL `unaccent` + `pg_trgm`, không dùng Elasticsearch
- **Bối cảnh:** FR-07 chỉ yêu cầu tìm không phân biệt hoa thường theo tên (và tiêu đề bài viết). Dữ liệu nhỏ (~400 sản phẩm, vài combo và bài viết). Muốn thêm gợi ý khi gõ và chịu lỗi gõ sai. Không có tài liệu nào trong repo yêu cầu Elasticsearch (timeline 12 tuần nằm ngoài repo; nhóm xác nhận hiện chưa bắt buộc).
- **Quyết định:** Dùng extension `unaccent` và `pg_trgm` của PostgreSQL (migration V14), hàm bọc `f_unaccent` IMMUTABLE và chỉ mục GIN trigram. Chịu lỗi gõ sai ở hai chỗ, KHÔNG trộn kết quả mờ vào danh sách: dòng "Có phải bạn muốn tìm…?" (`suggestion` của `GET /search`) khi không có kết quả, và danh sách gợi ý khi gõ (`GET /search/suggestions`, chỉ sản phẩm và combo).
- **Lý do:** Không thêm dịch vụ (Elasticsearch cần ~1 GB RAM, thêm container cho CI và triển khai). Không phải đồng bộ chỉ mục mỗi khi đổi giá chiến dịch (tính động theo ngày), tồn kho, `is_active`, bài nháp / đã xuất bản. Một nguồn dữ liệu nên kết quả không lệch. Không sửa code tìm kiếm của `catalog` / `combo` (Người 2): kết quả chính vẫn đi qua `ProductService` / `ComboService`.
- **Hạn chế đã biết:** lỗi đảo chữ ngắn ("lue" thay vì "leu") không sửa được (trigram ≈ 0,25); gợi ý chỉ sửa theo từ vựng đã có trong dữ liệu; từ khoá dưới 4 ký tự không bật khớp gần giống (trigram quá nhiễu).
- **Phương án khác:** Elasticsearch / OpenSearch (tốt hơn ở dữ liệu lớn, đồng nghĩa, xếp hạng, nhưng nặng và phải đồng bộ); trộn kết quả mờ thẳng vào danh sách (phải viết lại việc lấy sản phẩm / combo hoặc sửa file của Người 2). Nếu sau này bắt buộc Elasticsearch: làm như một việc riêng, đặt sau một interface `SearchEngine`.

## Danh mục (2026-11-07)

### 2026-11-07 — D-38: Danh mục tối đa 2 cấp, mỗi loại hàng một chỗ
- **Bối cảnh:** seed V3 chép menu wetrek 3 tầng chia theo hoạt động (Cắm trại / Leo núi / Du lịch…) — một loại hàng nằm
  dưới nhiều hoạt động. DB chỉ cho 1 danh mục cha nên mỗi bản sao thành danh mục riêng: 273 danh mục cho 401 sản phẩm,
  44 tên lặp ở 2–3 nhánh (vd. "Túi ngủ" ×3), 174 danh mục đúng 2 sản phẩm, 47 danh mục 0–1 sản phẩm; sản phẩm cùng loại bị
  chia lẻ (vào "Giày leo núi" chỉ thấy một phần).
- **Quyết định:**
  - Danh mục = loại hàng (nó là gì), không phải hoạt động. Mỗi loại hàng một chỗ; tối đa 2 cấp — danh mục cha chỉ được
    là danh mục cấp 1. Danh mục đang có con hoặc gắn combo (D-23) phải ở cấp 1. Bảng `categories` không đổi.
  - Seed `V11__seed_category_tree_and_variants.sql` (dev): 9 nhóm × 59 danh mục con — Lều & Chỗ ngủ, Nấu ăn & Nước uống, Đèn & Điện tử,
    Balo & Túi, Dụng cụ & An toàn, Trang phục, Giày dép, Bơi lặn & Thể thao nước, Xe đạp. Mỗi danh mục con đúng một loại
    hàng, không ghép kiểu "Mũ - Khăn - Găng tay" (tách thành Mũ, Khăn, Găng tay); bỏ tên rỗng (Chăn, Giường). Bỏ Xe Máy,
    Ô Tô (không phải đồ dã ngoại). Sản phẩm, combo chuyển theo bảng ánh xạ trong file — sản phẩm seed ở danh mục ghép cũ
    xếp từng cái theo slug; sản phẩm Xe Máy / Ô Tô đã có đơn, giỏ, combo hoặc nhật ký kho thì chỉ ẩn.
  - Admin: đổi danh mục cha ngay trong form sửa (chỉ chọn danh mục cấp 1); bỏ hộp "Chuyển vị trí".
  - Menu cửa hàng: dưới mỗi danh mục cấp 2 hiện 3 sản phẩm bán chạy (`GET /products/best-sellers`) thay cho danh mục cấp 3
    cũ; bán chạy = tổng số lượng trong đơn CONFIRMED/SHIPPING/COMPLETED, hoà thì nhiều đánh giá, rồi mới hơn.
- **Để sau:** một loại hàng hiện ở nhiều chỗ trong menu (menu cấu hình riêng trỏ cùng một trang danh mục) — không cần
  danh mục nhiều cha.

## Biến thể sản phẩm (2026-11-07)

### 2026-11-07 — D-37: Biến thể sản phẩm tối đa 2 chiều, mọi biến thể cùng giá (quản lý ở admin)
- **Bối cảnh:** D-24 tách mỗi màu/size thành một sản phẩm riêng → một mẫu áo nhiều màu × nhiều size sinh hàng chục sản
  phẩm trùng mô tả/ảnh, khách không chọn được phân loại trên một trang. Cửa hàng đồ dã ngoại thật quản lý tồn kho theo
  từng màu/size.
- **Quyết định:**
  - Sản phẩm có tối đa 2 tuỳ chọn (`product_options`, vd. Màu sắc, Size), mỗi tuỳ chọn có các giá trị
    (`product_option_values`). Biến thể (`product_variants`) = một tổ hợp giá trị; server tự sinh đủ mọi tổ hợp
    (≤ 100). Sản phẩm không có tuỳ chọn có đúng 1 biến thể mặc định.
  - Mọi biến thể cùng giá với sản phẩm (không có cột giá riêng).
  - Tồn kho: `products.stock_quantity`/`reserved_quantity` GIỮ NGUYÊN — giỏ hàng / đơn hàng (Người 1) vẫn giữ chỗ và trừ
    kho theo tổng sản phẩm, không sửa code của họ. `product_variants.stock_quantity` là tồn chi tiết; nhập/xuất/kiểm kê,
    đóng gói/tháo combo đổi cả biến thể và tổng.
  - Đơn hàng chỉ trừ tổng → phần chênh Σ tồn biến thể − tồn sản phẩm = "hàng đã bán chưa phân bổ"; nhân viên trừ vào
    đúng biến thể khách mua ở trang Tồn kho (`allocateSold`, ghi nhật ký EXPORT, tổng không đổi). Sản phẩm chỉ 1 biến
    thể: tồn biến thể luôn bằng tồn sản phẩm, không cần phân bổ.
  - ~~Cửa hàng chưa cho khách chọn biến thể (giỏ hàng chưa lưu biến thể).~~ Đã làm ở D-40.
  - SKU không bắt buộc, không trùng — mã hàng nội bộ để kho / nhà cung cấp tra cứu, in nhãn.
  - Tuỳ chọn và giá trị nhận diện theo id: đổi tên vẫn giữ biến thể và tồn kho. Thêm tuỳ chọn mới thì biến thể cũ chuyển
    sang giá trị đầu tiên của tuỳ chọn đó (mang theo tồn kho). Biến thể còn tồn kho / đã dùng trong combo / đã có lịch sử
    kho không xoá được — chỉ tắt bán (`is_active=false`, không hiện ở cửa hàng, không tính vào khả dụng).
  - Combo: mỗi dòng là một biến thể cụ thể (`combo_items.variant_id`); đóng gói/tháo trừ/trả kho biến thể đó.
  - Trang Tồn kho: nhập/xuất/kiểm kê theo biến thể; `inventory_logs` thêm `variant_id` (giữ `product_id` để lọc theo sản phẩm).
- **Để sau:** ảnh theo màu (`images.option_value_id`); gộp các sản phẩm đang tách riêng theo màu/size thành một sản phẩm
  nhiều biến thể.
- **Để sau (Người 1):** `cart_items.variant_id`, `order_items.variant_id`, giữ chỗ / trừ kho theo biến thể; khi đó bỏ bước
  phân bổ tay và cho khách chọn màu/size ở trang sản phẩm. → **Đã làm ở D-40 (2026-11-23).**
- **Ảnh hưởng:** migration `V10__product_variants.sql` (dữ liệu cũ: mỗi sản phẩm → 1 biến thể mặc định mang nguyên tồn kho;
  không xoá cột nào của `products`). Khoá dòng theo thứ tự sản phẩm → combo → biến thể (database.md mục 6).

## Tồn kho (2026-10-31, đánh số lại sau khi gộp dev)

### 2026-10-31 — D-36: Combo chỉ giảm tay ở trang Tồn kho; đóng gói/tháo ghi nhật ký kho
- **Bối cảnh:** kho combo tăng bằng đóng gói (trừ hàng lẻ — D-22). Nếu trang Tồn kho cho nhập tay combo như sản phẩm, kho
  combo tăng mà kho lẻ không giảm → có bộ combo "không có nguồn", bán ra là thiếu hàng lẻ thật.
- **Quyết định:**
  - Sản phẩm: nhập (IMPORT +), xuất (EXPORT −), kiểm kê (ADJUST ±).
  - Combo: KHÔNG nhập tay; chỉ xuất/giảm tay khi bộ combo hỏng/mất (kho lẻ không đổi). Thêm bộ combo bằng Đóng gói, bớt
    bằng Tháo — làm được ngay ở trang Tồn kho; ADMIN và EMPLOYEE đều dùng được (việc của kho).
  - Đóng gói/tháo ghi `inventory_logs` (BR-8 mở rộng): combo ± số bộ và từng sản phẩm thành phần ∓ số lượng, ghi chú
    "Đóng gói/Tháo N bộ combo …" — truy được vì sao hàng lẻ giảm.
- **Ảnh hưởng:** migration `V9__inventory_logs.sql` (bảng có trong báo cáo, thêm `combo_id`). `/admin/combos/{id}/pack|unpack`
  mở cho EMPLOYEE.

## Đánh giá sản phẩm / combo (2026-11-06)

Bổ sung cho D-09 (D-09 vẫn giữ nguyên: 1 đánh giá / user / mặt hàng, chỉ khi đã mua, chủ sửa/xoá cứng được).

### 2026-11-06 — D-35: Điểm trung bình và số lượt đánh giá tính bằng `@Formula`
- **Bối cảnh:** BR-10 cấm lưu cột tổng hợp. `averageRating`/`reviewCount` cần có ở `ItemSummary` (mọi danh sách), `ProductDetail`,
  `ComboSummary`, `ComboDetail`, giỏ hàng — đang trả cứng `null`/0.
- **Quyết định:** `Product` và `ProductCombo` có 2 thuộc tính chỉ đọc (`@Formula`): `averageRating` =
  `ROUND(AVG(rating), 1)` và `reviewCount` = `COUNT(*)` trên `reviews` của mặt hàng, **bỏ đánh giá bị ẩn**. Cùng cách với
  `salePrice` (D-30). Endpoint `.../reviews/summary` dùng cùng điều kiện nên không lệch.
- **Lý do:** đúng BR-10; catalog/combo/cart không gọi sang module `review`; mọi nơi map DTO dùng được ngay, không N+1.
- **Đánh đổi:** entity của `catalog`/`combo` chứa SQL đọc bảng `reviews`; mỗi dòng thêm 2 subquery (có index
  `idx_reviews_product_id_created_at`, `idx_reviews_combo_id_created_at`).
- **Phương án khác:** cột tổng hợp + cập nhật khi viết/xoá (trái BR-10, dễ lệch); gọi `ReviewQueryService` theo lô ở từng nơi
  map DTO (phụ thuộc chéo nhiều module, dễ quên một nơi).

### 2026-11-06 — D-34: Bỏ trang "Đánh giá của tôi" (`/account/reviews`, `GET /users/me/reviews`)
- **Bối cảnh:** use case *Manage review* (báo cáo Phase1_v4) gắn với trang `/account/reviews`. Người dùng (Người 4) thấy trang
  này thừa vì khách luôn đánh giá từ đơn hàng hoặc trang mặt hàng.
- **Quyết định:** không làm `/account/reviews` và `GET /users/me/reviews`. *Manage review* thực hiện ở 2 nơi:
  trang chi tiết sản phẩm/combo (khối "Đánh giá của bạn": sửa/xoá) và từng dòng hàng ở `/account/orders/[id]` (nút "Xem đánh giá").
  Thêm `GET /reviews/mine?productId=|comboId=` để lấy đánh giá của chính mình cho 1 mặt hàng, và `OrderDetail.items[].myReviewId`.
- **Lý do:** bớt 1 trang + 1 endpoint, chức năng của use case vẫn đủ. Khi bảo vệ: nêu *Manage review* được dời sang 2 trang trên.
- **Phương án khác:** giữ trang riêng như báo cáo (thêm việc, trùng chức năng).

### 2026-11-06 — D-33: Tự làm mờ đánh giá có ngôn từ không phù hợp bằng từ điển
- **Bối cảnh:** người dùng muốn hệ thống tự phát hiện nội dung không lành mạnh và làm mờ, người xem bấm "Hiển thị" mới đọc.
  Upload ảnh/video trong đánh giá đã bị bỏ, chỉ còn chữ.
- **Quyết định:**
  - Chỉ dùng **từ điển từ cấm tiếng Việt** là file trong code (`backend/src/main/resources/moderation/vi-banned-words.txt`), nhóm sửa
    và commit; không có giao diện sửa từ điển. Từ điển chia `[accented]` (so trên chữ còn dấu — từ bỏ dấu sẽ trùng từ thường,
    vd. `lồn`/`lon`, `ngu`/`ngủ`), `[plain]` (so sau khi bỏ dấu), `[abbr]` (teencode, khớp nguyên token), `[allow]` (cụm hay bắt nhầm).
  - Trước khi so: chuẩn hoá Unicode NFC, bỏ ký tự vô hình, chữ thường, nối chữ cái đơn bị chèn ký tự (`đ.m` → `đm`), đổi leetspeak
    trên token lẫn chữ–số, gộp chữ lặp ≥ 3. So theo ranh giới từ (`dm` không khớp trong `admin`).
  - Chạy đồng bộ mỗi lần viết/sửa; bắt được → `moderation_status = SENSITIVE`, lưu `flagged_terms`. **Không chặn đăng.**
  - Giao diện **làm mờ cả nội dung** (tên, sao, ngày vẫn hiện) + cảnh báo + nút "Hiển thị" (CSS blur — mục đích tránh vô tình đọc,
    không phải giấu dữ liệu). Chủ đánh giá thấy rõ kèm ghi chú. Đánh giá bị mờ vẫn tính điểm.
  - Từ điển chỉ chứa từ thô tục, tình dục (nghĩa tục), lăng mạ, kỳ thị, đe doạ — **không** chứa từ chê bai sản phẩm.
- **Lý do:** miễn phí, chạy offline, kết quả xác định nên viết test được; dễ trình bày khi bảo vệ.
- **Giới hạn đã biết:** không hiểu ngữ cảnh; bỏ sót câu xúc phạm không dùng từ tục và từ tục viết không dấu trùng từ thường →
  nhân viên xử lý bằng "Ẩn" (D-31).
- **Phương án khác:** API AI kiểm duyệt (hiểu ngữ cảnh nhưng cần API key, tốn phí, chậm) — để ở hướng phát triển, cắm thêm sau
  interface `ContentModerator`; thay từ cấm bằng `***` (mất ngữ cảnh); chặn không cho đăng (khách bị chặn nhầm).

### 2026-11-06 — D-32: Lọc đánh giá theo số sao; tách danh sách và tổng quan
- **Bối cảnh:** api.md cũ trả `{averageRating, reviewCount, items}` từ `GET /products/{id}/reviews` — không khớp format phân trang
  chung (`data` là mảng + `pagination`) và không có phân bố sao để làm bộ lọc.
- **Quyết định:** `GET /products|combos/{id}/reviews?rating=1..5&page&limit` trả `[Review]` + `pagination`;
  `GET /products|combos/{id}/reviews/summary` trả `{averageRating, reviewCount, ratingCounts}`. Giao diện: thanh phân bố 5★→1★
  bấm để lọc + nút lọc "Tất cả · 5★ … 1★". Chỉ sắp xếp mới nhất trước.
- **Lý do:** giữ đúng format phân trang chung; lọc không làm đổi tổng quan.
- **Phương án khác:** nhét tổng quan vào mỗi trang danh sách (lặp dữ liệu, trái format chung).

### 2026-11-06 — D-31: Nhân viên ẩn/hiện lại/đánh dấu an toàn đánh giá; chỉ Admin xoá
- **Bối cảnh:** báo cáo không có chức năng quản trị đánh giá. Người dùng yêu cầu làm trong đợt này, cùng với làm mờ tự động (D-33).
- **Quyết định:**
  - Trang `/admin/reviews` (Employee + Admin): lọc theo khách/mặt hàng, loại, số sao, trạng thái (`VISIBLE`/`HIDDEN`/`SENSITIVE`).
  - **Ẩn** (bắt buộc lý do ≤ 500 ký tự), **Hiện lại**, **Đánh dấu an toàn** (`SENSITIVE` → `CLEARED`): Employee + Admin.
    **Xoá cứng**: chỉ Admin (khách viết lại được).
  - Thêm cột `reviews.is_hidden`, `hidden_reason`, `hidden_by`, `hidden_at`, `moderation_status`, `flagged_terms` (vẫn 22 bảng).
  - Đánh giá bị ẩn: không hiện công khai, không tính điểm; chủ thấy kèm lý do, **không sửa được** (`REVIEW_HIDDEN`), chỉ xoá;
    xoá rồi viết lại thì đi qua kiểm duyệt như mới (chấp nhận khả năng lách, nhân viên ẩn tiếp được).
  - Hành động của nhân viên không đổi `updated_at` (để "(đã chỉnh sửa)" chỉ phản ánh chủ sửa). Không gửi thông báo khi bị ẩn.
- **Lý do:** "Ẩn" giữ lại dấu vết để đối chiếu, xoá chỉ dành cho spam; cột trên `reviews` đủ dùng, không cần bảng nhật ký.
- **Phương án khác:** chỉ có xoá (mất dấu vết); bảng `review_moderation_logs` (vượt 22 bảng).

## Khuyến mãi — voucher và chiến dịch (2026-10-31)

### 2026-10-31 — D-30: Giá sau chiến dịch tính bằng một biểu thức SQL (`Product.salePrice`)
- **Bối cảnh:** BR-6 yêu cầu một hàm tính giá dùng cho hiển thị và đặt hàng; N2-14 yêu cầu `GET /products` lọc `minPrice`/`maxPrice`
  và sắp xếp theo **giá sau chiến dịch**. Danh sách sản phẩm đang dùng JPA `Specification` + `Sort` trên cột `price`.
- **Quyết định:**
  - Entity `Product` có thuộc tính chỉ đọc `salePrice` (`@Formula`): subquery lấy `MIN` giá sau giảm trên các chiến dịch hiệu lực chứa
    sản phẩm (PERCENTAGE → `ROUND(price × (100 − value) / 100)`, FIXED_AMOUNT → `GREATEST(price − value, 0)`), không có thì `price`.
  - `PricingService.unitPrice(Product)` trả `salePrice`; lọc/sắp xếp dùng thuộc tính `salePrice` trong `Specification`/`Sort`.
    Chỉ có một công thức (SQL) nên danh sách, chi tiết, giỏ, đặt hàng không thể lệch nhau.
  - "Hiệu lực" theo giờ của PostgreSQL (`now()`), không theo `Clock` của ứng dụng.
- **Lý do:** lọc/sắp xếp đúng khi có phân trang mà không viết lại query thành native; giá luôn đúng thời gian thực, không cần job.
- **Đánh đổi:** entity của `catalog` chứa SQL đọc bảng của `promotion`; mỗi lần đọc sản phẩm chạy thêm một subquery có index
  (`idx_discount_campaign_products_product_id`). Test liên quan thời gian đặt mốc tương đối với giờ DB.
- **Phương án khác:** cột `products.sale_price` tính sẵn + job (trễ, dễ lệch giá); tính trong Java sau khi lấy trang (sai khi lọc/sắp xếp).

### 2026-10-31 — D-29: Voucher công khai — khách nhập mã hoặc chọn từ danh sách; không có ví voucher cá nhân
- **Bối cảnh:** báo cáo chỉ có "Apply promotion code" (khách tự nhập). Không có kênh nào cho khách biết mã đang có.
- **Quyết định:**
  - Cột mới `vouchers.is_public` (mặc định `true`). Mã công khai hiện ở popup voucher trang `/cart` (`GET /vouchers/available`,
    tính trên giỏ hiện tại, kèm lý do chưa dùng được) và thanh PromoBar (`GET /vouchers/public`). Mã ẩn chỉ dùng được khi
    khách tự nhập (mã gửi riêng qua email, kênh ngoài).
  - Vẫn giữ ô nhập mã; luật áp dụng giữ nguyên BR-5 (ai có mã đều dùng được, mỗi khách 1 lần).
  - Không làm ví voucher cá nhân (`user_vouchers`), voucher tặng theo sự kiện, admin tặng mã cho từng khách — ghi vào hướng phát triển.
- **Lý do:** trải nghiệm gần với sàn TMĐT thật, chỉ thêm 1 cột + 2 endpoint, không đổi luật BR-5.
- **Phương án khác:** chỉ nhập mã (đúng báo cáo, nhưng khách không biết có mã nào); ví voucher cá nhân (thêm bảng, đổi BR-5, vượt Tier 2).

## Đặt hàng – thanh toán – giao hàng (2026-10-26)

### 2026-10-26 — D-28: Xử lý kết quả VNPay dùng chung cho Return URL và IPN; vận đơn GHN sau khi CONFIRMED
- **Bối cảnh:** BR-12 cũ: chỉ IPN đổi trạng thái, Return URL chỉ đọc. Khi chạy localhost, VNPay không gọi được IPN nên đơn
  không bao giờ được xác nhận. Người dùng (Người 1) yêu cầu một hàm dùng chung, gọi ở Return URL trước, chuẩn bị sẵn IPN.
- **Quyết định:**
  - `PaymentResultService.handlePaymentResult(method, params)` dùng chung cho `GET /api/vnpay/return` và `GET /api/vnpay/ipn`:
    kiểm chữ ký → tìm và khoá đơn theo `vnp_TxnRef` → số tiền khớp → payment ≠ PENDING thì bỏ qua (idempotent) → thành công
    (`vnp_ResponseCode` = `vnp_TransactionStatus` = `00`): payment `SUCCESS`, đơn `PENDING → CONFIRMED` (trừ kho); thất bại:
    payment `FAILED`, đơn `PAYMENT_FAILED`. Không thêm trạng thái "PAID": "đã thanh toán" = `payments.status = SUCCESS`.
  - Route theo yêu cầu: trang frontend `/payment/vnpay-return` (= `VNP_RETURN_URL`) gửi nguyên query cho
    `GET /api/vnpay/return`; IPN `GET /api/vnpay/ipn` trả `{RspCode, Message}` (00, 01, 02, 04, 97, 99). Thay
    `/payments/vnpay/return|ipn` cũ.
  - Return URL và IPN về cùng lúc: khoá dòng `orders` khiến chúng chạy lần lượt; lần sau nhận `ALREADY_PROCESSED` / `02`.
  - `vnp_TxnRef` = `orders.order_code` (duy nhất, mỗi đơn thanh toán một lần); `vnp_ExpireDate` = tạo đơn + `app.order.payment-timeout`.
  - Đơn chuyển `CONFIRMED` (VNPay đã trả / nhân viên xác nhận COD) phát `OrderStatusChangedEvent`; `OrderShipmentListener`
    (`@Async`, `AFTER_COMMIT`) tạo vận đơn GHN: COD thu hộ `final_amount`, VNPay thu hộ 0. Lỗi GHN không ảnh hưởng đơn — ghi
    `orders.shipping_order_error`, tạo lại được (`OrderShipmentService.createShipment`). Tắt bằng `app.ghn.auto-create-shipment`.
  - Cột bổ sung trên `orders`: `shipping_district_id`, `shipping_ward_code`, `shipping_order_code`, `shipping_order_error`.
- **Khi deploy:** khai báo IPN URL `https://<backend>/api/vnpay/ipn` ở cổng merchant VNPay; IPN là đường xử lý chính, Return URL
  chỉ là đường dự phòng (cùng hàm, an toàn khi lặp). Khách tự gọi lại Return URL không làm gì được vì phải có chữ ký đúng.
- **Phương án khác:** chỉ IPN (đúng BR-12 cũ) — không thử được ở localhost nếu không có ngrok.


### 2026-10-26 — D-27: Tích hợp GHN (giao hàng nhanh) cho địa chỉ, phí ship và vận đơn
- **Bối cảnh:** Người dùng (Người 1) yêu cầu tích hợp GHN staging: dropdown Tỉnh/Quận/Phường ở trang thanh toán, phí ship
  tự tính theo địa chỉ, tạo vận đơn khi đơn đã thanh toán. Thay thế D-17 (phí cố định) và quyết định 2025 "Không tích hợp
  API vận chuyển thật".
- **Quyết định:**
  - Module backend mới `shipping`: `GhnService` (tỉnh, quận, phường, gói dịch vụ, tính phí, tạo vận đơn, chi tiết vận
    đơn), `ShippingService` (quy tắc phí), API công khai `/api/shipping/*` (`api.md` 4.12). Token/ShopId chỉ ở backend
    (`app.ghn.*` ← biến `GHN_*` trong `.env`, backend nạp `.env` qua `spring.config.import`), không bao giờ ra frontend.
  - Danh mục địa chỉ dùng mã GHN (`ProvinceID`, `DistrictID`, `WardCode`); cache trong bộ nhớ `app.ghn.master-data-cache-ttl`.
  - Phí ship = phí GHN gói `app.ghn.service-type-id` từ kho (`GHN_FROM_DISTRICT_ID`, `GHN_FROM_WARD_CODE`). Sản phẩm chưa
    có cân nặng → cân kiện = tổng số món × `app.ghn.default-weight` (gram), kích thước kiện cố định `app.ghn.parcel-*`.
  - Giữ ngưỡng miễn phí của D-17: `subtotal − discount ≥ app.shipping.free-threshold` → khách trả 0, shop vẫn trả GHN.
    Bỏ `app.shipping.fee` (phí cố định).
  - Vận đơn GHN: shop trả phí GHN (`payment_type_id = 1`), mã đơn Campvivo làm `client_order_code`; thời điểm tạo vận đơn
    và các cột lưu trên `orders` chốt ở phần VNPay/đơn hàng (D-28).
  - Lỗi GHN (mạng, 4xx/5xx, chưa cấu hình, địa chỉ không giao được) → `502 SHIPPING_GATEWAY_ERROR`; chi tiết chỉ ghi log.
- **Lý do:** Phí ship thật theo vùng, có mã vận đơn để theo dõi — sát thực tế hơn cho demo; GHN có môi trường staging miễn phí.
- **Hạn chế:** cân nặng ước lượng theo số món; địa chỉ khách lưu ở trình duyệt (`users.address` chỉ có chuỗi, D-02) nên
  địa chỉ cũ không có mã GHN phải chọn lại.
- **Phương án khác:** giữ phí cố định (D-17) — đơn giản nhưng người dùng yêu cầu GHN; gọi GHN từ frontend — lộ token.

## Đồng bộ theo báo cáo Phase1_v4 (2026-10-17)

### 2026-10-17 — D-00: Báo cáo Phase1 là nguồn yêu cầu gốc
- **Bối cảnh:** Báo cáo đồ án (Phase1_v4, chương 2: phân hệ, actor, use case, 22 bảng) được
  viết sau bộ docs ban đầu và mở rộng phạm vi đáng kể.
- **Quyết định:** Báo cáo Phase1 là nguồn yêu cầu gốc. `docs/` là bản kỹ thuật hoá của báo
  cáo: chi tiết hơn (cột, quy tắc, API) nhưng không được mâu thuẫn. Mọi chỗ docs bổ sung hoặc
  lệch so với báo cáo phải có mục trong file này. Ánh xạ use case → FR → API → route → bảng:
  `docs/03-san-pham/use-cases.md`.
- **Lý do:** Code phải khớp báo cáo để bảo vệ đồ án; agent cần một nguồn chi tiết đủ để sinh code.

### 2026-10-17 — D-01: Bỏ chức năng cho thuê
- **Quyết định:** Không làm cho thuê (rental). Xoá module `rental`, bảng/route Tier 3 cũ.
- **Lý do:** Báo cáo Phase1_v4 không còn chức năng này.
- Thay thế mục "Chọn bán là chính, thuê là phụ lục" bên dưới.

### 2026-10-17 — D-02: Không có sổ địa chỉ
- **Quyết định:** `users` có một địa chỉ mặc định (`phone`, `address`, nullable). Khi checkout,
  form tự điền từ hồ sơ, khách sửa được cho từng đơn; tuỳ chọn "lưu làm mặc định" cập nhật lại
  `users`. `orders` lưu snapshot người nhận (`recipient_name`, `recipient_phone`,
  `shipping_address`).
- **Lý do:** Báo cáo v4 đã bỏ use case "Manage address book".
- **Phương án khác:** bảng `user_addresses` — bị loại vì không có trong báo cáo.

### 2026-10-17 — D-03: Combo là mặt hàng riêng, có tồn kho riêng
- **Bổ sung bởi D-21 (2026-10-24):** tồn kho combo tăng/giảm bằng đóng gói/tháo, trừ/trả kho phân loại thành phần.
- **Quyết định:** `product_combos` có `stock_quantity`, `reserved_quantity` riêng. Combo được
  xem như bộ đóng gói sẵn, nhập kho theo bộ; tồn kho combo KHÔNG liên quan tồn kho sản phẩm
  con. `combo_items` chỉ dùng để hiển thị "combo gồm những gì", sửa thoải mái không ảnh hưởng
  đơn hàng.
- **Lý do:** Đơn giản hoá giữ chỗ/khoá tồn kho (không phải khoá nhiều sản phẩm con cho 1 combo).
- **Đánh đổi:** Nếu thực tế kho chỉ có hàng lẻ và ghép combo từ hàng lẻ thì mô hình này có thể
  bán vượt hàng thật. Chấp nhận vì giả định combo là bộ đóng gói sẵn.
- **Phương án khác:** gộp combo vào bảng `products` (`type = COMBO`) — gọn code hơn nhưng lệch
  báo cáo (báo cáo có ProductCombo riêng).

### 2026-10-17 — D-04: Giỏ hàng không chốt giá
- **Quyết định:** `cart_items` không có cột giá. Giỏ hàng luôn hiển thị giá hiện hành. Giá
  được chốt khi tạo đơn và lưu vào `order_items`. Client gửi `expectedTotal` khi đặt hàng;
  server tính lại, lệch thì trả `409 PRICE_CHANGED`.
- **Lý do:** Tránh bán theo giá cũ đã hết hiệu lực (chiến dịch hết hạn, admin sửa giá nhập
  nhầm); giỏ hàng không phải cam kết mua bán.
- Thay thế BR-4 cũ ("giá lấy theo `cart_items.price_at_add`"). Code hiện có
  `CartItem.priceAtAdd` phải bỏ khi viết lại module cart.

### 2026-10-17 — D-05: Chat hỗ trợ khách ↔ nhân viên; SupportMessage thêm `is_from_staff`
- **Quyết định:** Hiện chỉ làm chat giữa khách và Employee/Admin. Bảng `support_messages` giữ
  đúng các cột của báo cáo (`id`, `content`, `created_at`, `user_id`) và thêm đúng 1 cột
  `is_from_staff`. `user_id` LUÔN là khách hàng (chủ hội thoại); nhân viên trả lời thì ghi
  `user_id` = khách, `is_from_staff = true`.
- **Lý do:** 4 cột của báo cáo không đủ cho chat hai chiều (tin trả lời không biết thuộc khách
  nào). Thêm 1 cột là tối thiểu.
- **Hạn chế đã biết:** không lưu nhân viên nào trả lời; không có trạng thái đã đọc. Chatbot AI
  (giai đoạn sau) cần migration bổ sung (vd. đổi `is_from_staff` thành `sender_type`).
- **Phương án khác:** `receiver_id` — biết nhân viên nào trả lời, nhưng nhóm chọn phương án đơn
  giản hơn.

### 2026-10-17 — D-06: Yêu thích được cả bài viết
- **Quyết định:** `favorites` có `product_id`, `combo_id`, `article_id` (đúng 1 cột khác NULL).
- **Lý do:** Use case "Add to favorite" trong báo cáo gồm sản phẩm, combo, bài viết.

### 2026-10-17 — D-07: Có duyệt trả hàng; trả nguyên đơn; hoàn tiền thủ công
- **Bước "xác nhận đã nhận hàng" bị D-41 (2026-11-23) bỏ: duyệt là hoàn tất.**
- **Quyết định:** Khách gửi yêu cầu trả hàng cho đơn COMPLETED trong thời hạn cấu hình (mặc
  định 7 ngày). Employee/Admin duyệt/từ chối, rồi xác nhận đã nhận hàng → cộng lại tồn kho, đơn
  chuyển `RETURNED`. Trả nguyên đơn, mỗi đơn tối đa 1 yêu cầu. Hoàn tiền xử lý ngoài hệ thống.
- **Lý do:** Báo cáo có ReturnRequest với "trạng thái xử lý" nhưng thiếu use case xử lý; trả
  từng phần và hoàn tiền tự động quá phạm vi.

### 2026-10-17 — D-08: Thanh toán VNPay + COD, MoMo để sau
- **Quyết định:** Tích hợp VNPay sandbox và COD. Thiết kế interface `PaymentGateway` để bổ sung
  MoMo sau mà không sửa `OrderService`.
- **Lý do:** Một cổng online trước để giảm rủi ro tiến độ.
- **Giả định:** vẫn giữ COD (cần nhóm xác nhận lại nếu muốn bỏ).

### 2026-10-17 — D-09: Review gộp rating + nội dung; khách xoá được
- **Quyết định:** Bảng `reviews` (báo cáo v4 gộp Rating + Comment). Mỗi (user, sản phẩm) và
  (user, combo) tối đa 1 review. Chỉ viết khi đã mua (đơn COMPLETED). Chủ review sửa được và xoá
  cứng được; xoá xong được viết lại.
- **Lý do:** Báo cáo không có `order_id` trong Review → kiểm tra "đã mua" bằng truy vấn đơn
  hàng; xoá cứng tránh vướng unique constraint.

### 2026-10-17 — D-10: OTP qua email cho xác thực email và đặt lại mật khẩu
- **Quyết định:** OTP 6 chữ số, lưu hash trên `users` (`otp_code_hash`, `otp_purpose`,
  `otp_expires_at`, `otp_attempts`, `otp_last_sent_at`). Không tạo bảng token riêng.
- **Lý do:** Báo cáo v4 chỉ định xác thực bằng mã; giữ đúng 22 bảng. Mỗi user chỉ có tối đa 1
  OTP hiệu lực tại một thời điểm (OTP mới ghi đè OTP cũ).

### 2026-10-17 — D-11: Đăng xuất bằng `token_version`
- **Quyết định:** JWT chứa `tokenVersion`. Logout (và đổi/đặt lại mật khẩu, khoá tài khoản) tăng
  `users.token_version` → mọi JWT cũ bị từ chối.
- **Đánh đổi:** đăng xuất là đăng xuất mọi thiết bị. Muốn đăng xuất từng thiết bị cần bảng
  refresh token (không làm).
- **Giả định:** nhóm chưa phản đối; đổi lại thì cập nhật mục này và `authentication.md`.

### 2026-10-17 — D-12: Schema vật lý PostgreSQL, giữ đúng 22 bảng
- **Quyết định:** Sơ đồ trong báo cáo là mức logic. Schema vật lý: tên bảng snake_case số
  nhiều (`users`, `orders` — tránh từ khoá `user`, `order`), cột snake_case, `BIGINT GENERATED
  ALWAYS AS IDENTITY`, `timestamptz`, `boolean`, tiền `NUMERIC(19,0)` (VND, Java `BigDecimal`,
  JSON số nguyên). Không thêm bảng ngoài 22 bảng của báo cáo; chỗ thiếu bổ sung bằng cột (danh
  sách ở `database.md` mục 2).
- Thay thế quy tắc cũ "tiền dùng `NUMERIC(12,2)`".

### 2026-10-17 — D-13: Giữ cơ chế Tier để xếp lịch
- **Quyết định:** Báo cáo không chia tier, docs vẫn chia Tier 1/2/3 (xem `features.md`) để ưu
  tiên trong 12 tuần. Tier 3 = MoMo, chatbot AI (chưa làm).

### 2026-10-17 — D-14: Viết lại migration V1/V2
- **Bối cảnh:** `V1__init_tier1.sql`, `V2__tier2.sql` chỉ là placeholder (comment), chưa chạy
  trên môi trường nào.
- **Quyết định:** Được thay bằng migration đầy đủ 22 bảng (một lần duy nhất, qua plan riêng).
  Từ sau đó áp dụng nghiêm quy tắc "không sửa migration đã merge".
- **Cập nhật 2026-10-23:** placeholder đã được thay bằng `V1__users.sql` (F-05). Các bảng còn lại thêm
  bằng migration riêng theo từng người (F-06 → F-09), không gộp 22 bảng một lần.

### 2026-10-17 — D-15: Realtime bằng WebSocket (STOMP)
- **Quyết định:** Thông báo realtime và chat hỗ trợ dùng chung Spring WebSocket + STOMP, xác
  thực JWT khi CONNECT. Side-effect (thông báo, email) chỉ chạy sau commit qua
  `@TransactionalEventListener(phase = AFTER_COMMIT)`.
- **Lý do:** Một hạ tầng cho cả hai tính năng; không gửi thông báo/email cho giao dịch rollback.
- **Phương án khác:** SSE cho thông báo — một chiều, không dùng được cho chat.

### 2026-10-17 — D-16: Brand và phân loại bài viết không có bảng riêng
- **Quyết định:** `products.brand` (varchar, nullable) phục vụ trang `/brands`;
  `articles.category` (BLOG / JOURNAL / GUIDE) phục vụ `/blog`, `/journal`, `/guides`;
  `discount_campaigns.slug` phục vụ `/promotions/[slug]`.
- **Lý do:** Frontend đã có các trang này; báo cáo không có bảng tương ứng; thêm cột rẻ hơn thêm bảng.

### 2026-10-17 — D-17: Phí vận chuyển cố định qua cấu hình
- **Đã bị thay thế bởi D-27 (2026-10-26):** phí ship lấy từ GHN; chỉ giữ ngưỡng miễn phí `app.shipping.free-threshold`.
- **Quyết định:** `shipping_fee` = phí cố định (`app.shipping.fee`, mặc định 30000); miễn phí khi
  `subtotal − discount_amount ≥ app.shipping.free-threshold` (mặc định 1000000). Không tính theo
  vùng/khối lượng.
- **Giả định:** nhóm chưa chốt con số; chỉ đổi giá trị cấu hình, không đổi code.

### 2026-10-17 — D-18: Admin dùng Ant Design, tách root layout (store)/(admin)
- **Bối cảnh:** Storefront dùng CSS thuần chép từ trang tham khảo (`styles/shop/*`, có selector toàn
  cục `header`, `footer`). Trong App Router, CSS đã nạp không bị gỡ khi điều hướng phía client, nên
  admin dùng chung root layout sẽ bị dính style storefront. Admin có nhiều trang bảng/form.
- **Quyết định:**
  - Hai root layout bằng route group: `app/(store)/layout.tsx` (storefront, tài khoản, auth — nạp CSS
    storefront) và `app/(admin)/layout.tsx` (admin — Ant Design). Không còn `app/layout.tsx` chung.
    Chuyển giữa hai bên luôn tải lại toàn trang → CSS tách hẳn. URL không đổi.
  - Admin dùng **Ant Design 5** (`antd`, `@ant-design/icons`, `@ant-design/nextjs-registry`), locale
    `vi_VN`, màu chủ đạo `#2f6a3f`. Storefront giữ CSS hiện có, không dùng antd.
  - URL không khớp route nào → catch-all `(store)/[...notFound]` → trang 404 storefront. Trang admin có
    trong menu nhưng chưa làm → catch-all `(admin)/admin/[...slug]` hiển thị "đang xây dựng".
- **Lý do:** antd có sẵn Table, Form, Upload, TreeSelect, DatePicker — rút ngắn đáng kể thời gian làm
  ~12 trang admin; tách root layout là cách chuẩn của Next để cô lập CSS.
- **Phương án khác:** Tailwind + tự viết component (tốn công); app admin riêng (trùng types/services,
  thêm deploy và CORS).
- Thay thế dòng "CSS: Tailwind (admin, component mới)" cũ trong `tech-stack.md`.

### 2026-10-23 — D-19: Chưa seed dev bằng `V6__seed_dev.sql`; tạm chèn tay tài khoản mẫu
- **Bối cảnh:** Roadmap F-12 định seed bằng `V6__seed_dev.sql` (tài khoản, danh mục, sản phẩm, combo, voucher...). Hiện chỉ có
  `V1__users.sql`; các bảng khác thuộc F-06 → F-09 của người khác chưa vào `dev`. Cần tài khoản ADMIN/EMPLOYEE/CUSTOMER
  để thử đăng nhập và điều hướng theo role.
- **Quyết định:** Chưa tạo `V6`. Mỗi người tự chèn 3 tài khoản bằng SQL idempotent (`local-development.md`). F-12 làm sau khi
  F-06 → F-09 đã merge.
- **Lý do:** Chèn seed có phiên bản lớn (V6) trước khi V2–V5 tồn tại thì Flyway dự kiến báo lỗi *"Detected resolved migration
  not applied to database"* trên mọi DB đã chạy V6 (chưa tái hiện, suy ra từ hành vi mặc định `out-of-order=false`). Dữ liệu
  danh mục/sản phẩm cũng thuộc người khác.
- **Phương án khác (chưa thử):** migration lặp lại `R__seed_dev_*.sql` (Flyway luôn chạy sau mọi migration có phiên bản).
- **Cảnh báo triển khai:** `application.yml` đang đặt `spring.profiles.active: dev` mặc định. Khi làm seed chính thức phải
  chỉ nạp thư mục seed ở profile `dev` và bắt buộc đặt profile khi triển khai (`deployment.md`), kẻo tài khoản mẫu với mật
  khẩu công khai được tạo trên production.

### 2026-10-23 — D-20: Phân loại hàng một chiều, cùng giá, chưa dùng SKU; thông số dạng danh sách
- **Phần phân loại đã bị thay thế bởi D-24 (2026-10-24): bỏ biến thể.** Phần `specs` và
  `short_description` vẫn giữ.
- **Bối cảnh:** Dữ liệu mock (lấy làm dữ liệu thật) có ~140/400 sản phẩm nhiều màu/size, tồn kho
  riêng từng loại; trang chi tiết storefront có chọn phân loại và bảng thông số. Thay thế quyết định
  2025 "Không dùng biến thể".
- **Quyết định:**
  - Bảng `product_variants`; **mọi sản phẩm có ≥ 1 biến thể**. Sản phẩm đơn có 1 biến thể ẩn tên
    "Mặc định" (`products.variant_label` = NULL). Sản phẩm nhiều loại: `variant_label` (vd. "Màu sắc")
    + 1–50 biến thể, tên không trùng (không phân biệt hoa thường).
  - **Một chiều** (chỉ Màu *hoặc* Size, không tổ hợp Màu × Size).
  - **Giá ở sản phẩm**, mọi biến thể cùng giá. Không có SKU (chưa cần mã kho/barcode).
  - Tồn kho/giữ chỗ (BR-1, BR-2) ở **cấp biến thể**; tồn kho sản phẩm = tổng. `cart_items` và
    `order_items` có `variant_id`. Biến thể còn tồn/giữ chỗ không xoá được — chỉ tắt.
  - `products.specs` JSONB = danh sách `{name, value}` có thứ tự, cấu trúc giống nhau cho mọi loại
    hàng; admin tự nhập từng dòng, không có schema riêng từng danh mục.
  - Thêm `short_description`. (Ban đầu có thêm `warranty` — đã gỡ ngày 2026-10-24 vì không có trong thiết
    kế DB gốc và chưa được duyệt.)
- **Lý do:** Đủ để bán đúng dữ liệu đang có mà không phải làm ma trận biến thể/giá riêng/SKU.
- **Ảnh hưởng:** Người 1 (giỏ hàng, đơn hàng) khoá và trừ kho theo `ProductVariant`; báo cáo cần bổ
  sung bảng ProductVariant vào ERD.

### 2026-10-24 — D-21: Khung thông số khai báo theo danh mục
- **Đã bỏ (D-25, 2026-10-24).**
- **Bối cảnh:** D-20 để "khung theo danh mục" là gợi ý tự rút từ thông số của sản phẩm đã có. Admin không
  biết trước khung gồm gì, dữ liệu mock lẫn tên trùng nghĩa, danh mục mới thì khung rỗng.
- **Quyết định:** `categories.spec_template` (JSONB, mảng tên thông số, ≤ 30) do admin khai báo ở trang
  Danh mục. Danh mục không khai báo thì **thừa hưởng** khung của danh mục cha gần nhất
  (`GET /api/admin/categories/{id}/spec-template`). Form sản phẩm điền sẵn các dòng theo khung khi chọn danh
  mục; vẫn thêm được dòng ngoài khung. Cấu trúc `products.specs` không đổi. Gợi ý tự rút từ dữ liệu
  (`/spec-names`) chỉ còn dùng làm gợi ý khi gõ và nút "Lấy gợi ý từ sản phẩm" khi soạn khung.
- **Lý do:** giống "thuộc tính theo ngành hàng" của Shopee/Shopify nhưng gọn: chỉ tên thông số, không có
  kiểu dữ liệu, không bắt buộc.
- **Ảnh hưởng:** migration `V3__category_spec_template.sql`; báo cáo bổ sung thuộc tính specTemplate cho
  Category.

### 2026-10-24 — D-22: Đóng gói combo trừ kho sản phẩm thành phần
- **Bối cảnh:** D-03 cho combo tồn kho riêng nhưng không trừ kho sản phẩm con → có thể bán vượt hàng thật
  khi combo được ghép từ hàng lẻ.
- **Quyết định:** giữ D-03 (combo là mặt hàng riêng, tồn kho theo bộ; khách mua combo chỉ giữ chỗ/trừ kho
  combo — giỏ hàng, đơn hàng không đổi). Thêm thao tác admin:
  - **Đóng gói N bộ:** kiểm tra đủ hàng khả dụng, trừ `N × số lượng` ở từng sản phẩm thành phần và cộng N vào
    kho combo, trong một transaction (khoá combo rồi các sản phẩm theo id tăng dần). Thiếu → `OUT_OF_STOCK`.
  - **Tháo N bộ** (≤ số bộ chưa bị giữ chỗ): trả hàng về từng sản phẩm, trừ kho combo.
  - Combo còn bộ đã đóng gói thì không đổi được thành phần (tháo hết trước).
  - Chưa ghi `inventory_logs` (làm cùng module Tồn kho).
- **Ảnh hưởng:** không đổi cấu trúc bảng (`combo_items` giữ nguyên như báo cáo). Bản đầu gắn mỗi dòng với
  một phân loại (`combo_items.variant_id`, migration V4) — đã gỡ cùng D-24.

### 2026-10-24 — D-23: Combo chỉ gắn danh mục cấp 1
- **Bối cảnh:** combo có trang riêng (`/combos`), danh mục chỉ để lọc/nhóm; chọn tới cấp 3 như sản phẩm là thừa.
- **Quyết định:** giữ `product_combos.category_id` (không đổi DB) nhưng chỉ nhận danh mục gốc (`parent_id IS NULL`);
  danh mục con → 400 `fieldErrors.categoryId`. Form và bộ lọc combo chỉ liệt kê danh mục cấp 1.

### 2026-10-24 — D-24: Bỏ biến thể, quay về mỗi mặt hàng là một sản phẩm
- **Bị D-37 (2026-11-07) thay thế: biến thể tối đa 2 chiều, cùng giá.**
- **Bối cảnh:** thiết kế gốc (quyết định 2025 "Không dùng biến thể", báo cáo Phase1) không có biến thể. D-20
  thêm phân loại một chiều để bán đúng dữ liệu mock, nhưng kéo theo đổi giỏ hàng, đơn hàng (của thành viên
  khác), combo theo phân loại, và còn phát sinh thêm (ảnh theo phân loại, tồn kho theo phân loại…).
- **Quyết định:** bỏ hẳn biến thể, áp dụng lại quyết định 2025:
  - Không có bảng `product_variants`, cột `products.variant_label`, `combo_items.variant_id`.
  - `products.stock_quantity`, `reserved_quantity` như thiết kế gốc; BR-1, BR-2 tính trên sản phẩm.
  - Màu/size cần bán và quản lý tồn riêng → tạo sản phẩm riêng (vd. "Áo mưa Coleman – Tím – S/M").
  - Giữ `specs`, `short_description` (D-20).
  - Giỏ hàng, đơn hàng trả về đúng mã gốc (theo `product_id`).
- **Dữ liệu:** seed V2 lấy tồn kho mỗi sản phẩm = tổng tồn các phân loại cũ. DB local được chuyển bằng SQL
  (không xoá dữ liệu), migration V1/V2/V5 sửa tại chỗ, V4 xoá.
- **Ảnh hưởng:** báo cáo không cần bổ sung bảng ProductVariant.

### 2026-10-24 — D-25: Bỏ khung thông số theo danh mục
- **Bối cảnh:** D-21 cho mỗi danh mục một khung tên thông số (kèm gợi ý rút từ sản phẩm đang có) để form sản
  phẩm điền sẵn. Thực tế thông số mỗi sản phẩm mỗi khác, admin phải duy trì khung ở trang Danh mục mà ít dùng.
- **Quyết định:** bỏ khung và gợi ý. Form sản phẩm chỉ có các dòng "Tên – Giá trị" để tự nhập (thêm/xoá/đổi thứ
  tự). Xoá cột `categories.spec_template` (migration V3 xoá; DB local bỏ cột, giữ dữ liệu khác) và hai API
  `GET /admin/categories/{id}/spec-template`, `/spec-names`.
- **Ảnh hưởng:** bảng `categories` về đúng thiết kế gốc; báo cáo không cần thuộc tính specTemplate.

### 2026-10-24 — D-26: Ảnh combo = ảnh tự tải lên + ảnh sản phẩm thành phần
- **Bối cảnh:** combo là bộ các sản phẩm đã có ảnh; bắt admin tải ảnh riêng cho mọi combo thì thừa, nhưng vẫn cần ảnh
  riêng khi muốn (ảnh chụp cả bộ). `images.image_url` là duy nhất toàn bảng nên không chép trùng URL ảnh sản phẩm
  sang combo được.
- **Quyết định:** combo vẫn có ảnh tự tải lên (`images.combo_id`, không bắt buộc, ≤ 10, có ảnh thì đúng 1 ảnh chính).
  Ảnh hiển thị = ảnh tự tải lên (ảnh chính trước) rồi ảnh chính của từng sản phẩm thành phần theo thứ tự dòng, bỏ trùng.
  Ảnh đại diện = ảnh chính tự tải lên, chưa có thì ảnh của sản phẩm thành phần đầu tiên có ảnh. Ảnh sản phẩm không
  lưu sang combo — đổi ảnh sản phẩm thì combo hiển thị theo.
- **Dữ liệu:** không đổi cấu trúc bảng. Seed V5 không còn chèn ảnh riêng cho combo (dùng ảnh sản phẩm).

---

## Quyết định trước đó

### 2025 (đầu dự án) — Chọn "bán là chính, thuê là phụ lục"
- **Đã bị thay thế bởi D-01 (2026-10-17): bỏ cho thuê.**
- **Bối cảnh:** Ý tưởng ban đầu là web cho thuê đồ dã ngoại thuần túy; sau đó cân nhắc theo
  mô hình WeTrek (vừa bán vừa thuê, nhiều biến thể, tích hợp vận chuyển thật).
- **Quyết định:** Tier 1 = bán hàng đầy đủ vòng đời; Tier 2 = các tính năng nâng cao
  (combo, khuyến mãi, đánh giá, thông báo, dashboard, gợi ý); Tier 3 = cho thuê giới hạn,
  chỉ mở sau mốc tuần 9 nếu Tier 1+2 ổn định.
- **Lý do:** Nhóm 4 người, 3 tháng, ưu tiên an toàn tiến độ. Làm cả mua lẫn thuê đồng thời
  với đầy đủ biến thể sản phẩm và tích hợp vận chuyển thật là quá tải cho quy mô đồ án.
- **Phương án khác đã cân nhắc:** Clone toàn bộ mô hình WeTrek (bán + thuê + biến thể +
  vận chuyển thật) — bị loại vì khối lượng nghiệp vụ gấp nhiều lần, rủi ro vỡ tiến độ cao.

### 2025 — Không dùng biến thể sản phẩm (variants)
- **Bị D-20 (2026-10-23) thay thế, rồi được áp dụng lại bởi D-24 (2026-10-24).**
- **Bối cảnh:** Tài liệu tham khảo (mô hình Campvivo mở rộng) có `product_variants`,
  `rental_variant_pricing` cho màu/size/chất liệu.
- **Quyết định:** Không tạo bảng biến thể riêng. Mỗi sản phẩm (vd. "Lều 2 người") là 1 bản
  ghi `products` độc lập.
- **Lý do:** Đồ dã ngoại (lều, bếp, túi ngủ) không cần biến thể phức tạp như quần áo/giày;
  thêm biến thể chỉ tốn effort mà không tăng điểm kỹ thuật tương xứng.

### 2025 — Không tích hợp API vận chuyển thật
- **Đã bị thay thế bởi D-27 (2026-10-26): tích hợp GHN staging.**
- **Quyết định:** Mô phỏng trạng thái vận đơn (nhân viên cập nhật thủ công
  CONFIRMED→SHIPPING→COMPLETED), không gọi API thật của đơn vị vận chuyển.
- **Lý do:** Tích hợp bên thứ ba rủi ro thời gian cao (cần đăng ký doanh nghiệp, chờ duyệt),
  không phải trọng tâm kỹ thuật của đồ án.
