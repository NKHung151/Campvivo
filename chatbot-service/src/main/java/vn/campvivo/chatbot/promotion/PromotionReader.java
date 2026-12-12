package vn.campvivo.chatbot.promotion;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import vn.campvivo.chatbot.common.util.Times;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * Đọc khuyến mãi đang dùng được (chỉ đọc bảng `discount_campaigns`, `discount_campaign_products`, `vouchers` của
 * backend — D-29, D-30). "Hiệu lực" theo `now()` của DB, giống backend.
 */
@Repository
public class PromotionReader {

    private final JdbcClient jdbc;

    public PromotionReader(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** `discountType`: PERCENTAGE | FIXED_AMOUNT. `productCount` = số sản phẩm đang bán được áp dụng. */
    public record ActiveCampaign(String name, String slug, String discountType, long discountValue,
                                 OffsetDateTime endDate, int productCount) {}

    /** Voucher công khai còn dùng được. `maxDiscount` null = không giới hạn (PERCENTAGE). */
    public record PublicVoucher(String code, String discountType, long discountValue, Long maxDiscount,
                                long minOrderValue, OffsetDateTime expiryDate, int remaining) {}

    public List<ActiveCampaign> activeCampaigns() {
        return jdbc.sql("""
                        SELECT c.name, c.slug, c.discount_type, c.discount_value, c.end_date,
                               (SELECT count(*) FROM discount_campaign_products cp JOIN products p ON p.id = cp.product_id
                                WHERE cp.campaign_id = c.id AND p.is_active) AS product_count
                        FROM discount_campaigns c
                        WHERE c.is_active AND c.start_date <= now() AND c.end_date > now()
                        ORDER BY c.end_date, c.id
                        """)
                .query((rs, i) -> new ActiveCampaign(rs.getString("name"), rs.getString("slug"),
                        rs.getString("discount_type"), rs.getBigDecimal("discount_value").longValue(),
                        Times.vn(rs, "end_date"), rs.getInt("product_count")))
                .list();
    }

    public List<PublicVoucher> publicVouchers() {
        return jdbc.sql("""
                        SELECT code, discount_type, discount_value, max_discount, min_order_value, expiry_date,
                               quantity - used_count AS remaining
                        FROM vouchers
                        WHERE is_active AND is_public AND start_date <= now() AND expiry_date > now()
                          AND used_count < quantity
                        ORDER BY expiry_date, id
                        """)
                .query((rs, i) -> new PublicVoucher(rs.getString("code"), rs.getString("discount_type"),
                        rs.getBigDecimal("discount_value").longValue(), longOrNull(rs, "max_discount"),
                        rs.getBigDecimal("min_order_value").longValue(),
                        Times.vn(rs, "expiry_date"), rs.getInt("remaining")))
                .list();
    }

    private static Long longOrNull(ResultSet rs, String column) throws SQLException {
        BigDecimal v = rs.getBigDecimal(column);
        return v == null ? null : v.longValue();
    }
}
