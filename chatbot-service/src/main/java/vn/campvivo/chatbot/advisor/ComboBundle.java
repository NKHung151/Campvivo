package vn.campvivo.chatbot.advisor;

import vn.campvivo.chatbot.advisor.AdvisorModels.ComboFit;
import vn.campvivo.chatbot.advisor.AdvisorModels.ComboPick;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Một tổ hợp combo cho một phương án (D-52): rỗng (chỉ mua lẻ), một combo × k bộ, hoặc ghép 2 combo A × i + B × j.
 * Phủ của tổ hợp = cộng dồn phủ của từng bộ.
 */
record ComboBundle(List<ComboPick> picks) {

    static final ComboBundle NONE = new ComboBundle(List.of());

    /** Chỉ ghép cặp trong các combo phủ nhiều slot bắt buộc nhất, mỗi combo tối đa 3 bộ (giới hạn tổ hợp). */
    static final int PAIR_TOP = 5;
    static final int PAIR_MAX_SETS = 3;
    /** Trần số tổ hợp xét trong một lần tư vấn. */
    static final int MAX_BUNDLES = 300;

    boolean isEmpty() {
        return picks.isEmpty();
    }

    long price() {
        return picks.stream().mapToLong(ComboPick::price).sum();
    }

    long savings() {
        return picks.stream().mapToLong(ComboPick::savings).sum();
    }

    /** Số đơn vị tổ hợp phủ được cho từng slot. */
    Map<String, Integer> covered() {
        Map<String, Integer> sum = new LinkedHashMap<>();
        for (ComboPick p : picks) {
            p.fit().coveredUnits().forEach((slot, units) -> sum.merge(slot, units * p.quantity(), Integer::sum));
        }
        return sum;
    }

    /** Khoá phân biệt tổ hợp, vd. "combo-a×2+combo-b×1". */
    String key() {
        return picks.stream().map(p -> p.combo().slug() + "×" + p.quantity()).collect(Collectors.joining("+"));
    }

    /**
     * Các tổ hợp đáng xét: mỗi combo liên quan × k bộ (k ≤ số bộ còn, ≤ ngân sách / giá, ≤ số bộ còn có ích cho nhu
     * cầu) + cặp 2 combo khác nhau trong {@link #PAIR_TOP} combo phủ nhiều slot bắt buộc nhất. Không gồm
     * {@link #NONE}. Mọi tổ hợp có tổng giá combo ≤ ngân sách và đủ bộ trong kho.
     */
    static List<ComboBundle> candidates(List<ComboFit> fits, Map<String, Integer> needUnits,
                                        Map<String, Boolean> requiredBySlot, long budget) {
        List<ComboBundle> result = new ArrayList<>();
        Map<ComboFit, Integer> maxSets = new LinkedHashMap<>();
        for (ComboFit fit : fits) {
            int k = maxUsefulSets(fit, needUnits, budget);
            if (k > 0) {
                maxSets.put(fit, k);
                for (int i = 1; i <= k; i++) {
                    result.add(new ComboBundle(List.of(new ComboPick(fit, i))));
                }
            }
        }
        List<ComboFit> top = maxSets.keySet().stream()
                .sorted(Comparator.comparingLong((ComboFit f) -> -requiredCovered(f, needUnits, requiredBySlot))
                        .thenComparingLong(f -> f.combo().price()))
                .limit(PAIR_TOP).toList();
        for (int x = 0; x < top.size(); x++) {
            for (int y = x + 1; y < top.size(); y++) {
                ComboFit a = top.get(x);
                ComboFit b = top.get(y);
                for (int i = 1; i <= Math.min(PAIR_MAX_SETS, maxSets.get(a)); i++) {
                    for (int j = 1; j <= Math.min(PAIR_MAX_SETS, maxSets.get(b)); j++) {
                        if (a.combo().price() * i + b.combo().price() * j <= budget) {
                            result.add(new ComboBundle(List.of(new ComboPick(a, i), new ComboPick(b, j))));
                        }
                    }
                }
            }
        }
        return result.stream().limit(MAX_BUNDLES).toList();
    }

    /**
     * Số bộ tối đa đáng thử: không quá số bộ còn, không quá ngân sách, và không quá số bộ cần để phủ hết nhu cầu của
     * slot cần nhiều bộ nhất (thêm bộ nữa chỉ ra đồ thừa).
     */
    static int maxUsefulSets(ComboFit fit, Map<String, Integer> needUnits, long budget) {
        long price = fit.combo().price();
        int byStock = fit.combo().availableQuantity();
        int byBudget = price <= 0 ? byStock : (int) Math.min(Integer.MAX_VALUE, budget / price);
        int useful = 0;
        for (Map.Entry<String, Integer> e : fit.coveredUnits().entrySet()) {
            int need = needUnits.getOrDefault(e.getKey(), 0);
            if (need > 0 && e.getValue() > 0) {
                useful = Math.max(useful, (int) Math.ceil(need / (double) e.getValue()));
            }
        }
        return Math.max(0, Math.min(Math.min(byStock, byBudget), useful));
    }

    /** Số đơn vị bắt buộc combo phủ (để chọn combo đem ghép cặp). */
    private static long requiredCovered(ComboFit fit, Map<String, Integer> needUnits,
                                        Map<String, Boolean> requiredBySlot) {
        return fit.coveredUnits().entrySet().stream()
                .filter(e -> requiredBySlot.getOrDefault(e.getKey(), false) && needUnits.getOrDefault(e.getKey(), 0) > 0)
                .mapToLong(e -> Math.min(e.getValue(), needUnits.get(e.getKey())))
                .sum();
    }
}
