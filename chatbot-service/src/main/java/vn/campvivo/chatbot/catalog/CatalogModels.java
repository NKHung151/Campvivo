package vn.campvivo.chatbot.catalog;

import java.util.List;

/**
 * Dữ liệu catalog chatbot đọc từ DB (chỉ đọc). Tiền là số nguyên VND. `availableQuantity` = stock − reserved (BR-1).
 */
public final class CatalogModels {

    private CatalogModels() {
    }

    public record CategoryNode(long id, Long parentId, String name, String slug, String path) {}

    public record Spec(String name, String value) {}

    /**
     * Sản phẩm dạng gọn — dùng cho danh sách / thẻ kết quả. `price` = giá bán hiện tại sau chiến dịch (D-30) — dùng
     * cho mọi phép lọc / cộng tiền; `originalPrice` = giá gốc (`products.price`), lớn hơn `price` khi đang giảm.
     * `rating` = điểm TB đánh giá không bị ẩn (null = chưa có, D-35); `soldQuantity` = tổng số lượng trong đơn
     * CONFIRMED/SHIPPING/COMPLETED (định nghĩa "bán chạy" của backend, D-38).
     */
    public record ProductCard(long id, String slug, String name, String brand, long price, long originalPrice,
                              String categoryName, String categorySlug, String categoryPath, int availableQuantity,
                              String primaryImageUrl, String shortDescription, Double rating, int reviewCount,
                              long soldQuantity) {

        public boolean onSale() {
            return price < originalPrice;
        }
    }

    /** Sản phẩm đầy đủ — thêm thông số và mô tả đã bỏ HTML. */
    public record ProductDetail(ProductCard card, List<Spec> specs, String descriptionText) {}

    /** Thành phần combo; `productPrice` = giá bán lẻ hiện tại của sản phẩm (sau chiến dịch). */
    public record ComboItem(long productId, String productSlug, String productName, String categorySlug,
                            String categoryPath, long productPrice, int productAvailableQuantity, int quantity,
                            List<Spec> specs) {}

    public record ComboDetail(long id, String slug, String name, long price, String categoryName,
                              String categorySlug, int availableQuantity, String primaryImageUrl,
                              String descriptionText, List<ComboItem> items) {

        /** Tổng giá nếu mua lẻ từng thành phần theo giá bán hiện tại (để nói "tiết kiệm bao nhiêu"). */
        public long itemsTotal() {
            return items.stream().mapToLong(i -> i.productPrice() * i.quantity()).sum();
        }

        /** Tiết kiệm so với mua lẻ (≥ 0; combo đắt hơn mua lẻ thì 0). */
        public long savings() {
            return Math.max(0, itemsTotal() - price);
        }
    }

    /**
     * `DISCOUNT`: giảm nhiều % nhất; `RATING`: điểm đánh giá cao nhất (chưa có đánh giá xếp cuối); `BEST_SELLING`: bán
     * nhiều nhất. `LIGHTEST`: nhẹ nhất — xếp trong Java theo trọng lượng đọc từ thông số (D-54); SQL coi như
     * `RELEVANCE`.
     */
    public enum ProductSort { RELEVANCE, PRICE_ASC, PRICE_DESC, NEWEST, DISCOUNT, RATING, BEST_SELLING, LIGHTEST }

    /** Lọc theo tồn: còn hàng (mặc định), tất cả, chỉ hàng đang hết. */
    public enum StockStatus { IN_STOCK, ALL, OUT_OF_STOCK }

    /**
     * Bộ lọc tìm sản phẩm. Trường null = không lọc. `categoryPaths`: các tiền tố `categories.path` (lấy cả danh mục
     * con); `excludePaths`: tiền tố bị loại. `brand` khớp mềm (không dấu, bỏ khoảng trắng/ký tự đặc biệt).
     * `onSaleOnly`: chỉ sản phẩm đang có giá chiến dịch thấp hơn giá gốc (D-30).
     */
    public record ProductFilter(String text, float[] queryEmbedding, List<String> categoryPaths,
                                List<String> excludePaths, String brand, Long minPrice, Long maxPrice,
                                StockStatus stock, boolean onSaleOnly, ProductSort sort, int limit) {

        /** Lọc theo danh mục (không câu tìm), dùng cho tư vấn chuyến đi. */
        public static ProductFilter byCategory(List<String> paths, List<String> excludePaths, ProductSort sort,
                                               int limit) {
            return new ProductFilter(null, null, paths, excludePaths, null, null, null, StockStatus.IN_STOCK, false,
                    sort, limit);
        }

        public ProductFilter withoutText() {
            return new ProductFilter(null, null, categoryPaths, excludePaths, brand, minPrice, maxPrice, stock,
                    onSaleOnly, sort, limit);
        }

        public ProductFilter withStock(StockStatus newStock) {
            return new ProductFilter(text, queryEmbedding, categoryPaths, excludePaths, brand, minPrice, maxPrice,
                    newStock, onSaleOnly, sort, limit);
        }

        public ProductFilter withLimit(int newLimit) {
            return new ProductFilter(text, queryEmbedding, categoryPaths, excludePaths, brand, minPrice, maxPrice,
                    stock, onSaleOnly, sort, newLimit);
        }
    }

    /**
     * Một trang kết quả tìm sản phẩm. `total` = số sản phẩm khớp; khi có câu tìm, chỉ đếm trong nhóm liên quan nhất
     * (tối đa `app.chatbot.catalog.relevance-pool`).
     */
    public record ProductPage(List<ProductDetail> items, int total) {}

    /** Thống kê một nhóm sản phẩm theo giá bán (A4). Giá null khi nhóm rỗng. */
    public record ProductStats(int total, int inStock, int onSale, Long minPrice, Long maxPrice, Long avgPrice,
                               List<BrandCount> brands) {}

    public record BrandCount(String brand, int count) {}

    /**
     * Biến thể của sản phẩm (D-37): tuỳ chọn ("Màu sắc": [Tím, Đen]) và từng tổ hợp còn bao nhiêu. Sản phẩm không có
     * tuỳ chọn → `options` rỗng.
     */
    public record ProductVariants(List<VariantOption> options, List<VariantStock> variants) {}

    public record VariantOption(String name, List<String> values) {}

    /** `title` = các giá trị nối bằng " / ", vd. "Tím / M". */
    public record VariantStock(String title, int available) {}
}
