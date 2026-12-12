-- V20 (seed, chỉ profile dev — D-50): 11 trang thông tin / chính sách của Campvivo, lưu thành bài viết loại PAGE.
-- Admin sửa ở trang Bài viết (loại "Trang thông tin"); cửa hàng hiện ở /pages/<slug> (giữ slug cũ để link footer không đổi).
-- Nội dung viết cho Campvivo, khớp cấu hình hiện tại: đổi trả 7 ngày (app.return.window-days), miễn phí giao hàng đơn từ
-- 1.000.000đ (app.shipping.free-threshold), thanh toán VNPay trong 15 phút (app.order.payment-timeout), giao hàng qua GHN.
-- Tác giả = tài khoản ADMIN đầu tiên; DB chưa có admin thì không chèn gì. Slug đã có thì bỏ qua (không ghi đè bài admin đã sửa).

INSERT INTO articles (user_id, title, slug, summary, content, thumbnail_url, category, is_published, published_at,
                      created_at, updated_at)
SELECT a.id, p.title, p.slug, p.summary, p.content, NULL, 'PAGE', TRUE, now(), now(), now()
FROM (SELECT id FROM users WHERE role = 'ADMIN' ORDER BY id LIMIT 1) a
CROSS JOIN (VALUES
    ('Giới thiệu về Campvivo', 'gioi-thieu-ve-campvivo-vn',
     'Campvivo là cửa hàng trực tuyến chuyên trang thiết bị dã ngoại: lều, túi ngủ, balo, bếp, đèn và combo đóng gói sẵn.',
     $$<h2>Campvivo là ai?</h2>
<p>Campvivo là cửa hàng trực tuyến chuyên trang thiết bị dã ngoại và du lịch trải nghiệm: lều, túi ngủ, balo, đồ nấu ăn, đèn, trang phục và các <strong>combo đóng gói sẵn</strong> cho từng kiểu chuyến đi.</p>
<h2>Chúng tôi làm gì cho bạn</h2>
<ul>
<li>Sản phẩm chọn lọc theo nhu cầu thực tế: cắm trại gia đình, leo núi, trekking nhiều ngày, chèo thuyền.</li>
<li>Combo trọn bộ giúp bạn chuẩn bị nhanh mà không thiếu món quan trọng.</li>
<li>Góc <a href="/guides">Kiến thức</a> hướng dẫn chọn và dùng đồ đúng cách.</li>
<li>Hỗ trợ trực tuyến qua chat với nhân viên ngay trên website.</li>
</ul>
<p><em>Campvivo là dự án đồ án tốt nghiệp; thông tin liên hệ trên website là thông tin minh hoạ.</em></p>$$),

    ('Hướng dẫn đặt hàng', 'dat-hang-tai-campvivo-vn',
     'Các bước mua hàng tại Campvivo: chọn sản phẩm, vào giỏ hàng, điền địa chỉ, chọn VNPay hoặc COD và theo dõi đơn.',
     $$<h2>Các bước đặt hàng</h2>
<ol>
<li><strong>Đăng nhập</strong> (hoặc đăng ký và xác thực email bằng mã OTP).</li>
<li>Chọn sản phẩm, chọn <strong>màu / size</strong> nếu có, bấm <strong>Thêm vào giỏ</strong>. Có thể mua cả combo.</li>
<li>Vào <a href="/cart">Giỏ hàng</a>, kiểm tra số lượng, nhập mã giảm giá nếu có.</li>
<li>Điền người nhận, số điện thoại và địa chỉ (chọn tỉnh / quận / phường). Phí giao hàng được tính tự động theo địa chỉ.</li>
<li>Chọn <strong>VNPay</strong> (thanh toán ngay) hoặc <strong>COD</strong> (trả tiền khi nhận hàng), rồi bấm <strong>Đặt hàng</strong>.</li>
</ol>
<h2>Sau khi đặt</h2>
<ul>
<li>Theo dõi trạng thái đơn trong <a href="/account">Tài khoản › Đơn hàng</a> và trong mục thông báo.</li>
<li>Đơn đang <strong>chờ xác nhận</strong> có thể tự huỷ ngay trong trang đơn hàng.</li>
<li>Giá được kiểm tra lại lúc đặt; nếu giá vừa thay đổi, hệ thống hỏi bạn xác nhận giá mới trước khi tạo đơn.</li>
</ul>$$),

    ('Chính sách đổi trả hàng', 'chinh-sach-doi-tra-hang-tai-campvivo-vn',
     'Gửi yêu cầu trả hàng trong 7 ngày kể từ khi đơn hoàn tất, trả nguyên đơn, nhân viên duyệt rồi hoàn tiền.',
     $$<h2>Điều kiện trả hàng</h2>
<ul>
<li>Áp dụng cho đơn đã <strong>hoàn tất</strong> (đã giao thành công), trong vòng <strong>7 ngày</strong> kể từ khi hoàn tất.</li>
<li>Trả <strong>nguyên đơn hàng</strong>; mỗi đơn gửi yêu cầu một lần.</li>
<li>Sản phẩm còn đủ phụ kiện, tem nhãn, chưa qua sử dụng (trừ trường hợp lỗi do nhà sản xuất hoặc giao sai).</li>
</ul>
<h2>Cách gửi yêu cầu</h2>
<ol>
<li>Vào <a href="/account">Tài khoản › Đơn hàng</a>, mở đơn cần trả, bấm <strong>Yêu cầu trả hàng</strong>.</li>
<li>Chọn lý do, mô tả thêm (nếu cần) và đính kèm 1–2 ảnh sản phẩm.</li>
<li>Nhân viên Campvivo xem xét và <strong>duyệt hoặc từ chối</strong> (có ghi rõ lý do). Bạn nhận thông báo ngay khi có kết quả.</li>
</ol>
<h2>Hoàn tiền</h2>
<ul>
<li>Số tiền hoàn = tiền hàng sau giảm giá của đơn; <strong>phí giao hàng không được hoàn</strong>.</li>
<li>Sau khi yêu cầu được duyệt, Campvivo liên hệ để hoàn tiền qua chuyển khoản.</li>
</ul>$$),

    ('Điều khoản và điều kiện', 'dieu-khoan-va-quy-dinh-chung',
     'Quy định chung khi sử dụng website Campvivo: tài khoản, giá và tồn kho, đơn hàng, đánh giá và quyền của khách hàng.',
     $$<h2>Tài khoản</h2>
<ul>
<li>Mỗi tài khoản đăng ký bằng một email và phải xác thực bằng mã OTP gửi về email.</li>
<li>Bạn chịu trách nhiệm giữ bí mật mật khẩu; Campvivo có thể khoá tài khoản vi phạm.</li>
</ul>
<h2>Giá, khuyến mãi và tồn kho</h2>
<ul>
<li>Giá hiển thị đã gồm VAT. Giá khuyến mãi áp dụng trong thời gian chiến dịch; giá cuối cùng được kiểm tra lại lúc đặt hàng.</li>
<li>Hàng được giữ cho bạn khi đặt đơn; đơn VNPay không thanh toán trong 15 phút sẽ tự huỷ và trả lại hàng.</li>
</ul>
<h2>Đánh giá sản phẩm</h2>
<ul>
<li>Chỉ khách đã mua (đơn hoàn tất) mới được đánh giá. Nội dung thô tục, xúc phạm có thể bị làm mờ hoặc ẩn.</li>
</ul>
<p>Xem thêm: <a href="/pages/chinh-sach-doi-tra-hang-tai-campvivo-vn">Đổi trả</a> · <a href="/pages/giao-va-nhan-hang-campvivo-vn">Giao hàng</a> · <a href="/pages/chinh-sach-thanh-toan">Thanh toán</a> · <a href="/pages/bao-mat-thong-tin">Bảo mật</a>.</p>$$),

    ('Giao và nhận hàng', 'giao-va-nhan-hang-campvivo-vn',
     'Giao hàng toàn quốc qua Giao Hàng Nhanh, phí tính theo địa chỉ; miễn phí giao hàng cho đơn từ 1.000.000đ.',
     $$<h2>Phạm vi và đơn vị giao hàng</h2>
<p>Campvivo giao hàng toàn quốc qua <strong>Giao Hàng Nhanh (GHN)</strong>. Mã vận đơn được tạo khi đơn được xác nhận.</p>
<h2>Phí giao hàng</h2>
<ul>
<li>Phí tính tự động theo địa chỉ nhận và khối lượng kiện hàng, hiện ngay ở bước đặt hàng.</li>
<li><strong>Miễn phí giao hàng cho đơn từ 1.000.000đ</strong> (tính theo tiền hàng sau giảm giá).</li>
</ul>
<h2>Theo dõi đơn</h2>
<ul>
<li>Xem hành trình đơn trong <a href="/account">Tài khoản › Đơn hàng</a>; mỗi lần đổi trạng thái bạn đều nhận thông báo.</li>
<li>Khi nhận hàng, vui lòng kiểm tra tình trạng kiện; được xem hàng nhưng không thử trước khi thanh toán (đơn COD).</li>
</ul>$$),

    ('Bảo mật thông tin', 'bao-mat-thong-tin',
     'Campvivo chỉ dùng thông tin của bạn để xử lý đơn hàng và hỗ trợ; mật khẩu được mã hoá, không chia sẻ cho bên thứ ba.',
     $$<h2>Thông tin chúng tôi thu thập</h2>
<p>Họ tên, email, số điện thoại, địa chỉ giao hàng và lịch sử mua hàng — chỉ phục vụ việc xử lý đơn, giao hàng và chăm sóc khách hàng.</p>
<h2>Cách chúng tôi bảo vệ</h2>
<ul>
<li>Mật khẩu được lưu dưới dạng mã hoá một chiều; nhân viên không xem được.</li>
<li>Thông tin thẻ / tài khoản ngân hàng được nhập trực tiếp tại cổng VNPay, Campvivo không lưu.</li>
<li>Thông tin chỉ chia sẻ với đơn vị giao hàng ở mức cần thiết (tên, số điện thoại, địa chỉ nhận).</li>
</ul>
<h2>Quyền của bạn</h2>
<p>Bạn có thể xem và sửa thông tin cá nhân, đổi mật khẩu trong <a href="/account">Tài khoản</a>.</p>$$),

    ('Chính sách thanh toán', 'chinh-sach-thanh-toan',
     'Thanh toán qua VNPay (hoàn tất trong 15 phút) hoặc COD trả tiền khi nhận hàng, đơn COD được nhân viên xác nhận.',
     $$<h2>VNPay</h2>
<ul>
<li>Thanh toán bằng thẻ ATM nội địa, thẻ quốc tế hoặc QR qua cổng VNPay.</li>
<li>Vui lòng hoàn tất thanh toán trong <strong>15 phút</strong>; quá hạn đơn tự huỷ và hàng được trả lại kho.</li>
<li>Thanh toán thành công thì đơn được xác nhận ngay và chuyển sang giao hàng.</li>
</ul>
<h2>COD — trả tiền khi nhận hàng</h2>
<ul>
<li>Nhân viên Campvivo xác nhận đơn trước khi giao; bạn thanh toán tiền mặt cho nhân viên giao hàng.</li>
</ul>
<h2>Mã giảm giá</h2>
<p>Nhập mã ở giỏ hàng; mỗi mã có điều kiện đơn tối thiểu và hạn dùng riêng. Đơn bị huỷ thì lượt dùng mã được trả lại.</p>$$),

    ('Bán hàng doanh nghiệp', 'ban-hang-doanh-nghiep-tai-campvivo-vn',
     'Campvivo nhận cung cấp trang thiết bị dã ngoại số lượng lớn cho doanh nghiệp, trường học, câu lạc bộ, sự kiện.',
     $$<h2>Dành cho ai</h2>
<p>Doanh nghiệp tổ chức team building, trường học, câu lạc bộ leo núi / cắm trại và đơn vị tổ chức sự kiện ngoài trời.</p>
<h2>Campvivo hỗ trợ</h2>
<ul>
<li>Tư vấn danh sách trang bị theo số người và loại hoạt động; có thể ghép thành combo riêng.</li>
<li>Báo giá theo số lượng, giao hàng một lần đến địa điểm tổ chức.</li>
</ul>
<p>Liên hệ qua <strong>chat hỗ trợ</strong> trên website (cần đăng nhập) để được tư vấn.</p>$$),

    ('Hệ thống cửa hàng', 'he-thong-cua-hang',
     'Campvivo hiện bán hàng trực tuyến trên website, giao hàng toàn quốc; chưa có cửa hàng trưng bày.',
     $$<h2>Mua hàng trực tuyến</h2>
<p>Campvivo hiện bán hàng <strong>trực tuyến</strong> trên website và giao hàng toàn quốc qua Giao Hàng Nhanh. Chúng tôi chưa có cửa hàng trưng bày.</p>
<p>Cần tư vấn chọn đồ? Dùng <strong>chat hỗ trợ</strong> trên website hoặc xem góc <a href="/guides">Hướng dẫn chọn đồ</a>.</p>$$),

    ('Câu hỏi thường gặp', 'cac-cau-hoi-thuong-gap-tai-campvivo-vn',
     'Giải đáp nhanh về đặt hàng, phí giao hàng, thanh toán, huỷ đơn và đổi trả tại Campvivo.',
     $$<h3>Phí giao hàng bao nhiêu?</h3>
<p>Tính tự động theo địa chỉ ở bước đặt hàng; <strong>miễn phí cho đơn từ 1.000.000đ</strong>. Xem <a href="/pages/giao-va-nhan-hang-campvivo-vn">Giao và nhận hàng</a>.</p>
<h3>Tôi có thể huỷ đơn không?</h3>
<p>Được, khi đơn còn ở trạng thái <strong>chờ xác nhận</strong>: mở đơn trong Tài khoản › Đơn hàng và bấm Huỷ.</p>
<h3>Thanh toán VNPay bị lỗi thì sao?</h3>
<p>Đơn chuyển sang "thanh toán thất bại", hàng được trả lại kho và lượt mã giảm giá được hoàn. Bạn có thể đặt lại. Xem <a href="/pages/chinh-sach-thanh-toan">Chính sách thanh toán</a>.</p>
<h3>Đổi trả trong bao lâu?</h3>
<p>Trong <strong>7 ngày</strong> kể từ khi đơn hoàn tất, trả nguyên đơn. Xem <a href="/pages/chinh-sach-doi-tra-hang-tai-campvivo-vn">Chính sách đổi trả</a>.</p>
<h3>Sản phẩm có nhiều màu / size thì chọn ở đâu?</h3>
<p>Ngay ở trang sản phẩm; lựa chọn hết hàng được gạch đi và không chọn được.</p>$$),

    ('Thông tin tuyển dụng', 'co-hoi-viec-lam-tai-campvivo-vn',
     'Thông tin tuyển dụng của Campvivo sẽ được cập nhật tại đây khi có vị trí mới.',
     $$<p>Hiện Campvivo chưa có vị trí tuyển dụng mới. Thông tin sẽ được cập nhật tại trang này khi có nhu cầu.</p>$$)
) AS p(title, slug, summary, content)
ON CONFLICT (slug) DO NOTHING;
