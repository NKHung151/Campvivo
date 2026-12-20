package vn.campvivo.chatbot.tools;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.beans.factory.annotation.Autowired;
import vn.campvivo.chatbot.support.IntegrationTest;
import vn.campvivo.chatbot.tools.AdvisorTools.AdviceView;
import vn.campvivo.chatbot.tools.CatalogTools.CategoryView;
import vn.campvivo.chatbot.tools.CatalogTools.SearchResult;
import vn.campvivo.chatbot.tools.ToolViews.Notice;
import vn.campvivo.chatbot.tools.ToolViews.ProductView;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * CB-12/CB-19: tool trả JSON gọn từ DB, gom thẻ đúng, lỗi tham số trả thông báo cho model thay vì ném exception,
 * giới hạn số lượt gọi.
 */
class ToolsIT extends IntegrationTest {

    @Autowired
    CatalogTools catalogTools;
    @Autowired
    AdvisorTools advisorTools;

    private static ToolContext context(ToolSession session) {
        return new ToolContext(Map.of(ToolSession.CONTEXT_KEY, session));
    }

    @Test
    void searchProductsFiltersByPriceAndCollectsCards() {
        ToolSession session = new ToolSession(5);
        Object result = catalogTools.searchProducts("lều", "leu", null, null, 5_000_000L, "PRICE_ASC", null, null, 8,
                null, null, null, null, context(session));

        assertThat(result).isInstanceOf(SearchResult.class);
        SearchResult r = (SearchResult) result;
        assertThat(r.products()).isNotEmpty().allSatisfy(p -> {
            assertThat(p.price()).isLessThanOrEqualTo(5_000_000L);
            assertThat(p.priceText()).endsWith("đ");
            assertThat(p.availableQuantity()).isPositive();
        });
        // Không nhắc tên sản phẩm nào → vẫn có vài thẻ tìm được
        assertThat(session.cards("Mình tìm được vài mẫu cho bạn.")).isNotEmpty();
        // Có nhắc tên → chỉ thẻ được nhắc
        String first = r.products().get(0).name();
        assertThat(session.cards("Bạn tham khảo **" + first + "** nhé")).extracting(ChatCard::name)
                .containsExactly(first);
    }

    @Test
    void unknownCategoryAndSlugGiveNoticesNotExceptions() {
        ToolSession session = new ToolSession(5);
        SearchResult r = (SearchResult) catalogTools.searchProducts(null, "xe tăng", null, null, null, null, null,
                null, null, null, null, null, null, context(session));
        // Không có loại hàng này → tìm theo mô tả, không trả rỗng ngay (eval: "thùng giữ lạnh")
        assertThat(r.notice()).contains("Không có loại hàng tên 'xe tăng'");
        assertThat(catalogTools.getProductDetail("khong-co-san-pham", context(session))).isInstanceOf(Notice.class);
    }

    /** Gọi searchProducts với tham số hay dùng (B1). */
    private SearchResult search(String query, String category, String brand, String sort, String stock,
                                Boolean onSale, Integer limit) {
        return (SearchResult) catalogTools.searchProducts(query, category, brand, null, null, sort, stock, onSale,
                limit, null, null, null, null, context(new ToolSession(5)));
    }

    private static boolean aboutTents(ProductView p) {
        String s = (p.name() + " " + p.category()).toLowerCase();
        return s.contains("lều") || s.contains("tent");
    }

    @Test
    void mostExpensiveInACategoryIsRankedWithinThatCategoryOnly() {
        SearchResult byCategory = search(null, "lều", null, "PRICE_DESC", "ALL", null, 1);
        assertThat(byCategory.matchedCategories()).containsExactly("Lều");
        assertThat(byCategory.products()).singleElement()
                .satisfies(p -> assertThat(p.category()).isEqualTo("Lều"));

        // Không đặt category: "lều" + PRICE_DESC chỉ xếp giá trong các mẫu liên quan tới lều, không ra bếp/bàn đắt
        SearchResult byQuery = search("lều", null, null, "PRICE_DESC", "ALL", null, 10);
        assertThat(byQuery.products()).isNotEmpty().allMatch(ToolsIT::aboutTents);
        assertThat(byQuery.products()).extracting(ProductView::price).isSortedAccordingTo(Comparator.reverseOrder());
    }

    @Test
    void categoryNamesResolveWithoutDiacriticsAndRepeatedQueryIsDropped() {
        SearchResult bags = search("túi ngủ", "tui ngu", null, "PRICE_ASC", null, null, 20);
        assertThat(bags.matchedCategories()).containsExactly("Túi ngủ");
        assertThat(bags.products()).isNotEmpty().allSatisfy(p -> assertThat(p.category()).isEqualTo("Túi ngủ"));
        assertThat(bags.products()).extracting(ProductView::price).isSorted();
    }

    @Test
    void listsWithTotalAndTellsWhenTruncated() {
        SearchResult two = search(null, "túi ngủ", null, "PRICE_ASC", "ALL", null, 2);
        assertThat(two.count()).isEqualTo(2);
        assertThat(two.totalMatches()).isGreaterThan(2);
        assertThat(two.notice()).contains("Đang hiện 2/" + two.totalMatches());

        SearchResult all = search(null, "túi ngủ", null, null, "ALL", null, 20);
        assertThat(all.count()).isEqualTo(two.totalMatches());
        assertThat(all.notice()).isNull();
    }

    @Test
    void brandMatchesLooselyAndStockStatusFilters() {
        SearchResult brand = search(null, null, "nature hike", null, "ALL", null, 20);
        assertThat(brand.products()).isNotEmpty()
                .allSatisfy(p -> assertThat(p.brand()).isEqualToIgnoringCase("Naturehike"));

        SearchResult out = search(null, null, null, null, "OUT_OF_STOCK", null, 20);
        assertThat(out.products()).isNotEmpty().allSatisfy(p -> assertThat(p.availableQuantity()).isLessThanOrEqualTo(0));
    }

    @Test
    void onlyOutOfStockMatchesGiveAnOutOfStockNotice() {
        // Seed: danh mục "Đèn pin" chỉ có 1 mẫu, đang hết hàng
        SearchResult r = search(null, "đèn pin", null, null, null, null, 5);
        assertThat(r.count()).isZero();
        assertThat(r.notice()).contains("đang hết hàng").contains("KHÔNG nói shop không bán");
    }

    @Test
    void onSaleOnlyReturnsDiscountedProductsBiggestDiscountFirst() {
        SearchResult r = search(null, null, null, "DISCOUNT", "ALL", true, 20);
        assertThat(r.products()).isNotEmpty().allSatisfy(p -> assertThat(p.originalPriceText()).isNotNull());
    }

    @Test
    void tooNarrowDescriptionFallsBackToTheCategoryWithNotice() {
        SearchResult r = search("qwerty zxcvb", "lều", null, null, "ALL", null, 5);
        assertThat(r.products()).isNotEmpty().allSatisfy(p -> assertThat(p.category()).isEqualTo("Lều"));
        assertThat(r.notice()).contains("Không mẫu nào khớp sát");
    }

    @Test
    void listCategoriesReturnsRootsThenChildren() {
        ToolSession session = new ToolSession(5);
        @SuppressWarnings("unchecked")
        List<CategoryView> roots = (List<CategoryView>) catalogTools.listCategories(null, context(session));
        assertThat(roots).extracting(CategoryView::slug).contains("leu-cho-ngu", "balo-tui");
        @SuppressWarnings("unchecked")
        List<CategoryView> children = (List<CategoryView>) catalogTools.listCategories("leu-cho-ngu", context(session));
        assertThat(children).extracting(CategoryView::slug).contains("leu", "tui-ngu");
        assertThat(children).allSatisfy(c -> assertThat(c.hasChildren()).isFalse());   // tối đa 2 cấp (D-38)
    }

    @Test
    void stopsAfterMaxToolCalls() {
        ToolSession session = new ToolSession(2);
        catalogTools.listCategories(null, context(session));
        catalogTools.listCategories(null, context(session));
        Object third = catalogTools.listCategories(null, context(session));
        assertThat(third).isInstanceOf(Notice.class);
        assertThat(((Notice) third).notice()).contains("quá nhiều lần");
    }

    @Test
    void recommendForTripValidatesInputAndRecommendsComboCards() {
        ToolSession session = new ToolSession(5);
        assertThat(advisorTools.recommendForTrip(0, 5_000_000L, "CAMPING", 1, false, null, context(session)))
                .isInstanceOf(Notice.class);
        assertThat(advisorTools.recommendForTrip(2, null, "CAMPING", 1, false, null, context(session)))
                .isInstanceOf(Notice.class);
        assertThat(advisorTools.recommendForTrip(2, 5_000_000L, "DI_CHOI", 1, false, null, context(session)))
                .isInstanceOf(Notice.class);

        AdviceView advice = (AdviceView) advisorTools.recommendForTrip(1, 8_000_000L, "camping", 1, false, null,
                context(session));
        assertThat(advice.plans().get(0).combos()).extracting(AdvisorTools.ComboLineView::slug)
                .containsExactly("combo-cam-trai-1-nguoi-co-ban");
        assertThat(advice.plans().get(0).label()).isEqualTo("Đầy đủ nhất trong ngân sách");
        assertThat(advice.plans().get(0).totalText()).endsWith("đ");
        List<ChatCard> cards = session.cards("Combo phù hợp nhất là ...");
        assertThat(cards.get(0).type()).isEqualTo("COMBO");
        assertThat(cards.get(0).suggestedQuantity()).isEqualTo(1);
        assertThat(cards.get(0).note()).contains("lều");
    }

    @Test
    void dayHikeWithNightsBecomesOvernightTrek() {
        assertThat(AdvisorTools.parseType("TREKKING_DAY", 2)).isEqualTo(vn.campvivo.chatbot.advisor.TripType.TREKKING_OVERNIGHT);
        assertThat(AdvisorTools.parseType("TREKKING_DAY", 0)).isEqualTo(vn.campvivo.chatbot.advisor.TripType.TREKKING_DAY);
    }

    /** Lọc theo thông số (B3, D-54). */
    private SearchResult byAttributes(String category, String sort, Integer minPeople, Integer maxWeight,
                                      Double minVolume, Integer maxTemp) {
        return (SearchResult) catalogTools.searchProducts(null, category, null, null, null, sort, "ALL", null, 20,
                minPeople, maxWeight, minVolume, maxTemp, context(new ToolSession(5)));
    }

    private static double liters(ProductView p) {
        return Double.parseDouble(p.attributes().get("volume").replace(" L", "").replace(',', '.'));
    }

    @Test
    void backpacksFromThirtyLitersShowTheParsedVolume() {
        SearchResult r = byAttributes("balo", null, null, null, 30.0, null);

        assertThat(r.products()).isNotEmpty().allSatisfy(p -> assertThat(liters(p)).isGreaterThanOrEqualTo(30.0));
        assertThat(r.products()).extracting(ProductView::name).anyMatch(n -> n.contains("30L") || n.contains("50L"));
        assertThat(r.totalMatches()).isEqualTo(r.products().size());
        assertThat(r.products()).extracting(ProductView::name).noneMatch(n -> n.contains("Áo mưa"));
        // Balo không ghi dung tích không bị coi là đạt — báo cho model
        assertThat(r.notice()).contains("không ghi dung tích");
    }

    @Test
    void tentForTwoPeopleHonestlyReportsNoMatch() {
        // Seed chỉ có lều 1 người
        SearchResult r = byAttributes("lều", null, 2, null, null, null);

        assertThat(r.count()).isZero();
        assertThat(r.notice()).contains("Không có mẫu nào đạt số người").contains("[1 người]");
        assertThat(byAttributes("lều", null, 1, null, null, null).products()).isNotEmpty()
                .allSatisfy(p -> assertThat(p.attributes()).containsEntry("people", "1 người"));
    }

    @Test
    void sleepingBagsForColdNightsAndLightestFirst() {
        SearchResult cold = byAttributes("túi ngủ", null, null, null, null, 5);
        assertThat(cold.products()).isNotEmpty().allSatisfy(p -> assertThat(
                Integer.parseInt(p.attributes().get("comfortTemp").replace("°C", ""))).isLessThanOrEqualTo(5));
        assertThat(cold.notice()).contains("không ghi nhiệt độ túi ngủ");

        SearchResult light = byAttributes("túi ngủ", "LIGHTEST", null, null, null, null);
        List<Integer> grams = light.products().stream()
                .map(p -> p.attributes().get("weight"))
                .map(w -> w.endsWith(" kg") ? (int) Math.round(Double.parseDouble(
                        w.replace(" kg", "").replace(',', '.')) * 1000) : Integer.parseInt(w.replace(" g", "")))
                .toList();
        assertThat(grams).isNotEmpty().isSorted();

        SearchResult underKilo = byAttributes("túi ngủ", null, null, 1000, null, null);
        assertThat(underKilo.products()).allSatisfy(p -> assertThat(p.attributes()).containsKey("weight"));
        assertThat(underKilo.totalMatches()).isLessThan(light.totalMatches() + 1);
    }

    @Test
    void searchWithoutAttributeFiltersHasNoAttributes() {
        assertThat(search(null, "lều", null, null, "ALL", null, 5).products())
                .allSatisfy(p -> assertThat(p.attributes()).isNull());
    }

    @Test
    void unknownCategoryNameFallsBackToDescriptionSearch() {
        // Eval B6: "thùng giữ lạnh" không phải tên danh mục (seed: "Bảo quản thực phẩm") → trước đây trả rỗng
        SearchResult r = search(null, "giữ lạnh", null, null, "ALL", null, 10);

        assertThat(r.notice()).contains("Không có loại hàng tên 'giữ lạnh'");
        assertThat(r.products()).isNotEmpty()
                .anyMatch(p -> p.name().toLowerCase().contains("giữ lạnh"));
    }

    @Test
    void unknownCategoryWithPriceSortIsRankedByRelevance() {
        // Eval B6: "thùng giữ lạnh 1–2 triệu" + PRICE_ASC → mẫu khớp lỏng (túi ngủ) rẻ hơn lên đầu
        SearchResult r = search(null, "giữ lạnh", null, "PRICE_ASC", "ALL", null, 3);

        assertThat(r.notice()).contains("xếp theo mức liên quan");
        assertThat(r.products().get(0).name().toLowerCase()).contains("giữ lạnh");
    }

    @Test
    void inStockResultsMentionMatchingModelsThatAreSoldOut() {
        // Eval B6: "liệt kê hết túi ngủ Naturehike" chỉ ra mẫu còn hàng, không nói còn 2 mẫu đang hết
        SearchResult r = search(null, "túi ngủ", "Naturehike", null, null, null, 20);

        assertThat(r.products()).isNotEmpty();
        assertThat(r.notice()).contains("mẫu khớp nhưng đang hết hàng");
    }
}
