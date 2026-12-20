package vn.campvivo.chatbot.advisor;

import vn.campvivo.chatbot.catalog.CatalogModels.ComboDetail;
import vn.campvivo.chatbot.catalog.CatalogModels.ProductCard;

import java.util.List;
import java.util.Map;

/**
 * Đầu vào / kết quả của tư vấn chuyến đi (CB-17, CB-18, D-52). Chỉ sống trong một lần hỏi, không lưu DB.
 */
public final class AdvisorModels {

    private AdvisorModels() {
    }

    /**
     * Nhu cầu LLM trích từ câu của khách. `alreadyHave`: món khách đã có (vd. "lều") — bỏ qua slot tương ứng.
     */
    public record TripNeed(int people, long budget, TripType tripType, int nights, boolean winter,
                           List<String> alreadyHave) {}

    /**
     * Đánh giá MỘT bộ của một combo trong DB so với mẫu nhu cầu: mỗi slot combo phủ được bao nhiêu đơn vị
     * (lều: tổng sức chứa), ước lượng số người phù hợp (null nếu không suy ra được).
     */
    public record ComboFit(ComboDetail combo, Map<String, Integer> coveredUnits, Integer estimatedPeople,
                           boolean winterReady, boolean relevant) {}

    /** Mua `quantity` bộ của một combo. */
    public record ComboPick(ComboFit fit, int quantity) {

        public ComboDetail combo() {
            return fit.combo();
        }

        public long price() {
            return fit.combo().price() * quantity;
        }

        /** Tiết kiệm so với mua lẻ các thành phần (giá bán hiện tại), cho đủ `quantity` bộ. */
        public long savings() {
            return fit.combo().savings() * quantity;
        }
    }

    public record PlanLine(String slotKey, String slotLabel, ProductCard product, int quantity, long lineTotal,
                           String reason) {}

    public enum PlanKind { COMBO_PLUS_PRODUCTS, PRODUCTS_ONLY }

    /**
     * Mục tiêu của phương án (D-52): `FULLEST` — đủ đồ nhất trong ngân sách (dùng tiền dư mua đồ tốt hơn / đồ nên có);
     * `CHEAPEST` — rẻ nhất mà đủ đồ bắt buộc; `PRODUCTS_ONLY` — chỉ mua lẻ, để so sánh; `WITH_COMBO` — phương án có
     * combo tốt nhất, chỉ thêm khi các phương án trên đều không dùng combo (để khách vẫn biết có combo phù hợp).
     */
    public enum PlanGoal { FULLEST, CHEAPEST, PRODUCTS_ONLY, WITH_COMBO }

    /**
     * Một phương án: các combo (có thể rỗng, mỗi combo có số bộ) + các món mua thêm. `missingRequired`: món bắt buộc
     * không mua nổi trong ngân sách hoặc hết hàng; `comboCovers`: các nhóm đồ combo đã có; `surplus`: phần combo thừa
     * so với nhu cầu (vd. "Đèn: dư 1"); `savingsVsRetail`: tiết kiệm nhờ mua combo thay vì mua lẻ thành phần.
     */
    public record TripPlan(PlanKind kind, PlanGoal goal, List<ComboPick> combos, List<String> comboCovers,
                           Integer comboPeople, List<PlanLine> lines, long total, long remaining,
                           List<String> missingRequired, List<String> skippedOptional, List<String> surplus,
                           long savingsVsRetail) {

        public boolean coversRequired() {
            return missingRequired.isEmpty();
        }

        public long comboTotal() {
            return combos.stream().mapToLong(ComboPick::price).sum();
        }
    }

    /**
     * Kết quả tư vấn. `minimumBudget`: số tiền tối thiểu để đủ đồ bắt buộc, xét cả mua nhiều bộ / ghép combo (null nếu
     * không tính được vì hết hàng).
     */
    public record TripAdvice(String tripLabel, int people, long budget, List<TripPlan> plans, Long minimumBudget,
                             List<String> unavailableRequired, List<String> ignoredBecauseOwned) {}
}
