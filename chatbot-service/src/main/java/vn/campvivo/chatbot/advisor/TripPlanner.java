package vn.campvivo.chatbot.advisor;

import vn.campvivo.chatbot.advisor.AdvisorModels.PlanGoal;
import vn.campvivo.chatbot.advisor.AdvisorModels.PlanKind;
import vn.campvivo.chatbot.advisor.AdvisorModels.PlanLine;
import vn.campvivo.chatbot.advisor.AdvisorModels.TripPlan;
import vn.campvivo.chatbot.advisor.TripTemplateProperties.QuantityMode;
import vn.campvivo.chatbot.catalog.CatalogModels.ProductDetail;
import vn.campvivo.chatbot.common.util.TextUtil;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Ghép một tổ hợp combo + sản phẩm lẻ cho một bộ nhu cầu (chọn món và cộng tiền bằng code, LLM không tính).
 * <ul>
 *   <li>Slot bắt buộc trước, luôn giữ đủ tiền tối thiểu cho các slot bắt buộc còn lại.</li>
 *   <li>`upgrade = true` (phương án đầy đủ nhất): tiền dư chia theo `weight` để chọn món tốt hơn, rồi mua đồ "nên
 *       có" nếu còn tiền. `upgrade = false` (phương án tiết kiệm nhất): chỉ đồ bắt buộc, mỗi slot món rẻ nhất.</li>
 * </ul>
 */
final class TripPlanner {

    /** Sản phẩm ứng viên cho một slot; `unitCapacity` chỉ có nghĩa với slot CAPACITY (lều). */
    record Option(ProductDetail product, int unitCapacity) {

        /** Số cái cần mua để đủ `units` (CAPACITY: tổng sức chứa). */
        int quantityFor(int units, QuantityMode mode) {
            return mode == QuantityMode.CAPACITY ? (int) Math.ceil(units / (double) unitCapacity) : units;
        }

        boolean inStockFor(int quantity) {
            return product.card().availableQuantity() >= quantity;
        }
    }

    /** Lựa chọn cụ thể cho một slot: mua `quantity` cái của `option`. */
    record Choice(ResolvedSlot slot, Option option, int quantity) {
        long cost() {
            return option.product().card().price() * quantity;
        }
    }

    private final List<ResolvedSlot> slots;
    private final Map<String, List<Option>> options;
    private final boolean winter;

    TripPlanner(List<ResolvedSlot> slots, Map<String, List<Option>> options, boolean winter) {
        this.slots = slots;
        this.options = options;
        this.winter = winter;
    }

    /** Tổng tiền rẻ nhất cho đủ các slot bắt buộc còn thiếu; null nếu có slot bắt buộc hết hàng. */
    Long minimumRequiredCost(Map<String, Integer> units) {
        return minimumCost(units, false);
    }

    /**
     * Tổng tiền rẻ nhất cho các slot còn thiếu: bắt buộc, và cả "nên có" nếu `includeOptional` (slot nên có hết hàng
     * thì bỏ qua). null nếu có slot bắt buộc hết hàng.
     */
    Long minimumCost(Map<String, Integer> units, boolean includeOptional) {
        long sum = 0;
        for (ResolvedSlot s : slots) {
            int u = units.getOrDefault(s.key(), 0);
            boolean required = s.slot().required();
            if (u <= 0 || (!required && !includeOptional)) {
                continue;
            }
            List<Choice> choices = choices(s, u);
            if (choices.isEmpty()) {
                if (required) {
                    return null;
                }
                continue;
            }
            sum += choices.get(0).cost();
        }
        return sum;
    }

    /**
     * @param units   số đơn vị còn phải mua lẻ của từng slot (nhu cầu − phần tổ hợp combo đã phủ)
     * @param surplus phần combo thừa so với nhu cầu (tính ở nơi gọi)
     */
    TripPlan fill(PlanGoal goal, ComboBundle bundle, Map<String, Integer> units, long budget, boolean upgrade,
                  List<String> surplus) {
        Map<String, Integer> covered = bundle.covered();
        long left = budget - bundle.price();
        List<PlanLine> lines = new ArrayList<>();
        List<String> missingRequired = new ArrayList<>();
        List<String> skippedOptional = new ArrayList<>();

        // 1) Slot bắt buộc: luôn giữ đủ tiền tối thiểu cho các slot bắt buộc còn lại
        List<ResolvedSlot> required = byWeight(true, units);
        long minRequired = 0;
        Map<String, List<Choice>> requiredChoices = new LinkedHashMap<>();
        for (ResolvedSlot s : required) {
            List<Choice> c = choices(s, units.get(s.key()));
            requiredChoices.put(s.key(), c);
            if (!c.isEmpty()) {
                minRequired += c.get(0).cost();
            }
        }
        long extra = upgrade ? left - minRequired : -1;
        int weightLeft = required.stream().mapToInt(s -> s.slot().weight()).sum();
        for (ResolvedSlot s : required) {
            List<Choice> c = requiredChoices.get(s.key());
            int w = s.slot().weight();
            if (c.isEmpty()) {
                missingRequired.add(s.label() + " (hết hàng)");
                weightLeft -= w;
                continue;
            }
            long cheapest = c.get(0).cost();
            Choice chosen;
            if (extra >= 0) {
                long allowance = cheapest + (weightLeft > 0 ? extra * w / weightLeft : 0);
                chosen = bestWithin(c, allowance);
                extra -= chosen.cost() - cheapest;
            } else if (cheapest <= left) {
                // Phương án tiết kiệm, hoặc không đủ tiền cho mọi slot bắt buộc: mua rẻ nhất, slot quan trọng trước
                chosen = c.get(0);
            } else {
                missingRequired.add(s.label());
                weightLeft -= w;
                continue;
            }
            weightLeft -= w;
            left -= chosen.cost();
            lines.add(line(chosen, units.get(s.key()), covered));
        }

        // 2) Slot nên có: chỉ phương án đầy đủ, mua nếu còn tiền
        List<ResolvedSlot> optional = byWeight(false, units);
        int optionalWeight = optional.stream().mapToInt(s -> s.slot().weight()).sum();
        for (ResolvedSlot s : optional) {
            List<Choice> c = choices(s, units.get(s.key()));
            int w = s.slot().weight();
            if (!upgrade || c.isEmpty() || c.get(0).cost() > left) {
                skippedOptional.add(s.label());
                optionalWeight -= w;
                continue;
            }
            long share = optionalWeight > 0 ? left * w / optionalWeight : left;
            Choice chosen = bestWithin(c, Math.max(share, c.get(0).cost()));
            optionalWeight -= w;
            left -= chosen.cost();
            lines.add(line(chosen, units.get(s.key()), covered));
        }

        long total = bundle.price() + lines.stream().mapToLong(PlanLine::lineTotal).sum();
        List<String> comboCovers = slots.stream().filter(s -> covered.getOrDefault(s.key(), 0) > 0)
                .map(ResolvedSlot::label).toList();
        Integer comboPeople = bundle.isEmpty() ? null : ComboFitAnalyzer.estimatePeople(slots, covered);
        return new TripPlan(bundle.isEmpty() ? PlanKind.PRODUCTS_ONLY : PlanKind.COMBO_PLUS_PRODUCTS, goal,
                bundle.picks(), comboCovers, comboPeople, lines, total, budget - total, missingRequired,
                skippedOptional, surplus, bundle.savings());
    }

    private List<ResolvedSlot> byWeight(boolean required, Map<String, Integer> units) {
        return slots.stream()
                .filter(s -> s.slot().required() == required && units.getOrDefault(s.key(), 0) > 0)
                .sorted(Comparator.comparingInt((ResolvedSlot s) -> s.slot().weight()).reversed())
                .toList();
    }

    /** Các cách mua đủ `units` cho slot, rẻ nhất trước. Đi mùa đông: chỉ lấy đồ mùa đông nếu có. */
    List<Choice> choices(ResolvedSlot s, int units) {
        List<Option> all = options.getOrDefault(s.key(), List.of());
        if (winter && s.hasWinterKeywords()) {
            List<Option> winterOnly = all.stream()
                    .filter(o -> s.isWinter(o.product().card().name())).toList();
            if (!winterOnly.isEmpty()) {
                all = winterOnly;
            }
        }
        QuantityMode mode = s.slot().mode();
        return all.stream()
                .map(o -> new Choice(s, o, o.quantityFor(units, mode)))
                .filter(c -> c.quantity() > 0 && c.option().inStockFor(c.quantity()))
                .sorted(Comparator.comparingLong(Choice::cost))
                .toList();
    }

    /** Món đắt nhất không vượt `allowance` (đồ tốt hơn trong tầm tiền); không có thì rẻ nhất. */
    private static Choice bestWithin(List<Choice> sortedByCost, long allowance) {
        Choice best = sortedByCost.get(0);
        for (Choice c : sortedByCost) {
            if (c.cost() <= allowance) {
                best = c;
            }
        }
        return best;
    }

    private static PlanLine line(Choice c, int units, Map<String, Integer> covered) {
        String reason;
        boolean withCombo = covered.getOrDefault(c.slot().key(), 0) > 0;
        if (c.slot().slot().mode() == QuantityMode.CAPACITY) {
            reason = c.quantity() + " lều × " + c.option().unitCapacity() + " người, đủ chỗ cho " + units
                    + " người" + (withCombo ? " còn lại" : "");
        } else if (withCombo) {
            reason = "Combo đã có " + covered.get(c.slot().key()) + ", mua thêm " + c.quantity();
        } else {
            reason = (c.slot().slot().required() ? "Cần có" : "Nên có") + ": " + c.slot().label().toLowerCase()
                    + " × " + c.quantity() + " (" + TextUtil.formatVnd(c.option().product().card().price())
                    + "/cái)";
        }
        return new PlanLine(c.slot().key(), c.slot().label(), c.option().product().card(), c.quantity(),
                c.cost(), reason);
    }
}
