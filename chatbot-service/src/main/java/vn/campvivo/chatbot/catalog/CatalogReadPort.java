package vn.campvivo.chatbot.catalog;

import vn.campvivo.chatbot.catalog.CatalogModels.CategoryNode;
import vn.campvivo.chatbot.catalog.CatalogModels.ComboDetail;
import vn.campvivo.chatbot.catalog.CatalogModels.ProductDetail;
import vn.campvivo.chatbot.catalog.CatalogModels.ProductFilter;
import vn.campvivo.chatbot.catalog.CatalogModels.ProductPage;
import vn.campvivo.chatbot.catalog.CatalogModels.ProductStats;
import vn.campvivo.chatbot.catalog.CatalogModels.ProductVariants;

import java.util.List;
import java.util.Optional;

/**
 * Cổng đọc catalog của chatbot (chỉ đọc). Hiện cài bằng JDBC trên DB dùng chung ({@code JdbcCatalogReader});
 * khi gộp vào backend (D-49) thay bằng adapter gọi service public của module catalog/combo. Chỉ trả mặt hàng
 * đang bán (`is_active`).
 */
public interface CatalogReadPort {

    List<CategoryNode> categories();

    /**
     * Tìm sản phẩm. Có câu tìm: lọc các sản phẩm đủ liên quan trước (D-51), rồi mới sắp xếp theo `sort` — "lều đắt
     * nhất" chỉ xếp giá trong các mẫu liên quan tới lều, không xếp trên cả cửa hàng. Kết quả gồm thông số.
     */
    ProductPage searchProductPage(ProductFilter filter);

    /** Như {@link #searchProductPage} nhưng chỉ lấy danh sách. */
    default List<ProductDetail> searchProducts(ProductFilter filter) {
        return searchProductPage(filter).items();
    }

    /** Thống kê nhóm sản phẩm khớp `filter` (số mẫu, khoảng giá, giá TB, thương hiệu); bỏ qua `sort`/`limit`. */
    ProductStats productStats(ProductFilter filter);

    /** Tuỳ chọn (màu, size…) và tồn từng biến thể của sản phẩm (D-37). */
    ProductVariants variants(long productId);

    Optional<ProductDetail> findProduct(String slug);

    List<ProductDetail> findProducts(List<String> slugs);

    /** Combo đang bán; `text` / `queryEmbedding` / `maxPrice` null = không lọc. */
    List<ComboDetail> searchCombos(String text, float[] queryEmbedding, Long maxPrice, boolean inStockOnly, int limit);

    Optional<ComboDetail> findCombo(String slug);

    /** Toàn bộ sản phẩm đang bán (job embedding). */
    List<ProductDetail> allActiveProducts();

    /** Toàn bộ combo đang bán, kể cả hết bộ (job embedding). */
    List<ComboDetail> allActiveCombos();
}
