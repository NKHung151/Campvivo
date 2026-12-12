package vn.campvivo.chatbot.advisor;

import org.springframework.stereotype.Service;
import vn.campvivo.chatbot.advisor.AdvisorModels.ComboFit;
import vn.campvivo.chatbot.advisor.AdvisorModels.PlanGoal;
import vn.campvivo.chatbot.advisor.AdvisorModels.TripAdvice;
import vn.campvivo.chatbot.advisor.AdvisorModels.TripNeed;
import vn.campvivo.chatbot.advisor.AdvisorModels.TripPlan;
import vn.campvivo.chatbot.advisor.TripPlanner.Option;
import vn.campvivo.chatbot.advisor.TripTemplateProperties.QuantityMode;
import vn.campvivo.chatbot.advisor.TripTemplateProperties.TripTemplate;
import vn.campvivo.chatbot.catalog.AttributeParser;
import vn.campvivo.chatbot.catalog.CatalogModels.CategoryNode;
import vn.campvivo.chatbot.catalog.CatalogModels.ProductDetail;
import vn.campvivo.chatbot.catalog.CatalogModels.ProductFilter;
import vn.campvivo.chatbot.catalog.CatalogModels.ProductSort;
import vn.campvivo.chatbot.catalog.CatalogReadPort;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Tư vấn chuyến đi (FR-28, D-49, D-52): dùng combo admin dựng trong DB — có thể nhiều bộ hoặc ghép 2 combo — rồi bổ
 * sung sản phẩm lẻ trong ngân sách. Chọn món và cộng tiền hoàn toàn bằng code (LLM chỉ trích nhu cầu và diễn giải).
 * <ol>
 *   <li>Mẫu nhu cầu của loại chuyến → số đơn vị cần cho từng slot (bỏ slot khách đã có).</li>
 *   <li>Combo đang bán, còn bộ, giá ≤ ngân sách → {@link ComboFitAnalyzer} (phủ của 1 bộ); bỏ combo không phủ slot bắt
 *       buộc nào. Sinh tổ hợp: chỉ mua lẻ, mỗi combo × k bộ, ghép 2 combo ({@link ComboBundle#candidates}).</li>
 *   <li>Chấm mỗi tổ hợp bằng giá combo + mua lẻ RẺ NHẤT phần còn thiếu: `essentialCost` (chỉ đồ bắt buộc — cho ra
 *       `minimumBudget`) và `fullCost` (cả đồ nên có). So trên giá rẻ nhất để công bằng giữa các tổ hợp.</li>
 *   <li>Trả tối đa 3 phương án khác nhau: "Đầy đủ nhất trong ngân sách" (ít đồ nên có bị bỏ nhất, rồi `fullCost` nhỏ
 *       hơn; tiền dư mua đồ tốt hơn), "Tiết kiệm nhất" (`essentialCost` nhỏ nhất, chỉ đồ bắt buộc), "Chỉ mua lẻ";
 *       nếu cả hai phương án đầu đều không dùng combo thì thêm "Có dùng combo" (tổ hợp combo có `fullCost` nhỏ nhất).</li>
 * </ol>
 */
@Service
public class TripAdvisorService {

    static final int MAX_PLANS = 3;
    /** Phương án "Có dùng combo (đắt hơn mua lẻ)" chỉ nêu khi combo phủ ít nhất ngần này loại đồ khách cần. */
    private static final int MIN_SLOTS_FOR_COMBO_OPTION = 2;
    private static final int CANDIDATES_PER_SLOT = 60;
    private static final int MAX_COMBOS = 50;

    private final CatalogReadPort catalog;
    private final ComboFitAnalyzer analyzer;
    private final TripTemplateProperties templates;

    public TripAdvisorService(CatalogReadPort catalog, ComboFitAnalyzer analyzer, TripTemplateProperties templates) {
        this.catalog = catalog;
        this.analyzer = analyzer;
        this.templates = templates;
    }

    /**
     * Tổ hợp đã chấm: `remaining` = còn phải mua lẻ; `essentialCost` = giá combo + đồ bắt buộc còn thiếu (món rẻ nhất);
     * `fullCost` = như trên + cả đồ "nên có" — so phương án đầy đủ (combo kèm đồ nên có như ghế được tính công).
     * Cả hai null = thiếu hàng bắt buộc.
     */
    private record Scored(ComboBundle bundle, Map<String, Integer> remaining, Long essentialCost, Long fullCost) {}

    public TripAdvice advise(TripNeed need) {
        TripTemplate template = templates.get(need.tripType());
        Map<String, CategoryNode> bySlug = catalog.categories().stream()
                .collect(Collectors.toMap(CategoryNode::slug, Function.identity(), (a, b) -> a));
        List<ResolvedSlot> slots = template.slots().stream().map(s -> ResolvedSlot.of(s, bySlug)).toList();

        List<String> owned = new ArrayList<>();
        Map<String, Integer> needUnits = new LinkedHashMap<>();
        for (ResolvedSlot s : slots) {
            boolean alreadyHave = need.alreadyHave() != null
                    && need.alreadyHave().stream().anyMatch(s::mentionedIn);
            if (alreadyHave) {
                owned.add(s.label());
            } else {
                needUnits.put(s.key(), s.slot().needFor(need.people()));
            }
        }

        Map<String, List<Option>> options = new LinkedHashMap<>();
        for (ResolvedSlot s : slots) {
            if (needUnits.containsKey(s.key())) {
                options.put(s.key(), candidates(s));
            }
        }
        List<String> unavailableRequired = slots.stream()
                .filter(s -> s.slot().required() && needUnits.containsKey(s.key()))
                .filter(s -> options.get(s.key()).isEmpty())
                .map(ResolvedSlot::label).toList();

        TripPlanner planner = new TripPlanner(slots, options, need.winter());
        Map<String, Boolean> requiredBySlot = slots.stream()
                .collect(Collectors.toMap(ResolvedSlot::key, s -> s.slot().required(), (a, b) -> a));
        List<ComboFit> fits = catalog.searchCombos(null, null, need.budget(), true, MAX_COMBOS).stream()
                .map(c -> analyzer.analyze(c, slots)).filter(ComboFit::relevant).toList();

        List<ComboBundle> bundles = new ArrayList<>();
        bundles.add(ComboBundle.NONE);
        bundles.addAll(ComboBundle.candidates(fits, needUnits, requiredBySlot, need.budget()));
        List<Scored> scored = bundles.stream().map(b -> score(b, needUnits, planner)).toList();
        Long minimumBudget = scored.stream().map(Scored::essentialCost).filter(c -> c != null)
                .min(Long::compare).orElse(null);

        List<TripPlan> plans = choosePlans(scored, needUnits, slots, planner, need.budget());
        return new TripAdvice(template.label(), need.people(), need.budget(), plans, minimumBudget,
                unavailableRequired, owned);
    }

    private static Scored score(ComboBundle bundle, Map<String, Integer> needUnits, TripPlanner planner) {
        Map<String, Integer> covered = bundle.covered();
        Map<String, Integer> remaining = new LinkedHashMap<>();
        needUnits.forEach((key, units) -> remaining.put(key, Math.max(0, units - covered.getOrDefault(key, 0))));
        Long rest = planner.minimumRequiredCost(remaining);
        Long restFull = planner.minimumCost(remaining, true);
        return new Scored(bundle, remaining, rest == null ? null : bundle.price() + rest,
                restFull == null ? null : bundle.price() + restFull);
    }

    private List<TripPlan> choosePlans(List<Scored> scored, Map<String, Integer> needUnits,
                                       List<ResolvedSlot> slots, TripPlanner planner, long budget) {
        List<Scored> feasible = scored.stream()
                .filter(s -> s.essentialCost() != null && s.essentialCost() <= budget).toList();
        Scored productsOnly = scored.get(0);
        List<TripPlan> plans = new ArrayList<>();

        if (feasible.isEmpty()) {
            // Không tổ hợp nào đủ đồ bắt buộc trong ngân sách: phương án gần nhất + phương án mua lẻ, báo món thiếu
            scored.stream().filter(s -> s.essentialCost() != null && !s.bundle().isEmpty())
                    .filter(s -> neededSlotsCovered(s.bundle(), needUnits) >= MIN_SLOTS_FOR_COMBO_OPTION)
                    .min(Comparator.comparingLong(Scored::essentialCost))
                    .ifPresent(s -> plans.add(plan(PlanGoal.FULLEST, s, needUnits, slots, planner, budget, true)));
            addIfNew(plans, plan(PlanGoal.PRODUCTS_ONLY, productsOnly, needUnits, slots, planner, budget, true));
            return plans;
        }

        // Đầy đủ nhất: ít đồ nên có bị bỏ nhất → cả bộ đồ rẻ hơn (fullCost) → có combo
        record Candidate(Scored scored, TripPlan plan) {}
        Candidate fullest = feasible.stream()
                .map(s -> new Candidate(s, plan(PlanGoal.FULLEST, s, needUnits, slots, planner, budget, true)))
                .min(Comparator.comparingInt((Candidate c) -> c.plan().skippedOptional().size())
                        .thenComparingLong(c -> c.scored().fullCost())
                        .thenComparing(c -> c.scored().bundle().isEmpty())
                        .thenComparing(c -> c.scored().bundle().key()))
                .orElseThrow();
        plans.add(fullest.plan());

        // Tiết kiệm nhất: essentialCost nhỏ nhất → ít đồ thừa → tiết kiệm combo nhiều hơn
        Scored cheapest = feasible.stream()
                .min(Comparator.comparingLong(Scored::essentialCost)
                        .thenComparingInt(s -> surplusUnits(s.bundle(), needUnits))
                        .thenComparingLong(s -> -s.bundle().savings())
                        .thenComparing(s -> s.bundle().key()))
                .orElseThrow();
        addIfNew(plans, plan(PlanGoal.CHEAPEST, cheapest, needUnits, slots, planner, budget, false));

        if (plans.stream().noneMatch(p -> p.combos().isEmpty())) {
            addIfNew(plans, plan(PlanGoal.PRODUCTS_ONLY, productsOnly, needUnits, slots, planner, budget, true));
        }
        if (plans.stream().allMatch(p -> p.combos().isEmpty())) {
            // Mua lẻ rẻ hơn mọi tổ hợp combo: vẫn đưa tổ hợp combo tốt nhất làm lựa chọn khác — chỉ khi combo phủ
            // ≥ 2 loại đồ khách cần (combo leo núi chỉ góp 1 cái đèn cho chuyến cắm trại thì không đáng nêu)
            feasible.stream().filter(s -> !s.bundle().isEmpty())
                    .filter(s -> neededSlotsCovered(s.bundle(), needUnits) >= MIN_SLOTS_FOR_COMBO_OPTION)
                    .min(Comparator.comparingLong(Scored::fullCost).thenComparing(s -> s.bundle().key()))
                    .ifPresent(s -> addIfNew(plans,
                            plan(PlanGoal.WITH_COMBO, s, needUnits, slots, planner, budget, true)));
        }
        return plans.stream().limit(MAX_PLANS).toList();
    }

    private static TripPlan plan(PlanGoal goal, Scored s, Map<String, Integer> needUnits, List<ResolvedSlot> slots,
                                 TripPlanner planner, long budget, boolean upgrade) {
        return planner.fill(goal, s.bundle(), s.remaining(), budget, upgrade, surplus(s.bundle(), needUnits, slots));
    }

    private static long neededSlotsCovered(ComboBundle bundle, Map<String, Integer> needUnits) {
        return bundle.covered().entrySet().stream()
                .filter(e -> e.getValue() > 0 && needUnits.getOrDefault(e.getKey(), 0) > 0).count();
    }

    /** Hai phương án giống hệt (cùng combo, cùng món lẻ) thì chỉ giữ cái đầu. */
    private static void addIfNew(List<TripPlan> plans, TripPlan candidate) {
        String sig = signature(candidate);
        if (plans.stream().noneMatch(p -> signature(p).equals(sig))) {
            plans.add(candidate);
        }
    }

    private static String signature(TripPlan p) {
        return new ComboBundle(p.combos()).key() + "|" + p.lines().stream()
                .map(l -> l.product().id() + "x" + l.quantity()).sorted().collect(Collectors.joining(","));
    }

    /** Phần tổ hợp combo thừa so với nhu cầu (kể cả slot khách đã có), vd. "Đèn: dư 1", "Lều: dư chỗ cho 1 người". */
    private static List<String> surplus(ComboBundle bundle, Map<String, Integer> needUnits, List<ResolvedSlot> slots) {
        Map<String, Integer> covered = bundle.covered();
        List<String> out = new ArrayList<>();
        for (ResolvedSlot s : slots) {
            int extra = covered.getOrDefault(s.key(), 0) - needUnits.getOrDefault(s.key(), 0);
            if (extra > 0) {
                out.add(s.slot().mode() == QuantityMode.CAPACITY
                        ? s.label() + ": dư chỗ cho " + extra + " người"
                        : s.label() + ": dư " + extra);
            }
        }
        return out;
    }

    private static int surplusUnits(ComboBundle bundle, Map<String, Integer> needUnits) {
        return bundle.covered().entrySet().stream()
                .mapToInt(e -> Math.max(0, e.getValue() - needUnits.getOrDefault(e.getKey(), 0))).sum();
    }

    private List<Option> candidates(ResolvedSlot slot) {
        if (slot.paths().isEmpty()) {
            return List.of();
        }
        List<ProductDetail> products = catalog.searchProducts(ProductFilter.byCategory(slot.paths(),
                slot.excludePaths(), ProductSort.PRICE_ASC, CANDIDATES_PER_SLOT));
        return products.stream()
                .filter(p -> slot.matches(p.card().categoryPath(), p.card().name()) && slot.acceptsName(p.card().name()))
                .map(p -> new Option(p, slot.slot().mode() == QuantityMode.CAPACITY
                        ? AttributeParser.people(p.card().name(), p.specs())
                                .orElse(ComboFitAnalyzer.DEFAULT_TENT_CAPACITY)
                        : 1)).toList();
    }
}
