package vn.campvivo.chatbot.tools;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.beans.factory.annotation.Autowired;
import vn.campvivo.chatbot.catalog.CatalogModels.ProductDetail;
import vn.campvivo.chatbot.catalog.CatalogModels.ProductFilter;
import vn.campvivo.chatbot.catalog.CatalogModels.ProductSort;
import vn.campvivo.chatbot.catalog.CatalogModels.StockStatus;
import vn.campvivo.chatbot.catalog.CatalogReadPort;
import vn.campvivo.chatbot.catalog.CategoryResolver;
import vn.campvivo.chatbot.common.util.TextUtil;
import vn.campvivo.chatbot.support.IntegrationTest;
import vn.campvivo.chatbot.tools.CatalogTools.ComboSearchResult;
import vn.campvivo.chatbot.tools.CatalogTools.CompareResult;
import vn.campvivo.chatbot.tools.CatalogTools.ResolvedName;
import vn.campvivo.chatbot.tools.CatalogTools.SearchResult;
import vn.campvivo.chatbot.tools.PromotionTools.CampaignView;
import vn.campvivo.chatbot.tools.PromotionTools.PromotionsResult;
import vn.campvivo.chatbot.tools.PromotionTools.VoucherView;
import vn.campvivo.chatbot.tools.ToolViews.ComboView;
import vn.campvivo.chatbot.tools.ToolViews.Notice;
import vn.campvivo.chatbot.tools.ToolViews.ProductDetailView;
import vn.campvivo.chatbot.tools.ToolViews.StatsView;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * B2: thống kê, sắp xếp theo đánh giá / bán chạy, tiết kiệm combo, combo chứa sản phẩm, so sánh theo tên, biến thể,
 * khuyến mãi — trên seed thật của backend; dữ liệu đánh giá / đơn / voucher chèn trong test và dọn sau test.
 */
class InsightToolsIT extends IntegrationTest {

    @Autowired
    CatalogTools catalogTools;
    @Autowired
    PromotionTools promotionTools;
    @Autowired
    CatalogReadPort catalog;
    @Autowired
    CategoryResolver categories;

    private static ToolContext ctx() {
        return new ToolContext(Map.of(ToolSession.CONTEXT_KEY, new ToolSession(5)));
    }

    private List<ProductDetail> allIn(String category) {
        return catalog.searchProducts(new ProductFilter(null, null, categories.resolve(category).paths(), null, null,
                null, null, StockStatus.ALL, false, ProductSort.PRICE_ASC, 500));
    }

    @Test
    void statsAreComputedOnSalePricesAndIncludeOutOfStockModels() {
        List<ProductDetail> bags = allIn("túi ngủ");
        StatsView s = (StatsView) catalogTools.productStats("túi ngủ", null, null, null, ctx());

        assertThat(s.matchedCategories()).containsExactly("Túi ngủ");
        assertThat(s.totalModels()).isEqualTo(bags.size());
        assertThat(s.inStockModels()).isEqualTo((int) bags.stream().filter(p -> p.card().availableQuantity() > 0).count());
        long min = bags.get(0).card().price();
        long max = bags.get(bags.size() - 1).card().price();
        long avg = BigDecimal.valueOf(bags.stream().mapToLong(p -> p.card().price()).sum())
                .divide(BigDecimal.valueOf(bags.size()), 0, RoundingMode.HALF_UP)
                .setScale(-3, RoundingMode.HALF_UP).longValue();
        assertThat(s.minPriceText()).isEqualTo(TextUtil.formatVnd(min));
        assertThat(s.maxPriceText()).isEqualTo(TextUtil.formatVnd(max));
        assertThat(s.avgPriceText()).isEqualTo(TextUtil.formatVnd(avg));
        assertThat(s.cheapest().price()).isEqualTo(min);
        assertThat(s.mostExpensive().price()).isEqualTo(max);
        assertThat(s.brands()).isNotEmpty();
        assertThat(s.brands().stream().mapToInt(b -> b.count()).sum()).isLessThanOrEqualTo(s.totalModels());

        assertThat(catalogTools.productStats("xe tăng", null, null, null, ctx())).isInstanceOf(Notice.class);
    }

    @Test
    void ratingAndBestSellingSortsUseVisibleReviewsAndConfirmedOrdersOnly() {
        List<ProductDetail> bags = allIn("túi ngủ").stream().filter(p -> p.card().availableQuantity() > 0).toList();
        long a = bags.get(0).card().id();
        long b = bags.get(1).card().id();
        long u1 = createUser("CUSTOMER");
        long u2 = createUser("CUSTOMER");
        try {
            review(u1, a, 5, false);
            review(u2, a, 1, true);              // bị ẩn → không tính
            review(u1, b, 4, false);
            order(u1, "CONFIRMED", b, 3);
            order(u2, "CANCELLED", a, 10);       // đơn huỷ → không tính

            SearchResult byRating = search("túi ngủ", "RATING");
            assertThat(byRating.products().get(0).slug()).isEqualTo(bags.get(0).card().slug());
            assertThat(byRating.products().get(0).rating()).isEqualTo(5.0);
            assertThat(byRating.products().get(0).reviewCount()).isEqualTo(1);
            assertThat(byRating.products().get(1).rating()).isEqualTo(4.0);

            SearchResult bySales = search("túi ngủ", "BEST_SELLING");
            assertThat(bySales.products().get(0).slug()).isEqualTo(bags.get(1).card().slug());
            assertThat(bySales.products().get(0).sold()).isEqualTo(3);
            assertThat(bySales.notice()).doesNotContain("Chưa mẫu nào");
        } finally {
            jdbc.sql("DELETE FROM orders WHERE user_id IN (?, ?)").params(u1, u2).update();
            jdbc.sql("DELETE FROM reviews WHERE user_id IN (?, ?)").params(u1, u2).update();
        }
        // Nhóm chưa có đánh giá / đơn nào → bot được dặn không nói "tốt nhất", "bán chạy nhất"
        assertThat(search("ghế", "RATING").notice()).contains("Chưa mẫu nào").contains("đánh giá");
        assertThat(search("ghế", "BEST_SELLING").notice()).contains("Chưa mẫu nào").contains("đơn bán")
                .doesNotContain("đang hết hàng (không liệt kê)");
    }

    @Test
    void combosShowSavingsAndCanBeFilteredByComponent() {
        ComboSearchResult withTent = (ComboSearchResult) catalogTools.searchCombos(null, null, "lều Coleman", ctx());
        assertThat(withTent.combos()).extracting(ComboView::slug).contains("combo-cam-trai-1-nguoi-co-ban");
        assertThat(withTent.combos()).allSatisfy(c -> {
            assertThat(c.items()).anyMatch(i -> TextUtil.containsAllWords(i.name(), "lều Coleman"));
            assertThat(c.savings()).isEqualTo(Math.max(0, c.retailTotal() - c.price()));
        });
        ComboView camping = withTent.combos().stream()
                .filter(c -> c.slug().equals("combo-cam-trai-1-nguoi-co-ban")).findFirst().orElseThrow();
        assertThat(camping.savings()).isPositive();
        assertThat(camping.savingsText()).endsWith("đ");

        ComboSearchResult none = (ComboSearchResult) catalogTools.searchCombos(null, null, "xe đạp", ctx());
        assertThat(none.combos()).isEmpty();
        assertThat(none.notice()).contains("xe đạp");
    }

    @Test
    void compareAcceptsProductNamesAndFlagsDuplicatesAndUnknowns() {
        CompareResult r = (CompareResult) catalogTools.compareProducts(
                List.of("lều Coleman Instant", "túi ngủ Northpeak"), ctx());
        assertThat(r.products()).hasSize(2);
        assertThat(r.resolvedAs()).allMatch(ResolvedName::confident);
        assertThat(r.products().get(0).name()).contains("Coleman Instant");
        assertThat(r.products().get(1).name()).contains("Northpeak");

        CompareResult same = (CompareResult) catalogTools.compareProducts(
                List.of("lều Coleman Instant", "Lều 1 người Coleman"), ctx());
        assertThat(same.products()).hasSize(1);
        assertThat(same.notice()).contains("cùng một sản phẩm");

        CompareResult unknown = (CompareResult) catalogTools.compareProducts(
                List.of("lều Coleman Instant", "qwerty zxcvb"), ctx());
        assertThat(unknown.notFound()).containsExactly("qwerty zxcvb");
    }

    @Test
    void productDetailListsOptionsAndVariantStock() {
        String withOptions = jdbc.sql("""
                        SELECT p.slug FROM products p WHERE p.is_active
                          AND EXISTS (SELECT 1 FROM product_options o WHERE o.product_id = p.id)
                        ORDER BY p.id LIMIT 1""").query(String.class).single();
        ProductDetailView d = (ProductDetailView) catalogTools.getProductDetail(withOptions, ctx());
        assertThat(d.options()).isNotEmpty().allSatisfy(o -> assertThat(o.values()).isNotEmpty());
        assertThat(d.variants()).isNotEmpty().allSatisfy(v -> {
            assertThat(v.title()).isNotBlank();
            assertThat(v.available()).isGreaterThanOrEqualTo(0);
        });

        String plain = jdbc.sql("""
                        SELECT p.slug FROM products p WHERE p.is_active
                          AND NOT EXISTS (SELECT 1 FROM product_options o WHERE o.product_id = p.id)
                        ORDER BY p.id LIMIT 1""").query(String.class).single();
        ProductDetailView noOptions = (ProductDetailView) catalogTools.getProductDetail(plain, ctx());
        assertThat(noOptions.options()).isEmpty();
        assertThat(noOptions.variants()).isEmpty();
    }

    @Test
    void promotionsListOnlyRunningCampaignsAndUsablePublicVouchers() {
        String tag = UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        voucher("ITOK" + tag, true, "1 day", 10, 0);
        voucher("ITHET" + tag, true, "-1 day", 10, 0);          // hết hạn
        voucher("ITAN" + tag, false, "1 day", 10, 0);           // không công khai
        voucher("ITDUNG" + tag, true, "1 day", 1, 1);           // hết lượt
        try {
            PromotionsResult r = (PromotionsResult) promotionTools.activePromotions(ctx());
            assertThat(r.vouchers()).extracting(VoucherView::code).contains("ITOK" + tag)
                    .doesNotContain("ITHET" + tag, "ITAN" + tag, "ITDUNG" + tag);
            VoucherView ok = r.vouchers().stream().filter(v -> v.code().equals("ITOK" + tag)).findFirst().orElseThrow();
            assertThat(ok.discountText()).isEqualTo("Giảm 50.000đ");
            assertThat(ok.conditionText()).contains("500.000đ");
            // Seed V7: "Xả hàng cuối mùa" −20% đang chạy, "Chào hè" chưa tới ngày
            assertThat(r.campaigns()).extracting(CampaignView::name).contains("Xả hàng cuối mùa")
                    .doesNotContain("Chào hè cùng Campvivo");
            assertThat(r.campaigns()).filteredOn(c -> c.name().equals("Xả hàng cuối mùa"))
                    .singleElement().satisfies(c -> {
                        assertThat(c.discountText()).isEqualTo("Giảm 20%");
                        assertThat(c.productCount()).isPositive();
                    });
        } finally {
            jdbc.sql("DELETE FROM vouchers WHERE code LIKE ?").param("IT%" + tag).update();
        }
    }

    private SearchResult search(String category, String sort) {
        return (SearchResult) catalogTools.searchProducts(null, category, null, null, null, sort, "ALL", null, 5, null, null, null, null,
                ctx());
    }

    private void review(long userId, long productId, int rating, boolean hidden) {
        jdbc.sql("""
                        INSERT INTO reviews (user_id, product_id, rating, content, is_hidden, hidden_reason, hidden_at)
                        VALUES (?, ?, ?, 'test', ?, CASE WHEN ? THEN 'test' END, CASE WHEN ? THEN now() END)""")
                .params(userId, productId, rating, hidden, hidden, hidden).update();
    }

    private void order(long userId, String status, long productId, int quantity) {
        long orderId = jdbc.sql("""
                        INSERT INTO orders (order_code, user_id, subtotal, final_amount, recipient_name, recipient_phone,
                                            shipping_address, shipping_district_id, shipping_ward_code, payment_method,
                                            status)
                        VALUES (?, ?, 100000, 100000, 'Test', '0900000000', 'Hà Nội', 1, 'W1', 'COD', ?)
                        RETURNING id""")
                .params("IT-" + UUID.randomUUID().toString().substring(0, 12), userId, status)
                .query(Long.class).single();
        jdbc.sql("""
                        INSERT INTO order_items (order_id, product_id, item_name, original_price, unit_price, quantity,
                                                 line_total)
                        VALUES (?, ?, 'test', 100000, 100000, ?, 100000)""")
                .params(orderId, productId, quantity).update();
    }

    private void voucher(String code, boolean isPublic, String expiresIn, int quantity, int used) {
        jdbc.sql("""
                        INSERT INTO vouchers (code, discount_type, discount_value, min_order_value, quantity, used_count,
                                              start_date, expiry_date, is_public)
                        VALUES (?, 'FIXED_AMOUNT', 50000, 500000, ?, ?, now() - interval '2 days',
                                now() + CAST(? AS interval), ?)""")
                .params(code, quantity, used, expiresIn, isPublic).update();
    }
}
