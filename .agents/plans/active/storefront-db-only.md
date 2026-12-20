# Plan: Cửa hàng chỉ dùng dữ liệu DB (bỏ đọc mock)

- **Ngày tạo:** 2026-12-04
- **Người/agent phụ trách:** Nguyen Khai Hung + Claude Code
- **Tier:** 1 (catalog) + 2 (combo, article, promotion hiển thị)
- **Module backend liên quan:** inventory (sửa lỗi); không đổi schema, không thêm API
- **Module/feature frontend liên quan:** layout (menu, promo bar), home, catalog (danh mục, /products, thương hiệu), product, cart, content (/pages)

## Mục tiêu
Mọi trang cửa hàng lấy dữ liệu từ DB qua API có sẵn; không còn đọc `src/mocks/` (thư mục vẫn giữ trong repo theo yêu cầu).
Đồng thời sửa lỗi xuất kho biến thể và tối ưu dung lượng trang.

## Phạm vi (trong/ngoài)
- Trong phạm vi (đã chốt với chủ module — hướng 1, KHÔNG thêm bảng/cột/migration):
  - Menu: danh mục + combo + kiến thức + "Thương hiệu" sinh từ `products.brand` (gọn) + "Khuyến mãi"; gọi API song song; bỏ khối ảnh mock bên phải.
  - Trang chủ: hero = banner chiến dịch đang chạy (nếu có), không có thì khối giới thiệu dùng ảnh sản phẩm; dải sản phẩm tự sinh
    (đang giảm giá, hàng mới, theo nhóm danh mục); ô danh mục nổi bật từ `categories` + ảnh sản phẩm bán chạy; tên hãng dạng chữ;
    khối Kiến thức. Bỏ Campers, link phổ biến, đoạn SEO, danh sách cửa hàng.
  - Danh mục: bỏ banner/ảnh mock; ảnh danh mục con = ảnh sản phẩm bán chạy.
  - `/products`: ô danh mục cấp 1 + dải sản phẩm từng nhóm, từ DB.
  - Thương hiệu: `/brands` và `/brands/[slug]` từ `GET /brands` + `GET /products?brand=`; lọc danh mục bằng `?category=`.
    Các slug ghép cũ kiểu `tui-ngu-coleman` → 404.
  - `/pages/[slug]` (11 trang), khối chính sách ở trang sản phẩm và giỏ hàng: nội dung tĩnh của Campvivo trong code
    (không phải mock), khớp cấu hình thật (đổi trả 7 ngày, phí ship, VNPay/COD).
  - Bỏ khối "bình luận" giả (localStorage) ở danh mục / thương hiệu / /products.
  - Sửa lỗi: xuất kho biến thể xuống dưới số đang giữ chỗ → 500 (phải là 400 `INVALID_STOCK_ADJUSTMENT` kèm số tối đa xuất được).
- Ngoài phạm vi: bảng brands/banners/static_pages, cột ảnh danh mục; xoá thư mục mock; giao diện mobile.

## Thứ tự thực hiện
1. Backend: sửa `AdminInventoryService.adjustVariant` + test.
2. `services/catalogService.ts`: menu, trang chủ, danh mục, /products, thương hiệu chỉ dùng API; bỏ hàm đọc mock.
3. Nội dung tĩnh Campvivo: `lib/storeContent.ts` (trang chính sách, khối trang sản phẩm, giỏ hàng, promo bar mặc định).
4. Sửa các trang/component dùng mock; bỏ CategoryComments.
5. Kiểm tra: tsc, `agent-lint.sh`, test backend, rà link toàn site, đo dung lượng trang.
6. Cập nhật `pages.md`, `.agents/progress.md`.

## Ảnh hưởng tới hệ thống hiện có
- Không đổi DB/API. Link cũ chỉ có trong mock (trang thương hiệu ghép, danh mục mock) → 404.
- Header nhẹ hơn (bỏ ~400 link thương hiệu mock).

## Cách test
- Script rà link (scratchpad) cho header, footer, trang chủ, danh mục, thương hiệu, /pages, bài viết.
- Test backend `AdminInventoryControllerTest` thêm ca xuất dưới số giữ chỗ.

## Bổ sung khi làm (đã chốt với chủ module)
- Trang chính sách lưu thành bài viết loại `PAGE` (V19 chỉ sửa CHECK của `articles.category`; seed V20 11 trang) — D-50.
  Trang tổng hợp `/pages`, link "Hỗ trợ & chính sách" trên header, 3 cam kết ở trang sản phẩm dẫn tới trang chính sách.
- Seed V21 dọn mô tả sản phẩm (ảnh wetrek, link cấu trúc cũ). `ItemSummary.categoryId` cho lọc danh mục ở trang hãng.
- Giỏ hàng (module Người 1): không sửa file nào; `getCartData()` trả nội dung tĩnh Campvivo thay mock.

## Trạng thái
- [x] Đang làm
- [x] Đã test (backend 663/663; lint; rà 705 trang không link hỏng, không còn ảnh/chữ wetrek)
- [x] Đã cập nhật docs/ (database, api, pages, decisions D-50)
- [ ] Đã mở PR
