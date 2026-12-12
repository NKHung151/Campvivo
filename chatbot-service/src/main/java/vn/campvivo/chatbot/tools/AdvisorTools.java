package vn.campvivo.chatbot.tools;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;
import vn.campvivo.chatbot.advisor.AdvisorModels.ComboPick;
import vn.campvivo.chatbot.advisor.AdvisorModels.PlanGoal;
import vn.campvivo.chatbot.advisor.AdvisorModels.PlanLine;
import vn.campvivo.chatbot.advisor.AdvisorModels.TripAdvice;
import vn.campvivo.chatbot.advisor.AdvisorModels.TripNeed;
import vn.campvivo.chatbot.advisor.AdvisorModels.TripPlan;
import vn.campvivo.chatbot.advisor.TripAdvisorService;
import vn.campvivo.chatbot.advisor.TripType;
import vn.campvivo.chatbot.common.util.TextUtil;
import vn.campvivo.chatbot.tools.ToolViews.Notice;

import java.util.List;
import java.util.Locale;

/**
 * Tool tư vấn chuyến đi: combo trong DB khớp nhất + sản phẩm bổ sung trong ngân sách ({@link TripAdvisorService}).
 * Thẻ của phương án tốt nhất được gửi kèm câu trả lời (số lượng đề xuất + lý do).
 */
@Component
public class AdvisorTools {

    static final int MAX_PEOPLE = 30;

    private final TripAdvisorService advisor;

    public AdvisorTools(TripAdvisorService advisor) {
        this.advisor = advisor;
    }

    public record LineView(String item, String productSlug, String productName, int quantity, long unitPrice,
                           long lineTotal, String reason) {}

    /** Một combo trong phương án: `quantity` bộ, `subtotal` = giá × số bộ. */
    public record ComboLineView(String slug, String name, long price, String priceText, int quantity,
                                long subtotal, String subtotalText) {}

    /**
     * `label`: "Đầy đủ nhất trong ngân sách" | "Tiết kiệm nhất (chỉ đồ cần thiết)" | "Chỉ mua lẻ". `surplus`: phần combo
     * thừa so với nhu cầu. `savingsVsRetailText`: tiết kiệm nhờ mua combo thay vì mua lẻ thành phần. Tiền đã tính sẵn.
     */
    public record PlanView(String label, List<ComboLineView> combos, Integer comboFitsPeople,
                           List<String> comboAlreadyCovers, List<LineView> addOns, long total, String totalText,
                           long remainingBudget, boolean enoughForEssentials, List<String> missingEssentials,
                           List<String> skippedOptional, List<String> surplus, String savingsVsRetailText) {}

    public record AdviceView(String trip, int people, long budget, String budgetText, List<PlanView> plans,
                             Long minimumBudgetForEssentials, List<String> essentialsOutOfStock,
                             List<String> skippedBecauseCustomerHasIt, String guidance) {}

    @Tool(name = "recommendForTrip", description = """
            Tư vấn đồ cho một chuyến đi theo số người và ngân sách: chọn combo có sẵn của cửa hàng (có thể nhiều bộ \
            hoặc ghép 2 combo nếu rẻ hơn), rồi đề xuất thêm sản phẩm lẻ cho phần còn thiếu, tổng tiền không vượt ngân \
            sách. Thiếu số người hoặc ngân sách thì hỏi khách trước. ĐÃ CÓ ĐỦ hai thông tin này thì GỌI NGAY, kể cả câu \
            "có đủ không" — KHÔNG hỏi thêm số đêm / mùa / loại chuyến: suy tripType từ câu của khách (cắm trại → \
            CAMPING, đi biển / đi bơi → BEACH, không rõ → CAMPING), không nói số đêm → 1. "Một mình", "cho bé" = 1 \
            người. Không dùng để trả lời câu hỏi về một combo cụ thể, kể cả "combo X rẻ hơn mua lẻ bao nhiêu" (dùng searchCombos / getComboDetail, đã có savingsText). Trả về tối đa 3 phương án \
            đã tính sẵn tiền (đầy đủ nhất / tiết kiệm nhất / chỉ mua lẻ) — KHÔNG tự cộng lại.""")
    public Object recommendForTrip(
            @ToolParam(description = "Số người đi (1-30)") Integer people,
            @ToolParam(description = "Ngân sách tối đa, VND (vd. 8 triệu = 8000000)") Long budget,
            @ToolParam(description = "Loại chuyến: CAMPING (cắm trại qua đêm), PICNIC (dã ngoại trong ngày), "
                    + "TREKKING_DAY (leo núi trong ngày), TREKKING_OVERNIGHT (leo núi qua đêm), BEACH (đi biển/bơi)")
            String tripType,
            @ToolParam(description = "Số đêm (0 nếu đi trong ngày)", required = false) Integer nights,
            @ToolParam(description = "true nếu đi mùa đông / nơi lạnh", required = false) Boolean winter,
            @ToolParam(description = "Món khách đã có, không cần mua (vd. ['lều', 'bếp'])", required = false)
            List<String> alreadyHave,
            ToolContext toolContext) {
        ToolSession session = ToolSession.from(toolContext);
        if (!session.tryCall()) {
            return ToolViews.tooManyCalls();
        }
        if (people == null || people < 1 || people > MAX_PEOPLE) {
            return new Notice("Số người không hợp lệ (1-" + MAX_PEOPLE + "). Hãy hỏi lại khách đi mấy người.");
        }
        if (budget == null || budget <= 0) {
            return new Notice("Chưa có ngân sách hợp lệ. Hãy hỏi khách dự định chi khoảng bao nhiêu.");
        }
        TripType type = parseType(tripType, nights);
        if (type == null) {
            return new Notice("Không rõ loại chuyến '" + tripType + "'. Hãy hỏi khách đi cắm trại, picnic, leo núi "
                    + "hay đi biển.");
        }
        TripAdvice advice = advisor.advise(new TripNeed(people, budget, type, nights == null ? 0 : nights,
                Boolean.TRUE.equals(winter), alreadyHave == null ? List.of() : alreadyHave));
        collectCards(advice, session);
        return view(advice);
    }

    /** Thẻ: phương án đầu (combo × số bộ + món mua thêm) là đề xuất; combo của phương án khác chỉ là gợi ý. */
    private static void collectCards(TripAdvice advice, ToolSession session) {
        for (int i = 0; i < advice.plans().size(); i++) {
            TripPlan plan = advice.plans().get(i);
            boolean best = i == 0;
            for (ComboPick pick : plan.combos()) {
                ChatCard card = ChatCard.combo(pick.combo(), pick.quantity(), plan.comboCovers().isEmpty() ? null
                        : "Combo đã gồm: " + String.join(", ", plan.comboCovers()).toLowerCase(Locale.ROOT));
                if (best) {
                    session.recommend(card);
                } else {
                    session.found(card);
                }
            }
            if (best) {
                plan.lines().forEach(l -> session.recommend(ChatCard.product(l.product(), l.quantity(), l.reason())));
            }
        }
    }

    private static AdviceView view(TripAdvice a) {
        List<PlanView> plans = a.plans().stream().map(AdvisorTools::planView).toList();
        String guidance;
        if (a.plans().isEmpty() || !a.plans().get(0).coversRequired()) {
            guidance = a.minimumBudget() != null && a.minimumBudget() > a.budget()
                    ? "Ngân sách chưa đủ cho đồ cần thiết; cần tối thiểu khoảng "
                    + TextUtil.formatVnd(a.minimumBudget()) + ". Hãy nói rõ với khách và gợi ý tăng ngân sách "
                    + "hoặc bỏ bớt món."
                    : "Có món cần thiết đang hết hàng; hãy nói rõ với khách.";
        } else {
            guidance = "Giới thiệu phương án đầu tiên trước: combo nào × mấy bộ, combo đã gồm gì, mua thêm món nào, tổng "
                    + "tiền, còn dư, tiết kiệm so với mua lẻ, đồ thừa (surplus) nếu có. Sau đó nhắc ngắn phương án tiết "
                    + "kiệm nhất (tổng tiền, khác gì) và phương án khác nếu có.";
        }
        return new AdviceView(a.tripLabel(), a.people(), a.budget(), TextUtil.formatVnd(a.budget()), plans,
                a.minimumBudget(), a.unavailableRequired(), a.ignoredBecauseOwned(), guidance);
    }

    private static PlanView planView(TripPlan p) {
        List<LineView> lines = p.lines().stream().map(AdvisorTools::lineView).toList();
        List<ComboLineView> combos = p.combos().stream().map(c -> new ComboLineView(c.combo().slug(),
                c.combo().name(), c.combo().price(), TextUtil.formatVnd(c.combo().price()), c.quantity(), c.price(),
                TextUtil.formatVnd(c.price()))).toList();
        return new PlanView(label(p.goal()), combos, p.comboPeople(), p.comboCovers(), lines, p.total(),
                TextUtil.formatVnd(p.total()), p.remaining(), p.coversRequired(), p.missingRequired(),
                p.skippedOptional(), p.surplus(),
                p.savingsVsRetail() > 0 ? TextUtil.formatVnd(p.savingsVsRetail()) : null);
    }

    private static String label(PlanGoal goal) {
        return switch (goal) {
            case FULLEST -> "Đầy đủ nhất trong ngân sách";
            case CHEAPEST -> "Tiết kiệm nhất (chỉ đồ cần thiết)";
            case PRODUCTS_ONLY -> "Chỉ mua lẻ";
            case WITH_COMBO -> "Có dùng combo (đắt hơn mua lẻ)";
        };
    }

    private static LineView lineView(PlanLine l) {
        return new LineView(l.slotLabel(), l.product().slug(), l.product().name(), l.quantity(), l.product().price(),
                l.lineTotal(), l.reason());
    }

    static TripType parseType(String tripType, Integer nights) {
        if (tripType == null || tripType.isBlank()) {
            return null;
        }
        try {
            TripType t = TripType.valueOf(tripType.trim().toUpperCase(Locale.ROOT));
            // "Leo núi" có ngủ lại → qua đêm
            if (t == TripType.TREKKING_DAY && nights != null && nights > 0) {
                return TripType.TREKKING_OVERNIGHT;
            }
            return t;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
