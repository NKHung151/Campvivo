package vn.campvivo.chatbot.catalog;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import vn.campvivo.chatbot.catalog.CatalogModels.ComboDetail;
import vn.campvivo.chatbot.catalog.CatalogModels.ProductDetail;
import vn.campvivo.chatbot.catalog.CatalogModels.ProductFilter;
import vn.campvivo.chatbot.catalog.CatalogModels.ProductSort;
import vn.campvivo.chatbot.support.IntegrationTest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * CB-10: query đọc catalog chạy đúng trên schema + seed thật của backend (cây danh mục 2 cấp V11 — D-38). Đổi tên cột ở
 * backend → test này đỏ.
 */
class JdbcCatalogReaderIT extends IntegrationTest {

    @Autowired
    CatalogReadPort catalog;

    private static ProductFilter filter(String text, List<String> paths, Long min, Long max, boolean inStock,
                                        ProductSort sort, int limit) {
        return new ProductFilter(text, null, paths, null, null, min, max, inStock, sort, limit);
    }

    @Test
    void filtersByPriceRangeInclusiveAndSortsByPrice() {
        List<ProductDetail> found = catalog.searchProducts(filter(null, null, 500_000L, 1_000_000L, false,
                ProductSort.PRICE_ASC, 50));
        assertThat(found).isNotEmpty();
        assertThat(found).allSatisfy(p -> assertThat(p.card().price()).isBetween(500_000L, 1_000_000L));
        assertThat(found).extracting(p -> p.card().price()).isSorted();
    }

    @Test
    void categoryFilterIncludesSubcategoriesAndExcludesInactiveAndOutOfStock() {
        String campingPath = catalog.categories().stream().filter(c -> c.slug().equals("leu-cho-ngu"))
                .findFirst().orElseThrow().path();
        List<ProductDetail> found = catalog.searchProducts(filter(null, List.of(campingPath), null, null, true,
                ProductSort.NEWEST, 500));
        assertThat(found).isNotEmpty();
        assertThat(found).allSatisfy(p -> {
            assertThat(p.card().categoryPath()).startsWith(campingPath);
            assertThat(p.card().availableQuantity()).isPositive();
        });
        // Danh mục con (vd. lều, túi ngủ) cũng có mặt
        assertThat(found).anyMatch(p -> p.card().categorySlug().equals("leu"));
        assertThat(found).anyMatch(p -> p.card().categorySlug().equals("tui-ngu"));

        String someSlug = found.get(0).card().slug();
        jdbc.sql("UPDATE products SET is_active = false WHERE slug = ?").param(someSlug).update();
        try {
            assertThat(catalog.findProduct(someSlug)).isEmpty();
        } finally {
            jdbc.sql("UPDATE products SET is_active = true WHERE slug = ?").param(someSlug).update();
        }
    }

    @Test
    void textSearchIgnoresVietnameseDiacritics() {
        List<ProductDetail> found = catalog.searchProducts(filter("leu 1 nguoi", null, null, null, false,
                ProductSort.RELEVANCE, 5));
        assertThat(found).isNotEmpty();
        assertThat(found.get(0).card().name()).containsIgnoringCase("Lều 1 người");
    }

    @Test
    void readsComboWithItemsSpecsAndImage() {
        ComboDetail combo = catalog.findCombo("combo-cam-trai-1-nguoi-co-ban").orElseThrow();
        assertThat(combo.price()).isEqualTo(5_490_000L);
        assertThat(combo.availableQuantity()).isEqualTo(5);
        assertThat(combo.items()).hasSize(4);
        assertThat(combo.items().get(0).productName()).contains("Lều 1 người");
        assertThat(combo.items().get(0).categorySlug()).isEqualTo("leu");
        assertThat(combo.primaryImageUrl()).isNotBlank();
        assertThat(combo.descriptionText()).doesNotContain("<p>");
        assertThat(combo.itemsTotal()).isPositive();
    }

    /**
     * Giá bán = công thức `Product.salePrice` của backend (D-30). Seed V7: chiến dịch "Xả hàng cuối mùa" −20% đang chạy,
     * "Chào hè" −100.000đ chưa tới ngày.
     */
    @Test
    void productPriceIsSalePriceAfterActiveCampaigns() {
        String onSale = jdbc.sql("""
                        SELECT p.slug FROM products p JOIN discount_campaign_products cp ON cp.product_id = p.id
                        JOIN discount_campaigns c ON c.id = cp.campaign_id
                        WHERE p.is_active AND c.discount_type = 'PERCENTAGE' AND c.is_active
                          AND c.start_date <= now() AND c.end_date > now()
                        ORDER BY p.id LIMIT 1""").query(String.class).single();
        ProductDetail p = catalog.findProduct(onSale).orElseThrow();
        long original = p.card().originalPrice();
        long percent = jdbc.sql("""
                        SELECT c.discount_value FROM discount_campaigns c
                        JOIN discount_campaign_products cp ON cp.campaign_id = c.id JOIN products p ON p.id = cp.product_id
                        WHERE p.slug = ? AND c.discount_type = 'PERCENTAGE' AND c.is_active
                          AND c.start_date <= now() AND c.end_date > now()""")
                .param(onSale).query(Long.class).single();
        assertThat(p.card().price()).isEqualTo(Math.round(original * (100 - percent) / 100.0));
        assertThat(p.card().onSale()).isTrue();

        // Lọc theo giá bán: giá gốc vượt trần nhưng giá bán vừa → vẫn tìm thấy
        long cap = p.card().price();
        assertThat(catalog.searchProducts(filter(null, null, null, cap, false, ProductSort.PRICE_DESC, 500)))
                .anyMatch(x -> x.card().slug().equals(onSale));

        // Sản phẩm không trong chiến dịch nào đang chạy: giá bán = giá gốc
        String plain = jdbc.sql("""
                        SELECT p.slug FROM products p WHERE p.is_active AND NOT EXISTS (
                          SELECT 1 FROM discount_campaign_products cp JOIN discount_campaigns c ON c.id = cp.campaign_id
                          WHERE cp.product_id = p.id AND c.is_active AND c.start_date <= now() AND c.end_date > now())
                        ORDER BY p.id LIMIT 1""").query(String.class).single();
        ProductDetail notOnSale = catalog.findProduct(plain).orElseThrow();
        assertThat(notOnSale.card().price()).isEqualTo(notOnSale.card().originalPrice());
        assertThat(notOnSale.card().onSale()).isFalse();

        // Thêm chiến dịch FIXED_AMOUNT đang chạy cho cùng sản phẩm: lấy mức thấp nhất; tắt đi → về như cũ
        long campaignId = jdbc.sql("""
                        INSERT INTO discount_campaigns (name, slug, discount_type, discount_value, start_date, end_date)
                        VALUES ('IT giảm tiền', 'it-giam-tien', 'FIXED_AMOUNT', ?, now() - interval '1 day',
                                now() + interval '1 day') RETURNING id""")
                .param(original - 1_000).query(Long.class).single();
        try {
            jdbc.sql("INSERT INTO discount_campaign_products (campaign_id, product_id) VALUES (?, ?)")
                    .params(campaignId, p.card().id()).update();
            assertThat(catalog.findProduct(onSale).orElseThrow().card().price()).isEqualTo(1_000L);
            jdbc.sql("UPDATE discount_campaigns SET is_active = false WHERE id = ?").param(campaignId).update();
            assertThat(catalog.findProduct(onSale).orElseThrow().card().price()).isEqualTo(cap);
        } finally {
            jdbc.sql("DELETE FROM discount_campaigns WHERE id = ?").param(campaignId).update();
        }
    }

    @Test
    void comboSearchCanSkipSoldOutCombos() {
        List<String> inStock = catalog.searchCombos(null, null, null, true, 50).stream().map(ComboDetail::slug).toList();
        List<String> all = catalog.searchCombos(null, null, null, false, 50).stream().map(ComboDetail::slug).toList();
        assertThat(inStock).doesNotContain("combo-ngu-am-mua-dong");
        assertThat(all).contains("combo-ngu-am-mua-dong");
        assertThat(catalog.searchCombos(null, null, 1_000_000L, false, 50))
                .allSatisfy(c -> assertThat(c.price()).isLessThanOrEqualTo(1_000_000L));
    }
}
