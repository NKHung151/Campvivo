import type { PdpStatic } from "@/types/product";
import { INFO_SLUG } from "@/lib/infoPages";
import { infoPageHref } from "@/lib/format";

/**
 * Khối cố định ở trang sản phẩm: 3 cam kết (bấm → trang chính sách tương ứng) + popup "Chính sách mua hàng" tóm tắt kèm link.
 * Nội dung đầy đủ nằm ở các trang thông tin trong DB (bài viết loại PAGE — D-50), admin sửa được; ở đây chỉ tóm tắt và dẫn link.
 * Số liệu khớp cấu hình backend: app.shipping.free-threshold = 1.000.000đ, app.return.window-days = 7, app.order.payment-timeout = 15 phút.
 */

const ICON_TRUCK =
  '<svg class="pdp-benefit-ic" width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M14 18V6a2 2 0 0 0-2-2H4a2 2 0 0 0-2 2v11a1 1 0 0 0 1 1h2"></path><path d="M15 18H9"></path><path d="M19 18h2a1 1 0 0 0 1-1v-3.65a1 1 0 0 0-.22-.624l-3.48-4.35A1 1 0 0 0 17.52 8H14"></path><circle cx="17" cy="18" r="2"></circle><circle cx="7" cy="18" r="2"></circle></svg>';
const ICON_RETURN =
  '<svg class="pdp-benefit-ic" width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M3 12a9 9 0 1 0 9-9 9.75 9.75 0 0 0-6.74 2.74L3 8"></path><path d="M3 3v5h5"></path></svg>';
const ICON_CARD =
  '<svg class="pdp-benefit-ic" width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><rect x="2" y="5" width="20" height="14" rx="2"></rect><path d="M2 10h20"></path></svg>';

const benefit = (slug: string, icon: string, text: string) =>
  `<a class="pdp-benefit-item" href="${infoPageHref(slug)}" title="Xem chính sách">${icon}${text}</a>`;

const BENEFITS_HTML = [
  benefit(INFO_SLUG.shipping, ICON_TRUCK, "Miễn phí ship đơn từ 1.000.000đ"),
  benefit(INFO_SLUG.returns, ICON_RETURN, "Đổi trả trong 7 ngày"),
  benefit(INFO_SLUG.payment, ICON_CARD, "Thanh toán VNPay / COD"),
].join("");

// Cấu trúc giữ như cũ để ProductInfo mở / đóng popup: a.iconpp2 mở, a.btClosePopup đóng, .lightPopupProperty là popup
const POLICY_HTML = `<div class="cb khungThuocTinhLoai2">
<a class="iconpp2 cv-policy-open" href="#">Chính sách mua hàng tại Campvivo »</a>
<div class="lightPopupProperty"><a class="btClosePopup">&nbsp;</a><div class="lightPopupPropertyContentBorder"><div class="lightPopupPropertyContent">
<p style="text-align:center"><strong>CHÍNH SÁCH MUA HÀNG</strong></p>
<p><strong>Giao hàng:</strong> toàn quốc qua Giao Hàng Nhanh; phí tính theo địa chỉ ở bước đặt hàng, <strong>miễn phí cho đơn từ 1.000.000đ</strong>. <a href="${infoPageHref(INFO_SLUG.shipping)}">[Xem thêm]</a></p>
<p><strong>Thanh toán:</strong> VNPay (hoàn tất trong 15 phút) hoặc COD trả tiền khi nhận hàng. <a href="${infoPageHref(INFO_SLUG.payment)}">[Xem thêm]</a></p>
<p><strong>Đổi trả:</strong> gửi yêu cầu trong <strong>7 ngày</strong> kể từ khi đơn hoàn tất, trả nguyên đơn, nhân viên duyệt rồi hoàn tiền (không hoàn phí giao hàng). <a href="${infoPageHref(INFO_SLUG.returns)}">[Xem thêm]</a></p>
<p><a href="/pages">Xem tất cả chính sách »</a></p>
</div></div></div>
<div class="cb"></div>
</div>`;

export const PDP_STATIC: PdpStatic = { benefitsHtml: BENEFITS_HTML, policyHtml: POLICY_HTML };

const CLOSE = '<a href="#" class="closePopup">Đóng X</a>';
const more = (slug: string) => `<p><a href="${infoPageHref(slug)}" target="_blank">Xem đầy đủ chính sách »</a></p>`;

/**
 * Hai popup ở giỏ hàng ("Chính sách vận chuyển", "Phí vận chuyển") — tóm tắt, link sang trang chính sách trong DB.
 * Giữ đúng dạng cũ (chuỗi HTML, nút a.closePopup) để không phải sửa component giỏ hàng.
 */
export const CART_POPUPS = {
  csvcHtml: `${CLOSE}<p><strong>CHÍNH SÁCH GIAO HÀNG</strong></p>
<p>Campvivo giao hàng toàn quốc qua Giao Hàng Nhanh. Mã vận đơn được tạo khi đơn được xác nhận; bạn theo dõi hành trình trong Tài khoản › Đơn hàng.</p>
<p>Đơn từ <strong>1.000.000đ</strong> được <strong>miễn phí giao hàng</strong>. Khi nhận hàng được xem hàng, không thử trước khi thanh toán (đơn COD).</p>
${more(INFO_SLUG.shipping)}`,
  pvcHtml: `${CLOSE}<p>Phí giao hàng do Giao Hàng Nhanh tính theo địa chỉ nhận và khối lượng kiện, hiện ngay ở bước đặt hàng. Đơn từ <strong>1.000.000đ</strong> được miễn phí giao hàng.</p>
${more(INFO_SLUG.shipping)}`,
};
