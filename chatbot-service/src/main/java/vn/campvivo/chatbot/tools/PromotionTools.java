package vn.campvivo.chatbot.tools;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;
import vn.campvivo.chatbot.common.util.TextUtil;
import vn.campvivo.chatbot.promotion.PromotionReader;
import vn.campvivo.chatbot.promotion.PromotionReader.ActiveCampaign;
import vn.campvivo.chatbot.promotion.PromotionReader.PublicVoucher;

import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Tool khuyến mãi đang chạy (chiến dịch giảm giá + voucher công khai, D-29/D-30). Chỉ giới thiệu — bot KHÔNG áp mã
 * hay đặt hàng thay khách. Muốn biết sản phẩm nào đang giảm → searchProducts(onSaleOnly = true).
 */
@Component
public class PromotionTools {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final PromotionReader promotions;

    public PromotionTools(PromotionReader promotions) {
        this.promotions = promotions;
    }

    /** `discountText` vd. "Giảm 20%" / "Giảm 100.000đ"; `endsAt` giờ Việt Nam. */
    public record CampaignView(String name, String discountText, String endsAt, int productCount) {}

    /** `conditionText` vd. "Đơn từ 1.500.000đ, giảm tối đa 200.000đ"; `remaining` = số lượt còn. */
    public record VoucherView(String code, String discountText, String conditionText, String expiresAt,
                              int remaining) {}

    public record PromotionsResult(List<CampaignView> campaigns, List<VoucherView> vouchers, String notice) {}

    @Tool(name = "activePromotions", description = """
            Khuyến mãi đang chạy: chiến dịch giảm giá sản phẩm (tên, mức giảm, ngày kết thúc, số sản phẩm áp dụng) và \
            mã giảm giá (voucher) công khai còn dùng được (mã, mức giảm, điều kiện, hạn, số lượt còn). Dùng khi khách hỏi \
            "đang có khuyến mãi gì", "có mã giảm giá không". Chỉ giới thiệu, khách tự nhập mã khi thanh toán. Muốn liệt kê \
            sản phẩm đang giảm thì dùng searchProducts với onSaleOnly = true.""")
    public Object activePromotions(ToolContext toolContext) {
        ToolSession session = ToolSession.from(toolContext);
        if (!session.tryCall()) {
            return ToolViews.tooManyCalls();
        }
        List<CampaignView> campaigns = promotions.activeCampaigns().stream().map(PromotionTools::view).toList();
        List<VoucherView> vouchers = promotions.publicVouchers().stream().map(PromotionTools::view).toList();
        return new PromotionsResult(campaigns, vouchers, campaigns.isEmpty() && vouchers.isEmpty()
                ? "Hiện không có chương trình khuyến mãi hay mã giảm giá công khai nào." : null);
    }

    private static CampaignView view(ActiveCampaign c) {
        return new CampaignView(c.name(), discountText(c.discountType(), c.discountValue()), date(c.endDate()),
                c.productCount());
    }

    private static VoucherView view(PublicVoucher v) {
        StringBuilder cond = new StringBuilder(v.minOrderValue() > 0
                ? "Đơn từ " + TextUtil.formatVnd(v.minOrderValue()) : "Không yêu cầu giá trị đơn tối thiểu");
        if (v.maxDiscount() != null) {
            cond.append(", giảm tối đa ").append(TextUtil.formatVnd(v.maxDiscount()));
        }
        return new VoucherView(v.code(), discountText(v.discountType(), v.discountValue()), cond.toString(),
                date(v.expiryDate()), v.remaining());
    }

    private static String discountText(String type, long value) {
        return "PERCENTAGE".equals(type) ? "Giảm " + value + "%" : "Giảm " + TextUtil.formatVnd(value);
    }

    private static String date(OffsetDateTime t) {
        return t == null ? null : t.format(DATE);
    }
}
