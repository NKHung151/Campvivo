# Danh sách trang (Routes)

Agent code frontend PHẢI dùng đúng route dưới đây — không tự đặt tên khác. Cột "API" là endpoint
nguồn dữ liệu (`docs/02-ky-thuat/api.md`). Trạng thái: ✅ đã có UI (dữ liệu mock), ⬜ chưa có.

## Public (Guest trở lên) — nhóm `src/app/(store)/(shop)/`
| Route | Trang | API | Trạng thái |
|---|---|---|---|
| `/` | Trang chủ, toàn bộ từ DB: banner chiến dịch đang chạy (chưa có thì khối giới thiệu với ảnh sản phẩm bán chạy), tên các hãng, Flash sale (đang giảm giá), dải "Hàng mới về" + mỗi nhóm danh mục cấp 1, ô danh mục nổi bật, bài viết mới | `/campaigns`, `/products`, `/products/best-sellers`, `/brands`, `/categories`, `/articles` | ✅ |
| `/products` | Ô các nhóm danh mục cấp 1 (ảnh = sản phẩm bán chạy) + một dải sản phẩm mỗi nhóm | `GET /categories`, `/products/best-sellers`, `/products` | ✅ |
| `/products/[slug]` | Chi tiết sản phẩm: ảnh, giá (gốc + sau chiến dịch), tồn kho khả dụng, thêm giỏ, yêu thích, đánh giá (điểm TB + phân bố sao, lọc theo sao, "Xem thêm", nội dung bị làm mờ kèm nút "Hiển thị", khối "Đánh giá của bạn" viết/sửa/xoá — FR-18), gợi ý mua kèm | `/products/{slug}`, `/products/{id}/reviews[/summary]`, `/reviews/mine`, `/reviews/eligibility`, `/products/{id}/recommendations`, `/users/me/favorites/ids`, `POST\|DELETE /favorites` | ✅ (yêu thích dùng API thật — chưa đăng nhập → /login, nhân viên → thông báo; đánh giá dùng API thật — đầu trang "Xem N đánh giá" / "Chưa có đánh giá"; khối "Đánh giá của bạn" theo người xem: Guest → đăng nhập, khách chưa nhận hàng → thông báo, nhân viên chỉ xem; đã bỏ mock `localStorage`. Gợi ý mua kèm chưa có) |
| `/categories/[slug]` | Sản phẩm theo danh mục (gồm danh mục con), bộ lọc, sắp xếp, phân trang 24/trang. Dùng chung `ListingView` với `/brands/[slug]`, `/combos`, `/promotions`: trạng thái nằm trên URL `?brand=&price=&sale=1&stock=1&sort=&page=` | `GET /products?category=` | ✅ |
| `/combos?category=` | Danh sách combo, lọc theo danh mục cấp 1; giá gạch = tổng giá lẻ. Mục "Combo" trên menu chính | `GET /combos` | ✅ |
| `/combos/[slug]` | Chi tiết combo: thành phần, giá combo, tồn kho, thêm giỏ, yêu thích, đánh giá (giống trang sản phẩm), gợi ý | `/combos/{slug}`, `/combos/{id}/reviews[/summary]`, `/reviews/mine`, `/reviews/eligibility`, `/combos/{id}/recommendations`, `/users/me/favorites/ids`, `POST\|DELETE /favorites` | 🟡 (đã có ảnh, giá/tiết kiệm, tồn kho, danh sách món, mô tả, chọn số lượng + Mua ngay/Thêm vào giỏ, yêu thích, đánh giá (sao ở đầu trang + khối đánh giá dùng chung với trang sản phẩm); chưa có gợi ý) |
| `/brands`, `/brands/[slug]` | Thương hiệu (từ `products.brand`, slug = slugify(brand), không có logo — D-16). Trang hãng lọc theo danh mục cấp 2 bằng `?category=<slug>`; các trang ghép cũ kiểu `/brands/tui-ngu-coleman` → 404 | `GET /brands`, `GET /products?brand=` (`ItemSummary.categoryId`) | ✅ |
| `/search?q=` | Kết quả tìm kiếm: tab Sản phẩm (n) / Combo (n) / Bài viết (n). ✅ Sản phẩm và combo lấy từ `GET /search`, "Xem thêm" tải trang kế tiếp thật (24 mỗi lần, qua route `/api/search`); gõ không dấu được; từ khoá dưới 2 ký tự hoặc chỉ có ký hiệu hiện gợi ý thay vì báo lỗi. Tab Bài viết vẫn là dữ liệu mẫu cho tới khi trang chi tiết bài viết nối API (N2-10). Không có kết quả mà từ khoá gõ sai thì hiện "Có phải bạn muốn tìm …?" kèm liên kết. **Ô tìm kiếm ở header** có gợi ý khi gõ (từ 2 ký tự, chờ 250 ms sau khi ngừng gõ): danh sách sản phẩm / combo / bài viết (bài viết gắn nhãn "Bài viết" hoặc "Trang thông tin"), mũi tên lên xuống + Enter để chọn, Esc hoặc bấm ra ngoài để đóng, dòng cuối "Xem tất cả kết quả" | `GET /search`, `GET /search/suggestions` | ✅ (bài viết: mẫu) |
| `/promotions` | Khuyến mãi (mục "Khuyến mãi" trên menu chính, "Xem tất cả" của khối Flash sale): mọi sản phẩm đang giảm giá — gộp các chiến dịch, mỗi sản phẩm lấy mức giảm lớn nhất; lọc thương hiệu, khoảng giá, sắp xếp, phân trang; cột trái liệt kê các chiến dịch đang chạy | `GET /products?onSale=true`, `GET /campaigns` | ✅ |
| `/promotions/[slug]` | Trang chiến dịch giảm giá: banner, tên, thời gian kết thúc, mô tả, lưới sản phẩm (giá sau giảm + giá gốc + % giảm). Chưa bắt đầu/đã kết thúc/tắt → 404 | `GET /campaigns/{slug}` | ✅ (API thật) |
| `/guides`, `/guides/page/[n]`, `/guides/[slug]` | **Hướng dẫn chọn đồ** (`GUIDE`): danh sách bài, chi tiết bài | `GET /articles?category=GUIDE`, `/articles/{slug}` | ✅ API thật |
| `/blog`, `/blog/page/[n]`, `/blog/[slug]` | **Mẹo & kinh nghiệm** (`BLOG`) | `GET /articles?category=BLOG`, `/articles/{slug}` | ✅ API thật |
| `/journal`, `/journal/page/[n]`, `/journal/[slug]` | **Hành trình** (`JOURNAL`) | `GET /articles?category=JOURNAL`, `/articles/{slug}` | ✅ API thật |
| (chung 3 loại) | Mục "Kiến thức" trên header (3 loại × 3 bài mới nhất), footer, khối "Kiến thức outdoor" ở trang chủ; cột trái trang danh sách: chuyển nhanh 3 loại + bài mới nhất. Chỉ bài đã xuất bản; bài nháp, bài sai loại (vd. `/blog/<slug bài Hành trình>`), số trang vượt quá → 404. Tên loại ở `lib/articles.ts` | `GET /articles` | ✅ |
| `/pages` | **Hỗ trợ & chính sách**: tổng hợp mọi trang thông tin, chia nhóm (Mua hàng / Đổi trả & quyền lợi / Về Campvivo), mỗi mục có tóm tắt. Lối vào: link trên header, footer, đường dẫn của từng trang chính sách | `GET /articles?category=PAGE` | ✅ |
| `/pages/[slug]` | Trang thông tin / chính sách (bài viết loại PAGE — D-50, admin sửa ở trang Bài viết); cột trái mọi trang thông tin. Trang sản phẩm có 3 dòng cam kết dẫn tới trang giao hàng / đổi trả / thanh toán; tìm kiếm cũng ra các trang này | `GET /articles/{slug}`, `?category=PAGE` | ✅ |

## Auth — nhóm `src/app/(store)/(auth)/`
| Route | Trang | API | Trạng thái |
|---|---|---|---|
| `/login` | Đăng nhập (email + mật khẩu). Có thể mở dạng popup trên trang hiện tại, nhưng route là nguồn chuẩn; `?redirect=` để quay lại | `POST /auth/login` | ✅ (email + mật khẩu; sau đăng nhập về `?redirect=` nếu role được vào, không thì ADMIN → `/admin`, EMPLOYEE → `/admin/orders`, CUSTOMER → `/`; popup OTP giả đã bỏ). Có liên kết "Tạo tài khoản" (`/register`) và "Quên mật khẩu?" (`/forgot-password`); `EMAIL_NOT_VERIFIED` → tự gọi `resend-code` rồi chuyển `/verify-email`; `?reset=1` hiện thông báo "Đã đặt lại mật khẩu" |
| `/register` | Đăng ký (họ tên, email, mật khẩu; có nút Hiện/Ẩn mật khẩu). Giữ `?redirect=` sang `/verify-email` | `POST /auth/register` | ✅ |
| `/verify-email?email=` | Nhập OTP xác thực email, gửi lại mã (đếm ngược 60s, bắt đầu khi vào trang). Đúng mã → đăng nhập luôn, về `?redirect=` hoặc trang mặc định của role | `/auth/verify-email`, `/auth/resend-code` | ✅ |
| `/forgot-password` | Nhập email nhận mã. Luôn sang bước sau khi server trả 200 (không báo email có tồn tại hay không) | `POST /auth/forgot-password` | ✅ |
| `/reset-password?email=` | Nhập OTP + mật khẩu mới (nút Hiện/Ẩn, gửi lại mã đếm ngược 60s). Thành công không đăng nhập luôn: về `/login?reset=1` kèm thông báo; mọi thiết bị đang đăng nhập bị đăng xuất | `POST /auth/reset-password`, `/auth/resend-code` | ✅ |

## Customer (role CUSTOMER) — `src/app/(store)/(shop)/cart`, `src/app/(store)/account/`
| Route | Trang | API | Trạng thái |
|---|---|---|---|
| `/cart` | Giỏ hàng + thanh toán trên **một trang** (quyết định có chủ đích): danh sách dòng (giá hiện hành, cảnh báo hết hàng/ngừng bán), form người nhận (Tỉnh/Quận/Phường GHN, tick "lưu vào hồ sơ"), voucher (popup: nhập mã hoặc chọn từ danh sách mã công khai, mã chưa dùng được hiện mờ kèm lý do — D-29), phương thức VNPay/COD, tóm tắt tiền do server tính (phí ship GHN) | `/cart`, `/orders/preview`, `/vouchers/available`, `/shipping/*`, `POST /orders` | ✅ (API thật; chưa đăng nhập → mời đăng nhập; voucher thật — nhập mã hoặc chọn từ danh sách) |
| `/checkout` | Chuyển hướng về `/cart` | — | ✅ |
| `/checkout/success?orderId=` | Kết quả đặt hàng theo trạng thái đơn thật: COD chờ xác nhận / VNPay thành công / thất bại / đang chờ (hỏi lại 5 lần × 2s); mã vận đơn GHN nếu có | `GET /orders/{id}` | ✅ |
| `/payment/vnpay-return` | Return URL của VNPay (`VNP_RETURN_URL`, D-28): gửi query `vnp_*` cho backend ghi nhận rồi chuyển `/checkout/success?orderId=` | `GET /vnpay/return` | ✅ |
| `/account` | Hồ sơ: họ tên, SĐT, địa chỉ mặc định; đổi mật khẩu | `/users/me`, `/users/me/password` | ✅ (hiện là trang tab — tách thành route con). Tab "Hồ sơ" (email chỉ đọc; SĐT/địa chỉ để trống = xoá) và tab "Đổi mật khẩu" dùng API thật; đổi mật khẩu xong đăng xuất cục bộ và về `/login?changed=1` kèm thông báo. Nhân viên (EMPLOYEE/ADMIN) chưa có giao diện này (`/account` chỉ dành cho khách) |
| `/account/orders` | Lịch sử đơn, lọc theo trạng thái | `GET /orders` | ✅ (tab "Đơn hàng của tôi" trong `/account`, API thật, "Xem thêm") |
| `/account/orders/[id]` | Chi tiết đơn: dòng hàng, tiền, người nhận, mã vận đơn GHN, lịch sử trạng thái; nút Huỷ (PENDING), "Trả hàng/Hoàn tiền" (COMPLETED, trong hạn) và khối trạng thái yêu cầu đã gửi; đơn COMPLETED: mỗi dòng hàng có "Viết đánh giá" (chưa đánh giá) hoặc "Xem đánh giá" (sửa/xoá) mở hộp thoại | `/orders/{id}`, `/orders/{id}/cancel`, `/orders/{id}/returns`, `/reviews`, `/reviews/mine` | ✅ |
| `/account/orders/[id]/return` | (D-41) Yêu cầu trả hàng/hoàn tiền: hàng trả, chọn lý do (bảng chọn), phương án, tổng tiền hoàn, chụp / tải 1–2 ảnh, mô tả, email | `/orders/{id}`, `POST /orders/{id}/returns` | ✅ |
| `/account/favorites` | Yêu thích: tab Sản phẩm / Combo / Bài viết, mới thích trước, "Xem thêm", "Bỏ yêu thích" từng mục | `/users/me/favorites`, `DELETE /favorites/{id}` | ✅ (tab "Danh sách yêu thích" của `/account`, API thật, đủ 3 tab; nút "Thêm vào Danh sách yêu thích" ở trang chi tiết bài viết) |
| `/account/notifications` | Thông báo: tab Tất cả / Chưa đọc / Đã đọc, phân trang, "Đánh dấu tất cả đã đọc"; bấm một mục → đánh dấu đã đọc rồi đi tới `link`; mục gộp hiện số sự kiện | `/notifications`, WS `/user/queue/notifications` | 🟡 (tab "Thông báo" của `/account`, mở thẳng bằng `/account/notifications`; API + WS thật, đi cùng chuông — đọc ở chuông thì trang đổi theo, có thông báo mới khi đang ở trang 1 thì tự tải lại; chưa thử tay nhiều cửa sổ — NT-34) |
| `/account/support` | Chat hỗ trợ với nhân viên (realtime). ✅ Là tab "Hỗ trợ" của `/account` (mở thẳng bằng `/account/support`): một hội thoại, cuộn lên xem tin cũ, Enter gửi / Shift+Enter xuống dòng, báo trạng thái kết nối; mất kết nối vẫn gửi được, nối lại thì tự đồng bộ | `/support/messages`, WS `/user/queue/support` | ✅ |

**Widget chatbot (FR-28):** nút nổi góc phải trên mọi trang storefront (gắn ở `(store)/layout.tsx`). CUSTOMER: mở
khung chat (danh sách hội thoại, tin nhắn hiện dần, thẻ sản phẩm/combo, nguồn tài liệu). Chưa đăng nhập: khung chat
hiện "Đăng nhập để chat với trợ lý" + nút tới `/login?redirect=...`. EMPLOYEE/ADMIN: không hiện nút. API: `/chatbot/*`
(chatbot-service).

`/account/*` dùng chung layout có menu bên trái. Tab "địa chỉ" và "điểm" trong UI mock hiện tại bị
bỏ (không có sổ địa chỉ — D-02; không có tích điểm trong báo cáo). Chuông thông báo trên header hiển
thị số chưa đọc cho khách đã đăng nhập (dropdown 10 mục mới nhất, "Đánh dấu tất cả đã đọc", "Xem tất cả" → `/account/notifications`;
toast khi có thông báo mới). Mở `/account/support` tự đánh dấu đã đọc thông báo `SUPPORT_MESSAGE` (cả tin tới trong lúc đang mở chat — không toast). Toast hiện khi có dòng mới hoặc dòng gộp nhận thêm sự kiện; dòng gộp chỉ sửa số (vd. hàng chờ kiểm duyệt giảm) không toast. Nhân viên xem cửa hàng không có chuông ở header (thông báo của họ ở admin shell). Mất kết nối WS / quay lại tab sau 30s → tải lại. 🟡 (đã làm, chưa thử tay — NT-34)

## Admin (role EMPLOYEE/ADMIN) — `src/app/(admin)/admin/` (Ant Design, root layout riêng — D-18)
| Route | Trang | Quyền | API |
|---|---|---|---|
| `/admin` | Dashboard: doanh thu, số đơn theo trạng thái, biểu đồ theo ngày/tháng/năm, top mặt hàng. Employee vào `/admin` được chuyển tới `/admin/orders` | Admin | `/admin/analytics/*` |
| `/admin/orders` | Danh sách đơn, lọc trạng thái/phương thức/ngày, tìm mã đơn/email/họ tên/SĐT ✅ | Staff | `GET /admin/orders` |
| `/admin/orders/[id]` | Chi tiết đơn + lịch sử; chỉ hiện nút chuyển trạng thái server cho phép (kèm ghi chú, huỷ bắt buộc lý do); vận đơn GHN: tạo lại khi lỗi, xem hành trình ✅ | Staff | `/admin/orders/{id}`, `PATCH .../status`, `.../shipment` |
| `/admin/returns` | Yêu cầu trả hàng: lọc trạng thái (mặc định Chờ duyệt) | Staff | `/admin/returns` |
| `/admin/returns/[id]` | (D-41) Lý do, ảnh khách gửi, đơn hàng; Duyệt (cộng kho, đơn → Đã trả hàng) / Từ chối (bắt buộc ghi chú) | Staff | `/admin/returns/{id}` |
| `/admin/reviews` | Đánh giá: bảng (mặt hàng, khách, sao, nội dung, từ bị bắt, trạng thái), lọc khách/mặt hàng, loại, số sao, trạng thái (đang hiện / đã ẩn / bị làm mờ); Ẩn (bắt buộc lý do) / Hiện lại / Đánh dấu an toàn; Xoá chỉ Admin (D-31) ✅ Bộ lọc + trang nằm trên URL; thao tác gom vào menu "⋯" mỗi dòng (mục Xoá chỉ Admin thấy, có hộp xác nhận); rê chuột vào "Đã ẩn" xem lý do, người ẩn, thời điểm | Staff | `/admin/reviews/*` |
| `/admin/inventory` | Tồn kho: tab Sản phẩm (Nhập / Xuất / Kiểm kê), tab Combo (Đóng gói / Tháo / Xuất bộ hỏng), lọc "sắp hết", tab Nhật ký kho (lọc mặt hàng, lý do, ngày) — đã làm (N2-24, N2-25) | Staff | `/admin/inventory*` |
| `/admin/support` | Danh sách hội thoại + khung chat. ✅ Cột trái: mỗi khách một dòng, tin mới nhất đứng đầu, nhãn "Chờ trả lời" khi tin cuối là của khách (chưa có "chưa đọc", KI-02); cột phải: tin của khách đang chọn (`?customer=` trên URL). Tin của khách đến ngay qua WebSocket; trên điện thoại hai cột tách thành hai màn hình | Staff | `/admin/support/*`, WS |
| `/admin/notifications` | (D-42, D-43) Thông báo của nhân viên: tab Tất cả / Chưa đọc / Đã đọc / Chưa xử lý, phân trang, "Đánh dấu tất cả đã đọc"; mục đã xử lý mờ đi kèm "Đã xử lý bởi … lúc …"; chuông trên thanh trên cùng của admin shell (dropdown + toast như phía khách); mục "Thông báo" trong nhóm "Tổng quan" của menu 🟡 (đã làm, chưa thử tay — NT-34) | Staff | `/notifications`, WS `/user/queue/notifications` |
| `/admin/users` | Danh sách, tìm, chi tiết, sửa role/khoá. ✅ Bảng có ô tìm (email / họ tên), lọc vai trò và trạng thái, phân trang; bộ lọc và người đang mở (`?user=`) nằm trên URL. Bấm một dòng mở ngăn kéo: địa chỉ, số đơn, tổng chi tiêu (đơn hoàn tất) và form sửa họ tên / SĐT / vai trò / khoá; đổi vai trò hoặc khoá có hộp xác nhận ("người này bị đăng xuất"); dòng của chính mình không đổi được vai trò / khoá | Admin | `/admin/users`, `/admin/users/{id}` |
| `/admin/categories` | Cây danh mục 2 cấp (D-38): thêm, sửa (đổi danh mục cha ngay trong form, chỉ chọn cấp 1), xoá | Admin | `/admin/categories` |
| `/admin/products`, `/admin/products/new`, `/admin/products/[id]` | Sản phẩm: danh sách, tạo, sửa (upload ảnh) | Admin | `/admin/products`, `/admin/uploads/images` |
| `/admin/combos`, `/admin/combos/new`, `/admin/combos/[id]` | Combo | Admin | `/admin/combos` |
| `/admin/vouchers` | Voucher: danh sách (lọc trạng thái, tìm mã), thêm/sửa (modal, có "Hiển thị công khai"), xoá/tắt (đã có đơn dùng → chỉ tắt) | Admin | `/admin/vouchers` |
| `/admin/campaigns`, `/admin/campaigns/new`, `/admin/campaigns/[id]` | Chiến dịch giảm giá + chọn sản phẩm (cảnh báo sản phẩm đã thuộc chiến dịch khác trùng thời gian) | Admin | `/admin/campaigns`, `/admin/campaigns/overlaps`, `/admin/uploads/images` |
| `/admin/articles`, `/admin/articles/new`, `/admin/articles/[id]` | Bài viết: danh sách, soạn (rich text), xuất bản | Admin | `/admin/articles` |
| `/admin/chatbot/documents` | Tài liệu cho chatbot (FR-28): danh sách, tải lên (.pdf/.docx/.txt/.md), sửa tiêu đề/mô tả, bật/tắt, thay file, nạp lại, xoá; trạng thái xử lý tự cập nhật | Admin | `/admin/chatbot/documents` (chatbot-service) |
| `/admin/chatbot/documents/[id]` | Chi tiết tài liệu: thông tin, các đoạn bot đọc được, tải file gốc, ô "hỏi thử" xem bot tìm được đoạn nào | Admin | `/admin/chatbot/documents/{id}`, `.../search-test` |

Khung admin đã có (`AdminShell`): sidebar theo quyền khai báo ở `src/lib/admin/nav.ts`; trang có trong
menu nhưng chưa làm hiển thị "đang xây dựng"; khách hàng vào `/admin` thấy trang 403. Phiên đăng nhập là
**thật**: `AuthProvider` (`components/features/auth/`) khôi phục phiên bằng `GET /users/me`; chưa đăng nhập →
`/login?redirect=...`; lỗi mạng khi khôi phục phiên hiện nút "Thử lại" (không chuyển hướng, giữ token). Khi thử
cần đăng nhập bằng 3 tài khoản mẫu (`local-development.md`); không còn ô chọn role "Dev".

Layout admin: sidebar theo quyền (Employee chỉ thấy Đơn hàng, Trả hàng, Tồn kho, Đánh giá, Hỗ trợ). Truy cập
trang không đủ quyền → trang 403; chưa đăng nhập → `/login?redirect=...`. Backend luôn kiểm tra lại.

## Đã bỏ
- `/account/addresses` (D-02), `/admin/promotions` (tách thành `/admin/vouchers` + `/admin/campaigns`),
  `/rentals`, `/account/rentals` (D-01), `/account/reviews` (D-34 — sửa/xoá đánh giá ở trang mặt hàng và chi tiết đơn).
