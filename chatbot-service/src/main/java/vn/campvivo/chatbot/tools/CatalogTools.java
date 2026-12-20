package vn.campvivo.chatbot.tools;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;
import vn.campvivo.chatbot.catalog.CatalogModels.CategoryNode;
import vn.campvivo.chatbot.catalog.CatalogModels.ComboDetail;
import vn.campvivo.chatbot.catalog.CatalogModels.ProductDetail;
import vn.campvivo.chatbot.catalog.CatalogModels.ProductFilter;
import vn.campvivo.chatbot.catalog.CatalogModels.ProductPage;
import vn.campvivo.chatbot.catalog.CatalogModels.ProductSort;
import vn.campvivo.chatbot.catalog.CatalogModels.ProductStats;
import vn.campvivo.chatbot.catalog.CatalogModels.StockStatus;
import vn.campvivo.chatbot.catalog.CatalogReadPort;
import vn.campvivo.chatbot.catalog.CategoryResolver;
import vn.campvivo.chatbot.catalog.CategoryResolver.Resolution;
import vn.campvivo.chatbot.common.util.TextUtil;
import vn.campvivo.chatbot.embedding.QueryEmbedder;
import vn.campvivo.chatbot.tools.ToolViews.ComboView;
import vn.campvivo.chatbot.tools.ToolViews.Notice;
import vn.campvivo.chatbot.tools.ToolViews.ProductDetailView;
import vn.campvivo.chatbot.tools.ToolViews.ProductView;
import vn.campvivo.chatbot.tools.ToolViews.StatsView;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Tool tra cứu sản phẩm/combo trong DB cho model (FR-28). Model chỉ truyền tham số; query cố định ở
 * {@link CatalogReadPort} — không có SQL do model viết. Giá, tồn kho luôn lấy từ DB tại thời điểm hỏi.
 */
@Component
public class CatalogTools {

    private static final Logger log = LoggerFactory.getLogger(CatalogTools.class);

    private static final int MAX_LIMIT = 20;
    private static final int DEFAULT_LIMIT = 5;
    /** Số combo quét khi lọc theo thành phần. */
    private static final int COMBO_SCAN = 50;
    /** Số ứng viên tối đa đem đọc thông số khi lọc theo thông số (cả catalog ~400 sản phẩm). */
    private static final int ATTRIBUTE_SCAN = 500;

    private final CatalogReadPort catalog;
    private final QueryEmbedder embedder;
    private final CategoryResolver categories;

    public CatalogTools(CatalogReadPort catalog, QueryEmbedder embedder, CategoryResolver categories) {
        this.catalog = catalog;
        this.embedder = embedder;
        this.categories = categories;
    }

    /** `matchedCategories`: tên các danh mục đã lọc theo (để model nói đúng phạm vi). */
    public record SearchResult(int count, int totalMatches, List<String> matchedCategories,
                               List<ProductView> products, String notice) {}

    public record CategoryView(String slug, String name, boolean hasChildren) {}

    public record ComboSearchResult(int count, List<ComboView> combos, String notice) {}

    /** `confident` = false: tên khách nói không khớp hết các từ, model nên xác nhận lại với khách. */
    public record ResolvedName(String input, String slug, String name, boolean confident) {}

    public record CompareResult(List<ProductDetailView> products, List<ResolvedName> resolvedAs,
                                List<String> notFound, String notice) {}

    /** Kết quả đổi tên loại hàng: `paths` null = không lọc danh mục; `notice` khác null = không nhận ra. */
    private record CategoryFilter(List<String> paths, List<String> names, String notice, Resolution resolution) {}

    @Tool(name = "searchProducts", description = """
            Tìm sản phẩm đang bán trong cửa hàng Campvivo theo loại hàng, nhu cầu, tầm giá, thương hiệu. \
            Dùng khi khách hỏi "có ... không", "trong tầm X tiền mua được gì", "gợi ý lều/túi ngủ...", \
            "lều đắt nhất / rẻ nhất / mới nhất", "liệt kê túi ngủ Naturehike", "mẫu nào đang hết", "đang giảm giá gì". \
            Câu so sánh nhất: đặt category + sort + limit nhỏ, KHÔNG suy ra từ kết quả RELEVANCE. Giá là VND, là giá \
            bán hiện tại (đã trừ khuyến mãi). totalMatches = tổng số mẫu khớp. Lọc theo thông số (số người, trọng             lượng, dung tích, nhiệt độ túi ngủ) dùng các tham số min/max riêng, kết quả có attributes đã đọc.""")
    public Object searchProducts(
            @ToolParam(description = "Mô tả món cần tìm bằng tiếng Việt, vd. 'lều chống mưa', 'túi ngủ siêu nhẹ'. KHÔNG đưa từ so sánh (đắt nhất, rẻ nhất, mới nhất) vào đây. Bỏ trống nếu chỉ lọc theo loại hàng/giá/hãng.", required = false) String query,
            @ToolParam(description = "Loại hàng bằng tên tiếng Việt, vd. 'lều', 'túi ngủ', 'balo' (hoặc slug từ listCategories). Nên dùng khi khách nói rõ loại hàng; dùng đúng từ khách nói (khách nói 'đèn trại' thì category = 'đèn trại'), KHÔNG đổi sang loại khác.", required = false) String category,
            @ToolParam(description = "Thương hiệu, vd. 'Naturehike', 'Coleman' (viết sai hoa thường/khoảng trắng vẫn được)", required = false) String brand,
            @ToolParam(description = "Giá thấp nhất (VND)", required = false) Long minPrice,
            @ToolParam(description = "Giá cao nhất (VND)", required = false) Long maxPrice,
            @ToolParam(description = "Sắp xếp: RELEVANCE (mặc định), PRICE_ASC (rẻ nhất trước), PRICE_DESC (đắt nhất trước), NEWEST (mới nhất), DISCOUNT (giảm giá nhiều nhất), RATING (đánh giá cao nhất), BEST_SELLING (bán chạy nhất), LIGHTEST (nhẹ nhất)", required = false) String sort,
            @ToolParam(description = "IN_STOCK (mặc định, chỉ hàng còn), ALL (cả hàng hết), OUT_OF_STOCK (chỉ hàng đang hết)", required = false) String stockStatus,
            @ToolParam(description = "true = chỉ sản phẩm đang giảm giá", required = false) Boolean onSaleOnly,
            @ToolParam(description = "Số kết quả 1-20, mặc định 5; khách muốn liệt kê hết thì dùng 20", required = false) Integer limit,
            @ToolParam(description = "Sức chứa tối thiểu (số người), vd. lều cho 2 người → 2", required = false) Integer minPeople,
            @ToolParam(description = "Trọng lượng tối đa (gram), vd. 'dưới 1,5kg' → 1500", required = false) Integer maxWeightGrams,
            @ToolParam(description = "Dung tích tối thiểu (lít), vd. 'balo từ 30L' → 30, 'bình 500ml' → 0.5", required = false) Double minVolumeLiters,
            @ToolParam(description = "Túi ngủ chịu được nhiệt độ này (°C): nhiệt độ thoải mái của túi ≤ giá trị, vd. 'đi núi 5 độ' → 5", required = false) Integer maxComfortTempC,
            ToolContext toolContext) {
        ToolSession session = ToolSession.from(toolContext);
        if (!session.tryCall()) {
            return ToolViews.tooManyCalls();
        }
        String text = blankToNull(query);
        CategoryFilter cf = categoryFilter(category);
        List<String> notices = new ArrayList<>();
        boolean categoryAsText = cf.notice() != null;
        if (categoryAsText) {
            // Tên loại hàng không có trong danh mục (vd. "thùng giữ lạnh" — danh mục là "Bảo quản thực phẩm") → tìm
            // theo mô tả thay vì trả rỗng (model dễ hiểu nhầm thành shop không bán)
            text = text == null ? category.trim() : text + " " + category.trim();
            cf = new CategoryFilter(null, List.of(), null, null);
            notices.add("Không có loại hàng tên '" + category.trim() + "' nên đã tìm theo mô tả.");
        }
        List<String> paths = cf.paths();
        List<String> matched = cf.names();
        if (cf.resolution() != null && CategoryResolver.onlyRepeatsCategory(text, cf.resolution())) {
            text = null;
        }
        StockStatus stock = parseStock(stockStatus);
        int n = limit == null ? DEFAULT_LIMIT : Math.max(1, Math.min(MAX_LIMIT, limit));
        ProductSort productSort = parseSort(sort);
        if (categoryAsText && (productSort == ProductSort.PRICE_ASC || productSort == ProductSort.PRICE_DESC
                    || productSort == ProductSort.NEWEST)) {
            // Đang tìm theo mô tả (tên loại hàng không có): xếp theo giá thì các mẫu khớp lỏng (vd. túi ngủ cho
            // "thùng giữ lạnh") lên đầu → xếp theo mức liên quan, khoảng giá vẫn lọc (eval B6)
            productSort = ProductSort.RELEVANCE;
            notices.add("Kết quả xếp theo mức liên quan với mô tả; chỉ giới thiệu các mẫu đúng loại khách hỏi.");
        }
        AttributeFilter attrs = new AttributeFilter(positive(minPeople), positive(maxWeightGrams),
                minVolumeLiters == null || minVolumeLiters <= 0 ? null : minVolumeLiters, maxComfortTempC,
                productSort == ProductSort.LIGHTEST);
        ProductFilter filter = new ProductFilter(text, embedder.embedOrNull(text), paths, null, blankToNull(brand),
                minPrice, maxPrice, stock, Boolean.TRUE.equals(onSaleOnly), productSort, n);
        AttributeFilter.Result result = search(filter, attrs);
        ProductPage page = result.page();

        if (page.items().isEmpty() && text != null && paths != null) {
            // Mô tả quá hẹp trong loại hàng đã chọn → trả các mẫu của loại hàng đó, nói rõ là không khớp sát
            AttributeFilter.Result relaxed = search(filter.withoutText(), attrs);
            if (!relaxed.page().items().isEmpty()) {
                filter = filter.withoutText();
                result = relaxed;
                page = relaxed.page();
                notices.add("Không mẫu nào khớp sát mô tả '" + text + "'; đây là các mẫu thuộc "
                        + String.join(", ", matched) + ". Nói rõ điều này với khách.");
            }
        }
        if (attrs.active() && result.unknown() > 0) {
            notices.add(result.unknown() + " mẫu khác trong nhóm không ghi " + attrs.names()
                    + " nên không xét được — nói với khách nếu không có mẫu phù hợp.");
        }
        if (page.items().isEmpty()) {
            int outOfStock = stock == StockStatus.IN_STOCK
                    ? search(filter.withStock(StockStatus.OUT_OF_STOCK), attrs).page().total() : 0;
            notices.add(outOfStock > 0
                    ? "Có " + outOfStock + " mẫu phù hợp nhưng đang hết hàng: nói với khách là tạm hết hàng (KHÔNG "
                    + "nói shop không bán); cần tên mẫu thì gọi lại với stockStatus=OUT_OF_STOCK."
                    : attrs.active()
                    ? "Không có mẫu nào đạt " + attrs.names() + " yêu cầu"
                    + (result.available() == null ? "" : " (" + result.available() + ")")
                    + ": nói thật với khách, chỉ nhắc các giá trị shop có ở trên, KHÔNG tự nêu cỡ / loại khác."
                    : "Không có sản phẩm phù hợp với điều kiện này.");
        } else {
            ProductDetail top = page.items().get(0);
            // Hỏi "tốt nhất / bán chạy nhất" mà chưa có dữ liệu: CHỈ một thông báo, không kèm thông báo khác (eval B6:
            // kèm "N mẫu đang hết hàng" thì model ghép nhầm thành "mẫu bán chạy nhất đang hết hàng")
            if (filter.sort() == ProductSort.RATING && top.card().rating() == null) {
                notices.add("Chưa mẫu nào trong nhóm này có đánh giá. Trả lời khách: chưa có đánh giá để biết mẫu nào "
                        + "tốt nhất (KHÔNG nói hết hàng, KHÔNG chọn mẫu nào là tốt nhất); có thể giới thiệu vài mẫu "
                        + "trong danh sách.");
            } else if (filter.sort() == ProductSort.BEST_SELLING && top.card().soldQuantity() == 0) {
                notices.add("Chưa mẫu nào trong nhóm này có đơn bán. Trả lời khách: chưa có số liệu bán để biết mẫu "
                        + "nào bán chạy (KHÔNG nói hết hàng, KHÔNG chọn mẫu nào là bán chạy nhất); có thể giới thiệu "
                        + "vài mẫu trong danh sách.");
            } else {
                if (stock == StockStatus.IN_STOCK) {
                    int outOfStock = search(filter.withStock(StockStatus.OUT_OF_STOCK), attrs).page().total();
                    if (outOfStock > 0) {
                        notices.add("Ngoài ra có " + outOfStock + " mẫu khớp nhưng đang hết hàng (không liệt kê); "
                                + "khách muốn liệt kê hết thì nói thêm điều này.");
                    }
                }
                if (page.total() > page.items().size()) {
                    notices.add("Đang hiện " + page.items().size() + "/" + page.total() + " mẫu; khách muốn xem thêm "
                            + "thì gọi lại với limit lớn hơn (tối đa " + MAX_LIMIT + ") hoặc lọc thêm.");
                }
            }
        }
        log.debug("searchProducts query={} category={} brand={} price={}..{} sort={} stock={} onSale={} limit={} "
                        + "attrs={} → {}/{} notice={}", query, category, brand, minPrice, maxPrice, sort, stockStatus,
                onSaleOnly, limit, attrs, page.items().size(), page.total(), notices);
        page.items().forEach(p -> session.found(ChatCard.product(p.card(), null, null)));
        AttributeFilter.Result shown = result;
        return new SearchResult(page.items().size(), page.total(), matched,
                page.items().stream().map(p -> attrs.active()
                        ? ProductView.of(p, attrs.shown(shown.attributes().get(p.card().slug())))
                        : ProductView.of(p)).toList(),
                notices.isEmpty() ? null : String.join(" ", notices));
    }

    /** Tìm bằng SQL; có lọc thông số thì lấy hết ứng viên (đã sắp xếp) rồi lọc + cắt `limit` trong Java (D-54). */
    private AttributeFilter.Result search(ProductFilter filter, AttributeFilter attrs) {
        if (!attrs.active()) {
            return new AttributeFilter.Result(catalog.searchProductPage(filter), 0, Map.of());
        }
        return attrs.apply(catalog.searchProducts(filter.withLimit(ATTRIBUTE_SCAN)), filter.limit());
    }

    private static Integer positive(Integer v) {
        return v == null || v <= 0 ? null : v;
    }

    @Tool(name = "productStats", description = """
            Thống kê một nhóm sản phẩm: có bao nhiêu mẫu (bao nhiêu còn hàng, bao nhiêu đang giảm giá), giá thấp nhất / \
            cao nhất / trung bình, các thương hiệu, mẫu rẻ nhất và đắt nhất. Dùng khi khách hỏi "shop có bao nhiêu mẫu \
            lều", "túi ngủ giá từ bao nhiêu đến bao nhiêu", "giá trung bình", "shop bán những hãng nào". Số liệu đã tính \
            sẵn — KHÔNG tự đếm hay tính lại.""")
    public Object productStats(
            @ToolParam(description = "Loại hàng bằng tên tiếng Việt, vd. 'lều', 'túi ngủ'; bỏ trống = cả cửa hàng", required = false) String category,
            @ToolParam(description = "Thương hiệu, vd. 'Naturehike'", required = false) String brand,
            @ToolParam(description = "Giá thấp nhất (VND)", required = false) Long minPrice,
            @ToolParam(description = "Giá cao nhất (VND)", required = false) Long maxPrice,
            ToolContext toolContext) {
        ToolSession session = ToolSession.from(toolContext);
        if (!session.tryCall()) {
            return ToolViews.tooManyCalls();
        }
        CategoryFilter cf = categoryFilter(category);
        if (cf.notice() != null) {
            return new Notice(cf.notice());
        }
        // Đếm cả hàng đang hết (khách hỏi shop có bao nhiêu mẫu); số còn hàng nằm ở inStockModels
        ProductFilter filter = new ProductFilter(null, null, cf.paths(), null, blankToNull(brand), minPrice, maxPrice,
                StockStatus.ALL, false, ProductSort.PRICE_ASC, 1);
        ProductStats stats = catalog.productStats(filter);
        if (stats.total() == 0) {
            return new Notice("Không có sản phẩm nào khớp điều kiện này.");
        }
        ProductView cheapest = first(catalog.searchProducts(filter), session);
        ProductView priciest = first(catalog.searchProducts(new ProductFilter(null, null, cf.paths(), null,
                blankToNull(brand), minPrice, maxPrice, StockStatus.ALL, false, ProductSort.PRICE_DESC, 1)), session);
        return new StatsView(cf.names(), blankToNull(brand), stats.total(), stats.inStock(), stats.onSale(),
                money(stats.minPrice()), money(stats.maxPrice()), money(stats.avgPrice()), stats.brands(), cheapest,
                priciest, stats.inStock() < stats.total()
                        ? (stats.total() - stats.inStock()) + " mẫu đang hết hàng (vẫn tính trong tổng)." : null);
    }

    @Tool(name = "getProductDetail", description = "Xem chi tiết một sản phẩm (thông số, mô tả, giá, đánh giá, số lượng còn, các màu/size và số còn của từng loại) theo slug lấy từ searchProducts. Dùng khi khách hỏi \"còn màu khác không\", \"size M còn không\".")
    public Object getProductDetail(@ToolParam(description = "slug sản phẩm") String slug, ToolContext toolContext) {
        ToolSession session = ToolSession.from(toolContext);
        if (!session.tryCall()) {
            return ToolViews.tooManyCalls();
        }
        return catalog.findProduct(slug == null ? "" : slug.trim())
                .<Object>map(p -> {
                    session.recommend(ChatCard.product(p.card(), null, null));
                    return ProductDetailView.of(p, catalog.variants(p.card().id()));
                })
                .orElse(new Notice("Không tìm thấy sản phẩm '" + slug + "' hoặc sản phẩm đã ngừng bán."));
    }

    @Tool(name = "compareProducts", description = """
            So sánh 2-4 sản phẩm (giá, thông số, đánh giá). Truyền tên sản phẩm như khách nói (vd. 'lều Coleman \
            Instant', 'túi ngủ Northpeak') hoặc slug — không cần tìm slug trước. Xem resolvedAs để biết mỗi tên đã khớp \
            sản phẩm nào; confident = false thì xác nhận lại với khách.""")
    public Object compareProducts(@ToolParam(description = "Danh sách 2-4 tên hoặc slug sản phẩm") List<String> products,
                                  ToolContext toolContext) {
        ToolSession session = ToolSession.from(toolContext);
        if (!session.tryCall()) {
            return ToolViews.tooManyCalls();
        }
        List<String> wanted = products == null ? List.of() : products.stream().filter(x -> x != null && !x.isBlank())
                .map(String::trim).distinct().limit(4).toList();
        if (wanted.size() < 2) {
            return new Notice("Cần ít nhất 2 sản phẩm để so sánh.");
        }
        Map<String, ProductDetail> picked = new LinkedHashMap<>();
        List<ResolvedName> resolved = new ArrayList<>();
        List<String> notFound = new ArrayList<>();
        for (String input : wanted) {
            Optional<ResolvedPick> pick = resolveProduct(input);
            if (pick.isEmpty()) {
                notFound.add(input);
                continue;
            }
            ProductDetail p = pick.get().product();
            resolved.add(new ResolvedName(input, p.card().slug(), p.card().name(), pick.get().confident()));
            picked.putIfAbsent(p.card().slug(), p);
        }
        picked.values().forEach(p -> session.recommend(ChatCard.product(p.card(), null, null)));
        String notice = picked.size() < resolved.size()
                ? "Có 2 tên khớp cùng một sản phẩm — hỏi lại khách muốn so sánh mẫu nào." : null;
        return new CompareResult(picked.values().stream().map(ProductDetailView::of).toList(), resolved, notFound,
                notice);
    }

    private record ResolvedPick(ProductDetail product, boolean confident) {}

    /** slug đúng → sản phẩm đó; không thì tìm theo tên, ưu tiên mẫu có đủ các từ khách nói. */
    private Optional<ResolvedPick> resolveProduct(String input) {
        Optional<ProductDetail> bySlug = catalog.findProduct(input);
        if (bySlug.isPresent()) {
            return Optional.of(new ResolvedPick(bySlug.get(), true));
        }
        List<ProductDetail> found = catalog.searchProducts(new ProductFilter(input, embedder.embedOrNull(input), null,
                null, null, null, null, StockStatus.ALL, false, ProductSort.RELEVANCE, 5));
        if (found.isEmpty()) {
            return Optional.empty();
        }
        return found.stream()
                .filter(p -> TextUtil.containsAllWords(p.card().name() + " " + p.card().brand(), input))
                .findFirst()
                .map(p -> new ResolvedPick(p, true))
                .or(() -> Optional.of(new ResolvedPick(found.get(0), false)));
    }

    @Tool(name = "listCategories", description = """
            Liệt kê danh mục sản phẩm. Không truyền parentSlug → 9 nhóm lớn; truyền slug → các loại hàng trong nhóm đó. \
            Chỉ dùng khi khách hỏi shop bán những loại hàng gì (tìm theo loại hàng thì dùng category của searchProducts).""")
    public Object listCategories(@ToolParam(description = "slug danh mục cha", required = false) String parentSlug,
                                 ToolContext toolContext) {
        ToolSession session = ToolSession.from(toolContext);
        if (!session.tryCall()) {
            return ToolViews.tooManyCalls();
        }
        List<CategoryNode> all = catalog.categories();
        Long parentId = null;
        if (parentSlug != null && !parentSlug.isBlank()) {
            Optional<CategoryNode> parent = all.stream().filter(c -> c.slug().equals(parentSlug.trim())).findFirst();
            if (parent.isEmpty()) {
                return new Notice("Không có danh mục '" + parentSlug + "'.");
            }
            parentId = parent.get().id();
        }
        Long pid = parentId;
        return all.stream()
                .filter(c -> pid == null ? c.parentId() == null : pid.equals(c.parentId()))
                .map(c -> new CategoryView(c.slug(), c.name(),
                        all.stream().anyMatch(x -> Long.valueOf(c.id()).equals(x.parentId()))))
                .toList();
    }

    @Tool(name = "searchCombos", description = """
            Tìm combo (bộ sản phẩm bán theo bộ, giá ưu đãi) đang bán. Dùng khi khách hỏi về combo/bộ đồ, "combo nào có \
            lều Coleman", "combo rẻ hơn mua lẻ bao nhiêu" (savings đã tính sẵn).""")
    public Object searchCombos(
            @ToolParam(description = "Mô tả combo cần tìm, vd. 'combo cắm trại'", required = false) String query,
            @ToolParam(description = "Giá combo cao nhất (VND)", required = false) Long maxPrice,
            @ToolParam(description = "Combo phải chứa sản phẩm này: tên / thương hiệu, vd. 'lều Coleman', 'bếp'", required = false) String containsProduct,
            ToolContext toolContext) {
        ToolSession session = ToolSession.from(toolContext);
        if (!session.tryCall()) {
            return ToolViews.tooManyCalls();
        }
        String contains = blankToNull(containsProduct);
        // Có điều kiện thành phần: lấy rộng rồi lọc theo từng thành phần (số combo ít)
        List<ComboDetail> combos = catalog.searchCombos(blankToNull(query), embedder.embedOrNull(query), maxPrice,
                true, contains == null ? DEFAULT_LIMIT : COMBO_SCAN);
        if (contains != null) {
            combos = combos.stream().filter(c -> c.items().stream().anyMatch(i ->
                    TextUtil.containsAllWords(i.productName() + " " + i.categorySlug().replace('-', ' '), contains)))
                    .limit(DEFAULT_LIMIT).toList();
        }
        combos.forEach(c -> session.found(ChatCard.combo(c, null, null)));
        return new ComboSearchResult(combos.size(), combos.stream().map(ComboView::of).toList(),
                combos.isEmpty() ? (contains != null ? "Không có combo còn hàng nào chứa '" + contains + "'."
                        : "Hiện không có combo còn hàng phù hợp.") : null);
    }

    @Tool(name = "getComboDetail", description = "Xem chi tiết một combo (thành phần, số lượng, giá, số bộ còn) theo slug.")
    public Object getComboDetail(@ToolParam(description = "slug combo") String slug, ToolContext toolContext) {
        ToolSession session = ToolSession.from(toolContext);
        if (!session.tryCall()) {
            return ToolViews.tooManyCalls();
        }
        return catalog.findCombo(slug == null ? "" : slug.trim())
                .<Object>map(c -> {
                    session.recommend(ChatCard.combo(c, null, null));
                    return ComboView.of(c);
                })
                .orElse(new Notice("Không tìm thấy combo '" + slug + "' hoặc combo đã ngừng bán."));
    }

    /** Tên loại hàng → đường dẫn danh mục (D-51); không truyền → không lọc. */
    private CategoryFilter categoryFilter(String category) {
        if (category == null || category.isBlank()) {
            return new CategoryFilter(null, List.of(), null, null);
        }
        Resolution r = categories.resolve(category);
        if (!r.found()) {
            return new CategoryFilter(null, List.of(), "Không nhận ra loại hàng '" + category + "'. Loại gần nhất: "
                    + String.join(", ", r.suggestions())
                    + ". Dùng một tên trong số này, hoặc bỏ category và mô tả món trong query.", r);
        }
        return new CategoryFilter(r.paths(), r.names(), null, r);
    }

    private static ProductView first(List<ProductDetail> found, ToolSession session) {
        if (found.isEmpty()) {
            return null;
        }
        session.found(ChatCard.product(found.get(0).card(), null, null));
        return ProductView.of(found.get(0));
    }

    private static String money(Long amount) {
        return amount == null ? null : TextUtil.formatVnd(amount);
    }

    private static StockStatus parseStock(String stock) {
        if (stock == null || stock.isBlank()) {
            return StockStatus.IN_STOCK;
        }
        try {
            return StockStatus.valueOf(stock.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return StockStatus.IN_STOCK;
        }
    }

    private static ProductSort parseSort(String sort) {
        if (sort == null || sort.isBlank()) {
            return ProductSort.RELEVANCE;
        }
        try {
            return ProductSort.valueOf(sort.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return ProductSort.RELEVANCE;
        }
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
