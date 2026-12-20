package vn.campvivo.chatbot.tools;

import vn.campvivo.chatbot.catalog.CatalogModels.BrandCount;
import vn.campvivo.chatbot.catalog.CatalogModels.ComboDetail;
import vn.campvivo.chatbot.catalog.CatalogModels.ProductCard;
import vn.campvivo.chatbot.catalog.CatalogModels.ProductDetail;
import vn.campvivo.chatbot.catalog.CatalogModels.ProductVariants;
import vn.campvivo.chatbot.catalog.CatalogModels.Spec;
import vn.campvivo.chatbot.catalog.CatalogModels.VariantOption;
import vn.campvivo.chatbot.catalog.CatalogModels.VariantStock;
import vn.campvivo.chatbot.common.util.TextUtil;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Dạng JSON gọn trả cho model từ tool (không HTML, tiền là số nguyên VND + chuỗi đã định dạng để model đọc đúng).
 * `price` luôn là giá bán hiện tại (sau chiến dịch, D-30); `originalPriceText` chỉ có khi đang giảm giá (null = không
 * giảm) để model nói "đang giảm từ X còn Y".
 */
public final class ToolViews {

    private static final int SHORT_MAX = 220;

    private ToolViews() {
    }

    /** `rating` null = chưa có đánh giá; `sold` = số đã bán (đơn đã xác nhận trở đi). */
    /** `attributes`: thông số đã đọc khi lọc theo thông số (D-54), vd. {"weight": "280 g"}; null khi không lọc. */
    public record ProductView(String slug, String name, String brand, long price, String priceText,
                              String originalPriceText, String category, int availableQuantity, Double rating,
                              int reviewCount, long sold, String summary, Map<String, String> attributes) {

        static ProductView of(ProductDetail p) {
            return of(p, null);
        }

        static ProductView of(ProductDetail p, Map<String, String> attributes) {
            var c = p.card();
            return new ProductView(c.slug(), c.name(), c.brand(), c.price(), TextUtil.formatVnd(c.price()),
                    priceBeforeDiscount(c), c.categoryName(), c.availableQuantity(), c.rating(), c.reviewCount(),
                    c.soldQuantity(),
                    TextUtil.truncate(c.shortDescription() != null ? c.shortDescription() : p.descriptionText(),
                            SHORT_MAX), attributes);
        }
    }

    /** `options`/`variants`: màu, size… và số còn của từng tổ hợp (rỗng = sản phẩm không có tuỳ chọn). */
    public record ProductDetailView(String slug, String name, String brand, long price, String priceText,
                                    String originalPriceText, String category, int availableQuantity,
                                    Double rating, int reviewCount, String description, Map<String, String> specs,
                                    List<VariantOption> options, List<VariantStock> variants) {

        static ProductDetailView of(ProductDetail p) {
            return of(p, new ProductVariants(List.of(), List.of()));
        }

        static ProductDetailView of(ProductDetail p, ProductVariants v) {
            var c = p.card();
            return new ProductDetailView(c.slug(), c.name(), c.brand(), c.price(), TextUtil.formatVnd(c.price()),
                    priceBeforeDiscount(c), c.categoryName(), c.availableQuantity(), c.rating(), c.reviewCount(),
                    p.descriptionText(), specMap(p.specs(), 20), v.options(), v.variants());
        }
    }

    private static String priceBeforeDiscount(ProductCard c) {
        return c.onSale() ? TextUtil.formatVnd(c.originalPrice()) : null;
    }

    public record ComboItemView(String name, int quantity, long unitPrice) {}

    /**
     * `retailTotal` = mua lẻ từng thành phần theo giá bán hiện tại; `savings` = tiết kiệm so với mua lẻ (≥ 0) — đã tính
     * sẵn, model không tự cộng trừ.
     */
    public record ComboView(String slug, String name, long price, String priceText, String category,
                            int availableSets, long retailTotal, String retailTotalText, long savings,
                            String savingsText, String description, List<ComboItemView> items) {

        static ComboView of(ComboDetail c) {
            return new ComboView(c.slug(), c.name(), c.price(), TextUtil.formatVnd(c.price()), c.categoryName(),
                    c.availableQuantity(), c.itemsTotal(), TextUtil.formatVnd(c.itemsTotal()), c.savings(),
                    TextUtil.formatVnd(c.savings()), TextUtil.truncate(c.descriptionText(), 400),
                    c.items().stream().map(i -> new ComboItemView(i.productName(), i.quantity(), i.productPrice()))
                            .toList());
        }
    }

    /** Thống kê một nhóm sản phẩm (giá bán sau khuyến mãi, đã tính sẵn). */
    public record StatsView(List<String> matchedCategories, String brand, int totalModels, int inStockModels,
                            int onSaleModels, String minPriceText, String maxPriceText, String avgPriceText,
                            List<BrandCount> brands, ProductView cheapest, ProductView mostExpensive,
                            String notice) {}

    static Map<String, String> specMap(List<Spec> specs, int max) {
        Map<String, String> m = new LinkedHashMap<>();
        specs.stream().limit(max).forEach(s -> m.putIfAbsent(s.name(), s.value()));
        return m;
    }

    /** Kết quả lỗi/thông báo cho model (không ném exception ra model). */
    public record Notice(String notice) {}

    public static Notice tooManyCalls() {
        return new Notice("Đã tra cứu quá nhiều lần cho câu hỏi này. Hãy trả lời khách bằng thông tin đã có.");
    }
}
