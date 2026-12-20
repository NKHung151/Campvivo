package vn.campvivo.chatbot.advisor;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import vn.campvivo.chatbot.advisor.AdvisorModels.ComboPick;
import vn.campvivo.chatbot.advisor.AdvisorModels.PlanGoal;
import vn.campvivo.chatbot.advisor.AdvisorModels.PlanKind;
import vn.campvivo.chatbot.advisor.AdvisorModels.PlanLine;
import vn.campvivo.chatbot.advisor.AdvisorModels.TripAdvice;
import vn.campvivo.chatbot.advisor.AdvisorModels.TripNeed;
import vn.campvivo.chatbot.advisor.AdvisorModels.TripPlan;
import vn.campvivo.chatbot.support.IntegrationTest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * CB-17/CB-18/B4: tư vấn chuyến đi trên combo + sản phẩm thật của seed backend (V3/V4, cây danh mục 2 cấp V11 — D-38;
 * combo đánh giá lúc hỏi, không lưu trước; nhiều bộ / ghép combo — D-52). Seed chỉ có lều 1 người (Coleman còn hàng,
 * Naturehike hết) và combo "cắm trại 1 người" (lều + túi ngủ + ghế + đèn) nên nhóm đông được lợi khi mua nhiều bộ.
 */
class TripAdvisorServiceIT extends IntegrationTest {

    private static final String CAMPING_COMBO = "combo-cam-trai-1-nguoi-co-ban";

    @Autowired
    TripAdvisorService advisor;

    @Autowired
    TripTemplateCheck templateCheck;

    private TripAdvice advise(int people, long budget, TripType type, boolean winter, List<String> owned) {
        TripAdvice advice = advisor.advise(new TripNeed(people, budget, type, 1, winter, owned));
        advice.plans().forEach(p -> assertInvariants(p, budget));
        return advice;
    }

    /**
     * Bất biến của mọi phương án: tiền cộng đúng (combo × số bộ + món lẻ), không vượt ngân sách khi đã đủ đồ, không đề
     * xuất quá số hàng / số bộ còn, tiết kiệm combo khớp từng combo.
     */
    private static void assertInvariants(TripPlan plan, long budget) {
        long lines = plan.lines().stream().mapToLong(PlanLine::lineTotal).sum();
        assertThat(plan.total()).isEqualTo(plan.comboTotal() + lines);
        assertThat(plan.remaining()).isEqualTo(budget - plan.total());
        if (plan.coversRequired()) {
            assertThat(plan.total()).isLessThanOrEqualTo(budget);
        }
        assertThat(plan.lines()).allSatisfy(l -> {
            assertThat(l.quantity()).isPositive();
            assertThat(l.product().availableQuantity()).isGreaterThanOrEqualTo(l.quantity());
            assertThat(l.lineTotal()).isEqualTo(l.product().price() * l.quantity());
        });
        assertThat(plan.combos()).allSatisfy(c -> {
            assertThat(c.quantity()).isPositive();
            assertThat(c.combo().availableQuantity()).isGreaterThanOrEqualTo(c.quantity());
        });
        assertThat(plan.savingsVsRetail()).isEqualTo(plan.combos().stream().mapToLong(ComboPick::savings).sum());
        assertThat(plan.kind()).isEqualTo(plan.combos().isEmpty() ? PlanKind.PRODUCTS_ONLY
                : PlanKind.COMBO_PLUS_PRODUCTS);
    }

    private static int sets(TripPlan plan, String comboSlug) {
        return plan.combos().stream().filter(c -> c.combo().slug().equals(comboSlug))
                .mapToInt(ComboPick::quantity).sum();
    }

    private static TripPlan goal(TripAdvice advice, PlanGoal goal) {
        return advice.plans().stream().filter(p -> p.goal() == goal).findFirst().orElseThrow();
    }

    @Test
    void soloCampingPicksTheOnePersonComboAndSpendsTheRestOnOptionalItems() {
        TripAdvice advice = advise(1, 8_000_000, TripType.CAMPING, false, List.of());

        TripPlan best = advice.plans().get(0);
        assertThat(best.goal()).isEqualTo(PlanGoal.FULLEST);
        assertThat(sets(best, CAMPING_COMBO)).isEqualTo(1);
        assertThat(best.coversRequired()).isTrue();
        assertThat(best.comboCovers()).contains("Lều", "Túi ngủ", "Đèn");
        assertThat(best.comboPeople()).isEqualTo(1);
        // Combo đã đủ đồ bắt buộc → chỉ mua thêm đồ "nên có"
        assertThat(best.lines()).noneMatch(l -> List.of("tent", "sleeping-bag", "light").contains(l.slotKey()));
    }

    /**
     * Yêu cầu B4: nhóm 3 người — 3 bộ combo (lều + túi ngủ + ghế + đèn mỗi bộ) rẻ hơn 1 bộ + mua lẻ 2 lều, 2 túi ngủ,
     * 2 ghế. Phương án tiết kiệm (chỉ đồ bắt buộc) có tổng đúng bằng ngân sách tối thiểu.
     */
    @Test
    void groupCampingBuysSeveralComboSetsWhenThatIsCheaperThanTopUpItems() {
        TripAdvice advice = advise(3, 30_000_000, TripType.CAMPING, false, List.of());

        TripPlan fullest = goal(advice, PlanGoal.FULLEST);
        assertThat(fullest).isSameAs(advice.plans().get(0));
        assertThat(sets(fullest, CAMPING_COMBO)).isEqualTo(3);
        assertThat(fullest.coversRequired()).isTrue();
        assertThat(fullest.lines()).noneMatch(l -> List.of("tent", "sleeping-bag", "chair").contains(l.slotKey()));
        assertThat(fullest.surplus()).anyMatch(s -> s.startsWith("Đèn: dư"));
        assertThat(fullest.savingsVsRetail()).isPositive();

        TripPlan cheapest = goal(advice, PlanGoal.CHEAPEST);
        assertThat(cheapest.total()).isEqualTo(advice.minimumBudget());
        assertThat(cheapest.total()).isLessThanOrEqualTo(fullest.total());
        // Seed V3 từng có giày gắn nhầm danh mục Túi ngủ — không bao giờ được đề xuất làm túi ngủ
        assertThat(advice.plans()).flatMap(TripPlan::lines).filteredOn(l -> l.slotKey().equals("sleeping-bag"))
                .allSatisfy(l -> assertThat(l.product().name()).containsIgnoringCase("túi ngủ"));
    }

    @Test
    void neverSuggestsMoreSetsThanInStock() {
        long id = jdbc.sql("SELECT id FROM product_combos WHERE slug = ?").param(CAMPING_COMBO).query(Long.class).single();
        int stock = jdbc.sql("SELECT stock_quantity FROM product_combos WHERE id = ?").param(id)
                .query(Integer.class).single();
        jdbc.sql("UPDATE product_combos SET stock_quantity = reserved_quantity + 1 WHERE id = ?").param(id).update();
        try {
            TripAdvice advice = advise(3, 30_000_000, TripType.CAMPING, false, List.of());
            assertThat(advice.plans()).allSatisfy(p -> assertThat(sets(p, CAMPING_COMBO)).isLessThanOrEqualTo(1));
        } finally {
            jdbc.sql("UPDATE product_combos SET stock_quantity = ? WHERE id = ?").params(stock, id).update();
        }
    }

    @Test
    void tooSmallBudgetReportsMinimumNeeded() {
        TripAdvice advice = advise(2, 3_000_000, TripType.CAMPING, false, List.of());

        assertThat(advice.plans()).isNotEmpty().noneMatch(TripPlan::coversRequired);
        assertThat(advice.minimumBudget()).isNotNull().isGreaterThan(3_000_000L);
        assertThat(advice.plans().get(0).missingRequired()).isNotEmpty();
    }

    @Test
    void ownedItemsAreSkipped() {
        TripAdvice advice = advise(3, 30_000_000, TripType.CAMPING, false, List.of("lều", "túi ngủ"));

        assertThat(advice.ignoredBecauseOwned()).containsExactlyInAnyOrder("Lều", "Túi ngủ");
        assertThat(advice.plans()).allSatisfy(p -> assertThat(p.lines())
                .noneMatch(l -> l.slotKey().equals("tent") || l.slotKey().equals("sleeping-bag")));
    }

    @Test
    void dayHikeMatchesTrekkingCombo() {
        TripPlan best = advise(1, 2_000_000, TripType.TREKKING_DAY, false, List.of()).plans().get(0);
        assertThat(sets(best, "combo-leo-nui-trong-ngay")).isEqualTo(1);
        assertThat(best.comboCovers()).contains("Balo", "Gậy leo núi", "Áo mưa / che mưa balo");
        assertThat(best.coversRequired()).isTrue();
    }

    @Test
    void raincoverInBackpackCategoryIsNotCountedAsBackpack() {
        // Mỗi bộ combo leo núi có 1 balo + 1 "Áo mưa balo" (seed xếp vào danh mục Balo): 2 người thiếu (2 − số bộ) balo
        TripAdvice advice = advise(2, 10_000_000, TripType.TREKKING_DAY, false, List.of());
        List<TripPlan> withCombo = advice.plans().stream().filter(p -> sets(p, "combo-leo-nui-trong-ngay") > 0).toList();
        assertThat(withCombo).isNotEmpty().allSatisfy(p -> {
            int bought = p.lines().stream().filter(l -> l.slotKey().equals("backpack"))
                    .mapToInt(PlanLine::quantity).sum();
            assertThat(bought).isEqualTo(Math.max(0, 2 - sets(p, "combo-leo-nui-trong-ngay")));
        });
        assertThat(advice.plans()).flatMap(TripPlan::lines).filteredOn(l -> l.slotKey().equals("backpack"))
                .allSatisfy(l -> assertThat(l.product().name()).doesNotContainIgnoringCase("áo mưa"));
    }

    @Test
    void everyTemplateSlugExistsInTheCategoryTree() {
        assertThat(templateCheck.unknownSlugs()).isEmpty();
    }

    /**
     * D-52: không ưu tiên combo khi mua lẻ rẻ hơn. Seed: "Combo bơi cho bé" 299.000đ phủ kính bơi + phao (mũ bơi không
     * thuộc nhu cầu); giá rẻ nhất mua lẻ cả bộ (kính 159.000đ + phao 126.000đ + túi chống nước + đồ bơi) thấp hơn combo
     * + phần mua thêm. Phương án đầy đủ sau đó dùng tiền dư nâng cấp món (nên tổng có thể cao hơn). Combo vẫn được nêu
     * ở phương án "Có dùng combo".
     */
    @Test
    void comboIsSkippedWhenBuyingTheSameItemsSeparatelyIsCheaper() {
        TripAdvice advice = advise(1, 1_000_000, TripType.BEACH, false, List.of());
        TripPlan best = advice.plans().get(0);
        assertThat(best.combos()).isEmpty();
        // Combo không bị giấu: vẫn có một phương án "Có dùng combo" để khách cân nhắc, xếp sau
        TripPlan withCombo = goal(advice, PlanGoal.WITH_COMBO);
        assertThat(sets(withCombo, "combo-boi-cho-be")).isEqualTo(1);
        assertThat(advice.plans().indexOf(withCombo)).isPositive();
        assertThat(best.coversRequired()).isTrue();
        assertThat(best.lines()).extracting(PlanLine::slotKey).contains("goggles", "float");
        // Đồ bắt buộc duy nhất là kính bơi: mua lẻ mẫu rẻ nhất còn hàng
        assertThat(advice.minimumBudget()).isEqualTo(159_000L);
    }

    /**
     * Eval B6: nhóm 4 người cắm trại, đã có lều → "Combo leo núi trong ngày" chỉ góp 1 cái đèn cho chuyến này (balo,
     * gậy, áo mưa không thuộc nhu cầu) → không được nêu thành phương án "Có dùng combo".
     */
    @Test
    void comboCoveringOnlyOneNeededItemIsNotOfferedAsAComboOption() {
        TripAdvice advice = advise(4, 40_000_000, TripType.CAMPING, false, List.of("lều"));

        assertThat(advice.plans()).allSatisfy(p -> assertThat(sets(p, "combo-leo-nui-trong-ngay")).isZero());
        // Combo phủ ≥ 2 loại đồ cần (vd. combo cắm trại: túi ngủ, đèn, ghế; lều khách đã có) thì vẫn được nêu
        advice.plans().stream().filter(p -> p.goal() == PlanGoal.WITH_COMBO)
                .forEach(p -> assertThat(p.comboCovers()).hasSizeGreaterThanOrEqualTo(2));
    }

    @Test
    void soldOutCombosAreNeverSuggestedAndWinterPrefersWinterSleepingBags() {
        TripAdvice advice = advise(2, 40_000_000, TripType.CAMPING, true, List.of());

        assertThat(advice.plans()).allSatisfy(p -> assertThat(sets(p, "combo-ngu-am-mua-dong")).isZero()); // seed: 0 bộ
        assertThat(advice.plans()).flatMap(TripPlan::lines).filteredOn(l -> l.slotKey().equals("sleeping-bag"))
                .isNotEmpty()
                .allSatisfy(l -> assertThat(l.product().name()).containsIgnoringCase("mùa đông"));
    }

    @Test
    void comboEditedInDbIsReflectedOnNextQuestion() {
        long comboId = jdbc.sql("SELECT id FROM product_combos WHERE slug = 'combo-leo-nui-trong-ngay'")
                .query(Long.class).single();
        jdbc.sql("UPDATE product_combos SET is_active = false WHERE id = ?").param(comboId).update();
        try {
            TripAdvice advice = advise(1, 2_000_000, TripType.TREKKING_DAY, false, List.of());
            assertThat(advice.plans()).allSatisfy(p -> assertThat(sets(p, "combo-leo-nui-trong-ngay")).isZero());
        } finally {
            jdbc.sql("UPDATE product_combos SET is_active = true WHERE id = ?").param(comboId).update();
        }
    }
}
