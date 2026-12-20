package vn.campvivo.chatbot.catalog.jdbc;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import vn.campvivo.chatbot.catalog.CatalogModels.CategoryNode;
import vn.campvivo.chatbot.catalog.CatalogModels.ComboDetail;
import vn.campvivo.chatbot.catalog.CatalogModels.ComboItem;
import vn.campvivo.chatbot.catalog.CatalogModels.ProductCard;
import vn.campvivo.chatbot.catalog.CatalogModels.ProductDetail;
import vn.campvivo.chatbot.catalog.CatalogModels.ProductFilter;
import vn.campvivo.chatbot.catalog.CatalogModels.BrandCount;
import vn.campvivo.chatbot.catalog.CatalogModels.ProductPage;
import vn.campvivo.chatbot.catalog.CatalogModels.ProductStats;
import vn.campvivo.chatbot.catalog.CatalogModels.ProductVariants;
import vn.campvivo.chatbot.catalog.CatalogModels.ProductSort;
import vn.campvivo.chatbot.catalog.CatalogModels.Spec;
import vn.campvivo.chatbot.catalog.CatalogModels.StockStatus;
import vn.campvivo.chatbot.catalog.CatalogModels.VariantOption;
import vn.campvivo.chatbot.catalog.CatalogModels.VariantStock;
import vn.campvivo.chatbot.catalog.CatalogReadPort;
import vn.campvivo.chatbot.common.config.ChatbotProperties;
import vn.campvivo.chatbot.common.util.PgVector;
import vn.campvivo.chatbot.common.util.TextUtil;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Đọc catalog bằng SQL trên DB dùng chung (D-49) — chỉ SELECT, query cố định, tham số bind (không ghép chuỗi giá trị).
 * Schema theo docs/02-ky-thuat/database.md 3.2–3.6; đổi tên cột ở đó thì JdbcCatalogReaderIT báo lỗi.
 * <p>Xếp hạng khi có câu tìm: 0.7 × độ giống embedding (chatbot_item_embeddings) + 0.3 × strict_word_similarity
 * của chữ đã bỏ dấu (pg_trgm + unaccent). Chưa có embedding thì chỉ dùng chữ.
 * <p>Giá sản phẩm = giá bán sau chiến dịch (D-30): lọc, sắp xếp, hiển thị, tư vấn ngân sách đều theo giá này; giá gốc
 * giữ ở {@code originalPrice}. Combo không có giá chiến dịch.
 */
@Repository
public class JdbcCatalogReader implements CatalogReadPort {

    private static final Logger log = LoggerFactory.getLogger(JdbcCatalogReader.class);
    private static final TypeReference<List<Spec>> SPECS = new TypeReference<>() { };
    /**
     * Ngưỡng strict_word_similarity khi sản phẩm chỉ chấm bằng chữ (chưa có embedding / không embed được câu tìm).
     * Đo trên seed: khớp đúng từ = 1.0; "lều" với "leo", "Led", "LE28" ≤ 0.33.
     */
    private static final double TEXT_ONLY_MIN_SIMILARITY = 0.5;
    private static final int DESCRIPTION_MAX_CHARS = 600;

    /**
     * Giá bán sau chiến dịch của sản phẩm alias {@code p} → cột {@code sp.sale_price}. CHÉP ĐÚNG công thức
     * {@code @Formula} của {@code vn.campvivo.catalog.Product.salePrice} ở backend (D-30): mức thấp nhất trên các chiến
     * dịch đang hiệu lực theo {@code now()} của DB, không có thì {@code price}. Đổi công thức ở backend phải đổi ở đây
     * (JdbcCatalogReaderIT kiểm cả PERCENTAGE, FIXED_AMOUNT, chiến dịch hết hạn/tắt).
     */
    static final String SALE_PRICE_JOIN = """
             LEFT JOIN LATERAL (
              SELECT COALESCE(MIN(CASE WHEN dc.discount_type = 'PERCENTAGE'
                                       THEN ROUND(p.price * (100 - dc.discount_value) / 100.0)
                                       ELSE GREATEST(p.price - dc.discount_value, 0) END), p.price) AS sale_price
              FROM discount_campaign_products dcp JOIN discount_campaigns dc ON dc.id = dcp.campaign_id
              WHERE dcp.product_id = p.id AND dc.is_active AND dc.start_date <= now() AND dc.end_date > now()
            ) sp ON TRUE""";

    private static final String PRODUCT_COLUMNS = """
            p.id, p.slug, p.name, p.brand, p.price AS original_price, sp.sale_price, p.short_description,
            p.description, p.specs::text AS specs,
            c.name AS category_name, c.slug AS category_slug, c.path AS category_path,
            p.stock_quantity - p.reserved_quantity AS available,
            (SELECT i.image_url FROM images i WHERE i.product_id = p.id
              ORDER BY i.is_primary DESC, i.display_order, i.id LIMIT 1) AS image_url,
            (SELECT ROUND(AVG(r.rating), 1) FROM reviews r WHERE r.product_id = p.id AND NOT r.is_hidden) AS rating,
            (SELECT count(*) FROM reviews r WHERE r.product_id = p.id AND NOT r.is_hidden) AS review_count,
            (SELECT coalesce(sum(oi.quantity), 0) FROM order_items oi JOIN orders o ON o.id = oi.order_id
              WHERE oi.product_id = p.id AND o.status IN ('CONFIRMED', 'SHIPPING', 'COMPLETED')) AS sold_quantity
            """;

    private static final String PRODUCT_FROM = " FROM products p JOIN categories c ON c.id = p.category_id"
            + SALE_PRICE_JOIN;

    private final NamedParameterJdbcTemplate jdbc;
    private final ObjectMapper objectMapper;
    private final ChatbotProperties.Catalog catalogProps;

    public JdbcCatalogReader(NamedParameterJdbcTemplate jdbc, ObjectMapper objectMapper, ChatbotProperties props) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
        this.catalogProps = props.chatbot().catalog();
    }

    @Override
    public List<CategoryNode> categories() {
        return jdbc.query("SELECT id, parent_id, name, slug, path FROM categories ORDER BY path",
                (rs, i) -> new CategoryNode(rs.getLong("id"), (Long) rs.getObject("parent_id"),
                        rs.getString("name"), rs.getString("slug"), rs.getString("path")));
    }

    /**
     * Có câu tìm: (1) chỉ giữ sản phẩm đủ liên quan — điểm ≥ `min-relevance` (có embedding) hoặc
     * strict_word_similarity ≥ 0.5 (chỉ chữ); (2) lấy tối đa `relevance-pool` mẫu liên quan nhất; (3) rồi mới sắp xếp
     * theo `sort` và cắt `limit` (D-51). Sản phẩm chưa có embedding (mới thêm, job chưa chạy) chấm bằng điểm chữ.
     */
    @Override
    public ProductPage searchProductPage(ProductFilter f) {
        Candidates cand = candidates(f);
        String order = switch (f.sort() == null ? ProductSort.RELEVANCE : f.sort()) {
            case PRICE_ASC -> "sale_price ASC, id";
            case PRICE_DESC -> "sale_price DESC, id";
            case NEWEST -> "created_at DESC, id";
            case DISCOUNT -> "sale_price::numeric / NULLIF(original_price, 0) ASC, sale_price DESC, id";
            // Chưa có đánh giá xếp cuối; hoà điểm → nhiều đánh giá hơn (D-35)
            case RATING -> "rating DESC NULLS LAST, review_count DESC, id";
            // Bán chạy = tổng số lượng trong đơn CONFIRMED/SHIPPING/COMPLETED (cùng định nghĩa backend, D-38)
            case BEST_SELLING -> "sold_quantity DESC, review_count DESC, created_at DESC, id";
            // LIGHTEST xếp ở tầng tool theo thông số đã đọc (D-54)
            case RELEVANCE, LIGHTEST -> cand.scored() ? "score DESC, id" : "created_at DESC, id";
        };
        MapSqlParameterSource params = cand.params().addValue("limit", Math.max(1, f.limit()));
        List<ProductDetail> items = jdbc.query(cand.with() + "SELECT * FROM cand ORDER BY " + order + " LIMIT :limit",
                params, (rs, i) -> mapProduct(rs));
        Integer total = jdbc.queryForObject(cand.with() + "SELECT count(*) FROM cand", params, Integer.class);
        return new ProductPage(items, total == null ? items.size() : total);
    }

    /** Thống kê trên cùng tập ứng viên với {@link #searchProductPage} (bỏ qua `sort`, `limit`). */
    @Override
    public ProductStats productStats(ProductFilter f) {
        Candidates cand = candidates(f);
        ProductStats base = jdbc.queryForObject(cand.with() + """
                        SELECT count(*) AS total, count(*) FILTER (WHERE available > 0) AS in_stock,
                               count(*) FILTER (WHERE sale_price < original_price) AS on_sale,
                               min(sale_price) AS min_price, max(sale_price) AS max_price,
                               round(avg(sale_price), -3) AS avg_price
                        FROM cand""", cand.params(), (rs, i) -> new ProductStats(rs.getInt("total"),
                        rs.getInt("in_stock"), rs.getInt("on_sale"), longOrNull(rs, "min_price"),
                        longOrNull(rs, "max_price"), longOrNull(rs, "avg_price"), List.of()));
        List<BrandCount> brands = jdbc.query(cand.with() + """
                        SELECT brand, count(*) AS n FROM cand WHERE brand IS NOT NULL AND brand <> ''
                        GROUP BY brand ORDER BY n DESC, brand""", cand.params(),
                (rs, i) -> new BrandCount(rs.getString("brand"), rs.getInt("n")));
        return new ProductStats(base.total(), base.inStock(), base.onSale(), base.minPrice(), base.maxPrice(),
                base.avgPrice(), brands);
    }

    /** CTE `cand` (sản phẩm khớp bộ lọc; có câu tìm thì chỉ nhóm liên quan nhất) + tham số. */
    private record Candidates(String with, MapSqlParameterSource params, boolean scored) {}

    private Candidates candidates(ProductFilter f) {
        MapSqlParameterSource params = new MapSqlParameterSource();
        StringBuilder where = new StringBuilder(" WHERE p.is_active");
        String join = "";
        String score = null;

        boolean hasText = f.text() != null && !f.text().isBlank();
        if (hasText) {
            params.addValue("text", f.text().trim());
            params.addValue("minText", TEXT_ONLY_MIN_SIMILARITY);
            // strict_word_similarity so theo nguyên từ: "lều" khớp "Lều", "Tăng lều" nhưng không khớp "leo", "Led"
            String textScore = "strict_word_similarity(unaccent(lower(:text)), "
                    + "unaccent(lower(p.name || ' ' || coalesce(p.brand, '') || ' ' || c.name)))";
            if (f.queryEmbedding() != null) {
                join = " LEFT JOIN chatbot_item_embeddings e ON e.item_type = 'PRODUCT' AND e.item_id = p.id";
                params.addValue("qvec", PgVector.toLiteral(f.queryEmbedding()));
                params.addValue("minRelevance", catalogProps.minRelevance());
                String hybrid = "0.7 * (1 - (e.embedding <=> CAST(:qvec AS vector))) + 0.3 * " + textScore;
                score = "(CASE WHEN e.embedding IS NULL THEN " + textScore + " ELSE " + hybrid + " END)";
                where.append(" AND ((e.embedding IS NULL AND ").append(textScore).append(" >= :minText)")
                        .append(" OR (e.embedding IS NOT NULL AND ").append(hybrid).append(" >= :minRelevance))");
            } else {
                score = textScore;
                where.append(" AND ").append(textScore).append(" >= :minText");
            }
        }

        appendPathFilter(where, params, "c.path", f.categoryPaths(), "cp", false);
        appendPathFilter(where, params, "c.path", f.excludePaths(), "xp", true);
        if (f.brand() != null && !f.brand().isBlank()) {
            // "nature hike", "NatureHike", "Nature-Hike" đều khớp "Naturehike"
            where.append(" AND ").append(compactText("coalesce(p.brand, '')")).append(" = ")
                    .append(compactText(":brand"));
            params.addValue("brand", f.brand().trim());
        }
        if (f.minPrice() != null) {
            where.append(" AND sp.sale_price >= :minPrice");
            params.addValue("minPrice", f.minPrice());
        }
        if (f.maxPrice() != null) {
            where.append(" AND sp.sale_price <= :maxPrice");
            params.addValue("maxPrice", f.maxPrice());
        }
        switch (f.stock() == null ? StockStatus.IN_STOCK : f.stock()) {
            case IN_STOCK -> where.append(" AND p.stock_quantity - p.reserved_quantity > 0");
            case OUT_OF_STOCK -> where.append(" AND p.stock_quantity - p.reserved_quantity <= 0");
            case ALL -> { }
        }
        if (f.onSaleOnly()) {
            where.append(" AND sp.sale_price < p.price");
        }

        String select = "SELECT " + PRODUCT_COLUMNS + ", p.created_at"
                + (score != null ? ", " + score + " AS score" : "")
                + PRODUCT_FROM + join + where
                + (score != null ? " ORDER BY score DESC, p.id LIMIT :pool" : "");
        if (score != null) {
            params.addValue("pool", catalogProps.relevancePool());
        }
        return new Candidates("WITH cand AS (" + select + ") ", params, score != null);
    }

    private static Long longOrNull(ResultSet rs, String column) throws SQLException {
        BigDecimal v = rs.getBigDecimal(column);
        return v == null ? null : v.longValue();
    }

    /** Chữ không dấu, viết thường, chỉ còn a-z0-9 — so thương hiệu bỏ qua cách viết. */
    private static String compactText(String sqlExpr) {
        return "regexp_replace(lower(unaccent(" + sqlExpr + ")), '[^a-z0-9]', '', 'g')";
    }

    @Override
    public Optional<ProductDetail> findProduct(String slug) {
        return findProducts(List.of(slug)).stream().findFirst();
    }

    @Override
    public List<ProductDetail> findProducts(List<String> slugs) {
        if (slugs == null || slugs.isEmpty()) {
            return List.of();
        }
        String sql = "SELECT " + PRODUCT_COLUMNS + PRODUCT_FROM + " WHERE p.is_active AND p.slug IN (:slugs)";
        List<ProductDetail> found = jdbc.query(sql, new MapSqlParameterSource("slugs", slugs),
                (rs, i) -> mapProduct(rs));
        // Giữ thứ tự slug được hỏi
        Map<String, ProductDetail> bySlug = new LinkedHashMap<>();
        found.forEach(p -> bySlug.put(p.card().slug(), p));
        return slugs.stream().map(bySlug::get).filter(p -> p != null).distinct().toList();
    }

    @Override
    public List<ComboDetail> searchCombos(String text, float[] queryEmbedding, Long maxPrice, boolean inStockOnly,
                                          int limit) {
        MapSqlParameterSource params = new MapSqlParameterSource();
        StringBuilder where = new StringBuilder(" WHERE pc.is_active");
        String join = "";
        String score = null;
        boolean hasText = text != null && !text.isBlank();
        if (hasText) {
            params.addValue("text", text.trim());
        }
        String textScore = "word_similarity(unaccent(lower(:text)), unaccent(lower(pc.name || ' ' || c.name)))";
        if (queryEmbedding != null) {
            join = " LEFT JOIN chatbot_item_embeddings e ON e.item_type = 'COMBO' AND e.item_id = pc.id";
            params.addValue("qvec", PgVector.toLiteral(queryEmbedding));
            String vectorScore = "coalesce(1 - (e.embedding <=> CAST(:qvec AS vector)), 0)";
            score = hasText ? "0.7 * " + vectorScore + " + 0.3 * " + textScore : vectorScore;
        } else if (hasText) {
            score = textScore;
        }
        if (maxPrice != null) {
            where.append(" AND pc.combo_price <= :maxPrice");
            params.addValue("maxPrice", maxPrice);
        }
        if (inStockOnly) {
            where.append(" AND pc.stock_quantity - pc.reserved_quantity > 0");
        }
        params.addValue("limit", Math.max(1, limit));
        String sql = "SELECT pc.id" + (score != null ? ", " + score + " AS score" : "")
                + " FROM product_combos pc JOIN categories c ON c.id = pc.category_id" + join + where
                + " ORDER BY " + (score != null ? "score DESC, " : "") + "pc.created_at DESC, pc.id LIMIT :limit";
        List<Long> ids = jdbc.queryForList(sql, params).stream()
                .map(row -> ((Number) row.get("id")).longValue()).toList();
        return loadCombos(ids);
    }

    @Override
    public Optional<ComboDetail> findCombo(String slug) {
        List<Long> ids = jdbc.queryForList("SELECT id FROM product_combos WHERE is_active AND slug = :slug",
                new MapSqlParameterSource("slug", slug), Long.class);
        return loadCombos(ids).stream().findFirst();
    }

    @Override
    public List<ProductDetail> allActiveProducts() {
        return jdbc.query("SELECT " + PRODUCT_COLUMNS + PRODUCT_FROM + " WHERE p.is_active ORDER BY p.id",
                (rs, i) -> mapProduct(rs));
    }

    @Override
    public List<ComboDetail> allActiveCombos() {
        return loadCombos(jdbc.queryForList("SELECT id FROM product_combos WHERE is_active ORDER BY id",
                new MapSqlParameterSource(), Long.class));
    }

    /** Nạp combo + thành phần theo đúng thứ tự `ids`. */
    private List<ComboDetail> loadCombos(List<Long> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        MapSqlParameterSource params = new MapSqlParameterSource("ids", ids);
        Map<Long, List<ComboItem>> items = new LinkedHashMap<>();
        // Giá thành phần = giá bán lẻ hiện tại (sau chiến dịch) → itemsTotal so được với giá combo
        jdbc.query("""
                SELECT ci.combo_id, p.id, p.slug, p.name, sp.sale_price,
                       p.stock_quantity - p.reserved_quantity AS available,
                       ci.quantity, p.specs::text AS specs, c.slug AS category_slug, c.path AS category_path
                FROM combo_items ci
                JOIN products p ON p.id = ci.product_id
                JOIN categories c ON c.id = p.category_id
                """ + SALE_PRICE_JOIN + """

                WHERE ci.combo_id IN (:ids)
                ORDER BY ci.combo_id, ci.id
                """, params, rs -> {
            items.computeIfAbsent(rs.getLong("combo_id"), k -> new ArrayList<>()).add(new ComboItem(
                    rs.getLong("id"), rs.getString("slug"), rs.getString("name"), rs.getString("category_slug"),
                    rs.getString("category_path"), rs.getBigDecimal("sale_price").longValue(), rs.getInt("available"),
                    rs.getInt("quantity"), parseSpecs(rs.getString("specs"))));
        });
        Map<Long, ComboDetail> byId = new LinkedHashMap<>();
        jdbc.query("""
                SELECT pc.id, pc.slug, pc.name, pc.combo_price, pc.description, c.name AS category_name,
                       c.slug AS category_slug, pc.stock_quantity - pc.reserved_quantity AS available,
                       coalesce(
                         (SELECT i.image_url FROM images i WHERE i.combo_id = pc.id
                           ORDER BY i.is_primary DESC, i.display_order, i.id LIMIT 1),
                         (SELECT i.image_url FROM combo_items ci JOIN images i ON i.product_id = ci.product_id
                           AND i.is_primary WHERE ci.combo_id = pc.id ORDER BY ci.id LIMIT 1)) AS image_url
                FROM product_combos pc JOIN categories c ON c.id = pc.category_id
                WHERE pc.id IN (:ids)
                """, params, rs -> {
            long id = rs.getLong("id");
            byId.put(id, new ComboDetail(id, rs.getString("slug"), rs.getString("name"),
                    rs.getBigDecimal("combo_price").longValue(), rs.getString("category_name"),
                    rs.getString("category_slug"), rs.getInt("available"), rs.getString("image_url"),
                    TextUtil.truncate(TextUtil.htmlToText(rs.getString("description")), DESCRIPTION_MAX_CHARS),
                    items.getOrDefault(id, List.of())));
        });
        return ids.stream().map(byId::get).filter(c -> c != null).toList();
    }

    private static Double ratingOrNull(ResultSet rs) throws SQLException {
        BigDecimal v = rs.getBigDecimal("rating");
        return v == null ? null : v.doubleValue();
    }

    /** Tuỳ chọn + biến thể đang bán của sản phẩm (chỉ đọc `product_options`, `product_option_values`, `product_variants`). */
    @Override
    public ProductVariants variants(long productId) {
        MapSqlParameterSource params = new MapSqlParameterSource("id", productId);
        Map<String, List<String>> options = new LinkedHashMap<>();
        jdbc.query("""
                SELECT o.name, v.value FROM product_options o
                JOIN product_option_values v ON v.option_id = o.id
                WHERE o.product_id = :id ORDER BY o.position, v.position, v.id
                """, params, rs -> {
            options.computeIfAbsent(rs.getString("name"), k -> new ArrayList<>()).add(rs.getString("value"));
        });
        if (options.isEmpty()) {
            return new ProductVariants(List.of(), List.of());
        }
        List<VariantStock> stocks = jdbc.query("""
                SELECT v1.value AS o1, v2.value AS o2, pv.stock_quantity - pv.reserved_quantity AS available
                FROM product_variants pv
                LEFT JOIN product_option_values v1 ON v1.id = pv.option1_value_id
                LEFT JOIN product_option_values v2 ON v2.id = pv.option2_value_id
                WHERE pv.product_id = :id AND pv.is_active
                ORDER BY pv.position, pv.id
                """, params, (rs, i) -> {
            String o1 = rs.getString("o1");
            String o2 = rs.getString("o2");
            String title = o1 == null ? "Mặc định" : o2 == null ? o1 : o1 + " / " + o2;
            return new VariantStock(title, Math.max(0, rs.getInt("available")));
        });
        return new ProductVariants(options.entrySet().stream()
                .map(e -> new VariantOption(e.getKey(), List.copyOf(e.getValue()))).toList(), stocks);
    }

    private ProductDetail mapProduct(ResultSet rs) throws SQLException {
        ProductCard card = new ProductCard(rs.getLong("id"), rs.getString("slug"), rs.getString("name"),
                rs.getString("brand"), rs.getBigDecimal("sale_price").longValue(),
                rs.getBigDecimal("original_price").longValue(), rs.getString("category_name"),
                rs.getString("category_slug"), rs.getString("category_path"), rs.getInt("available"),
                rs.getString("image_url"), rs.getString("short_description"), ratingOrNull(rs),
                rs.getInt("review_count"), rs.getLong("sold_quantity"));
        return new ProductDetail(card, parseSpecs(rs.getString("specs")),
                TextUtil.truncate(TextUtil.htmlToText(rs.getString("description")), DESCRIPTION_MAX_CHARS));
    }

    private List<Spec> parseSpecs(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, SPECS);
        } catch (Exception e) {
            log.warn("Không đọc được specs: {}", e.getMessage());
            return List.of();
        }
    }

    /** `(col LIKE :cp0 OR col LIKE :cp1 ...)` — giá trị là tiền tố path + '%'. Path chỉ gồm số và '/'. */
    private static void appendPathFilter(StringBuilder where, MapSqlParameterSource params, String column,
                                         List<String> prefixes, String name, boolean negate) {
        if (prefixes == null || prefixes.isEmpty()) {
            return;
        }
        List<String> parts = new ArrayList<>();
        for (int i = 0; i < prefixes.size(); i++) {
            parts.add(column + " LIKE :" + name + i);
            params.addValue(name + i, prefixes.get(i) + "%");
        }
        where.append(negate ? " AND NOT (" : " AND (").append(String.join(" OR ", parts)).append(")");
    }
}
