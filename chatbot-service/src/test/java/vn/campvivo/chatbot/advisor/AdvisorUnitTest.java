package vn.campvivo.chatbot.advisor;

import org.junit.jupiter.api.Test;
import vn.campvivo.chatbot.advisor.AdvisorModels.ComboFit;
import vn.campvivo.chatbot.advisor.TripTemplateProperties.QuantityMode;
import vn.campvivo.chatbot.advisor.TripTemplateProperties.Slot;
import vn.campvivo.chatbot.catalog.AttributeParser;
import vn.campvivo.chatbot.catalog.CatalogModels.CategoryNode;
import vn.campvivo.chatbot.catalog.CatalogModels.ComboDetail;
import vn.campvivo.chatbot.catalog.CatalogModels.Spec;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Phần thuần Java của tư vấn: đọc sức chứa lều, số lượng cần theo slot, nhận "đã có ..." không dấu, loại theo tên,
 * nhận đồ mùa đông theo tên.
 */
class AdvisorUnitTest {

    @Test
    void readsTentCapacityFromNameOrSpecs() {
        assertThat(AttributeParser.people("Lều 4 người Naturehike", List.of())).hasValue(4);
        assertThat(AttributeParser.people("Lều cắm trại 2-3 người", List.of())).hasValue(3);
        assertThat(AttributeParser.people("Lều 1 nguoi", List.of())).hasValue(1);
        assertThat(AttributeParser.people("Lều dã ngoại", List.of(new Spec("Sức chứa", "6 người")))).hasValue(6);
        assertThat(AttributeParser.people("Lều dã ngoại", List.of(new Spec("Số người", "2")))).hasValue(2);
        assertThat(AttributeParser.people("Lều dã ngoại", List.of(new Spec("Chất liệu", "Polyester 210T"))))
                .isEmpty();
    }

    @Test
    void computesUnitsNeededPerSlot() {
        assertThat(slot(QuantityMode.PER_PERSON, 1, 4).needFor(3)).isEqualTo(3);
        assertThat(slot(QuantityMode.PER_PERSON, 2, 4).needFor(3)).isEqualTo(6);     // gậy: 2 cây/người
        assertThat(slot(QuantityMode.PER_GROUP, 1, 4).needFor(5)).isEqualTo(2);      // 1 cái / 4 người
        assertThat(slot(QuantityMode.CAPACITY, 1, 4).needFor(5)).isEqualTo(5);
    }

    @Test
    void recognisesOwnedItemsWithoutDiacritics() {
        Slot tent = new Slot("tent", "Lều", List.of("leu"), List.of(), List.of(), List.of(), true,
                QuantityMode.CAPACITY, 1, 4, 30, List.of("lều", "tent"), List.of("lều", "tent"));
        ResolvedSlot resolved = ResolvedSlot.of(tent, Map.of("leu", new CategoryNode(301, 300L, "Lều", "leu", "/300/301/")));
        assertThat(resolved.mentionedIn("nhà mình có LEU rồi")).isTrue();
        assertThat(resolved.mentionedIn("Đã có lều")).isTrue();
        assertThat(resolved.mentionedIn("đã có bếp")).isFalse();
        assertThat(resolved.matches("/300/301/", "Lều 2 người")).isTrue();
        assertThat(resolved.matches("/300/302/", "Lều 2 người")).isFalse();
        // Chống hàng gắn nhầm danh mục: chỉ nhận sản phẩm lẻ có từ khoá trong tên
        assertThat(resolved.acceptsName("Lều 4 người Naturehike")).isTrue();
        assertThat(resolved.acceptsName("LEU cam trai")).isTrue();
        assertThat(resolved.acceptsName("Giày leo núi cổ cao Clorts")).isFalse();
    }

    @Test
    void excludesByNameAndDetectsWinterItemsByName() {
        Slot backpack = new Slot("backpack", "Balo", List.of("balo"), List.of(), List.of("áo mưa", "raincover"),
                List.of(), true, QuantityMode.PER_PERSON, 1, 4, 30, List.of(), List.of());
        ResolvedSlot b = ResolvedSlot.of(backpack, Map.of("balo", new CategoryNode(401, 400L, "Balo", "balo", "/400/401/")));
        assertThat(b.matches("/400/401/", "Balo leo núi 20L Senterlan")).isTrue();
        // "Áo mưa balo" nằm trong danh mục Balo (cả thành phần combo) không được tính là balo
        assertThat(b.matches("/400/401/", "Áo mưa balo 30-50L Ryder Rucksack Raincover")).isFalse();
        assertThat(b.matches("/400/401/", "AO MUA balo")).isFalse();

        Slot bag = new Slot("bag", "Túi ngủ", List.of(), List.of(), List.of(), List.of("mùa đông", "winter"), true,
                QuantityMode.PER_PERSON, 1, 4, 20, List.of(), List.of());
        ResolvedSlot r = ResolvedSlot.of(bag, Map.of());
        assertThat(r.hasWinterKeywords()).isTrue();
        assertThat(r.isWinter("Túi ngủ mùa đông 2 lớp Ryder")).isTrue();
        assertThat(r.isWinter("Tui ngu MUA DONG")).isTrue();
        assertThat(r.isWinter("Túi ngủ mùa hè Naturehike")).isFalse();
    }

    @Test
    void estimatesPeopleFromPerPersonAndCapacitySlots() {
        Slot tent = new Slot("tent", "Lều", List.of(), List.of(), List.of(), List.of(), true, QuantityMode.CAPACITY, 1, 4, 30,
                List.of(), List.of());
        Slot bag = new Slot("bag", "Túi ngủ", List.of(), List.of(), List.of(), List.of(), true, QuantityMode.PER_PERSON, 1, 4,
                20, List.of(), List.of());
        Slot stove = new Slot("stove", "Bếp", List.of(), List.of(), List.of(), List.of(), false, QuantityMode.PER_GROUP, 1, 4,
                10, List.of(), List.of());
        List<ResolvedSlot> slots = List.of(ResolvedSlot.of(tent, Map.of()), ResolvedSlot.of(bag, Map.of()),
                ResolvedSlot.of(stove, Map.of()));
        assertThat(ComboFitAnalyzer.estimatePeople(slots, Map.of("tent", 4, "bag", 2, "stove", 1))).isEqualTo(2);
        assertThat(ComboFitAnalyzer.estimatePeople(slots, Map.of("stove", 1))).isNull();
    }

    private static Slot slot(QuantityMode mode, int amount, int groupSize) {
        return new Slot("k", "Món", List.of(), List.of(), List.of(), List.of(), true, mode, amount, groupSize, 10, List.of(),
                List.of());
    }

    private static ComboFit fit(String slug, long price, int setsInStock, Map<String, Integer> coveredPerSet) {
        ComboDetail combo = new ComboDetail(slug.hashCode(), slug, slug, price, "Lều & Chỗ ngủ", "leu-cho-ngu",
                setsInStock, null, "", List.of());
        return new ComboFit(combo, coveredPerSet, null, false, true);
    }

    @Test
    void usefulSetsAreCappedByStockBudgetAndNeed() {
        ComboFit camp = fit("camp", 5_000_000, 5, Map.of("tent", 1, "bag", 1, "light", 1));
        Map<String, Integer> need3 = Map.of("tent", 3, "bag", 3, "light", 1);
        assertThat(ComboBundle.maxUsefulSets(camp, need3, 100_000_000)).isEqualTo(3);   // theo nhu cầu (3 lều)
        assertThat(ComboBundle.maxUsefulSets(camp, need3, 11_000_000)).isEqualTo(2);    // theo ngân sách
        assertThat(ComboBundle.maxUsefulSets(fit("camp", 5_000_000, 1, Map.of("tent", 1)), need3, 100_000_000))
                .isEqualTo(1);                                                            // theo số bộ còn
        assertThat(ComboBundle.maxUsefulSets(camp, Map.of("stove", 1), 100_000_000)).isZero(); // không phủ gì cần
    }

    @Test
    void candidatesIncludeEverySetCountAndAffordablePairsWithSummedCoverage() {
        ComboFit camp = fit("camp", 5_000_000, 5, Map.of("tent", 1, "bag", 1));
        ComboFit cook = fit("cook", 1_000_000, 5, Map.of("stove", 1, "tent", 1));
        Map<String, Integer> need = Map.of("tent", 2, "bag", 2, "stove", 1);
        Map<String, Boolean> required = Map.of("tent", true, "bag", true, "stove", false);

        List<ComboBundle> all = ComboBundle.candidates(List.of(camp, cook), need, required, 7_000_000);
        assertThat(all).extracting(ComboBundle::key)
                .contains("camp×1", "cook×1", "cook×2", "camp×1+cook×1", "camp×1+cook×2")
                .doesNotContain("camp×2")                    // 10.000.000đ > ngân sách
                .allSatisfy(k -> assertThat(k).doesNotContain("cook×3"));
        assertThat(all).allSatisfy(b -> assertThat(b.price()).isLessThanOrEqualTo(7_000_000L));

        ComboBundle pair = all.stream().filter(b -> b.key().equals("camp×1+cook×2")).findFirst().orElseThrow();
        assertThat(pair.covered()).containsEntry("tent", 3).containsEntry("bag", 1).containsEntry("stove", 2);
        assertThat(pair.price()).isEqualTo(7_000_000L);
        assertThat(ComboBundle.NONE.covered()).isEmpty();
    }
}

