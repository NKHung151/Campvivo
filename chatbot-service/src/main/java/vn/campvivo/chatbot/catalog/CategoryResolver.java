package vn.campvivo.chatbot.catalog;

import org.springframework.stereotype.Component;
import vn.campvivo.chatbot.catalog.CatalogModels.CategoryNode;
import vn.campvivo.chatbot.common.util.TextUtil;

import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.IntStream;

/**
 * Đổi tên loại hàng khách nói ("lều", "tui ngu", "ba lô", "đèn") thành danh mục để lọc (D-51) — model không phải gọi
 * `listCategories` để đoán slug trước. Thứ tự: slug đúng → tên trùng (không dấu, bỏ khoảng trắng) → tên chứa / nằm
 * trong câu (theo từ) → gần đúng theo cặp ký tự. Ưu tiên danh mục con (một loại hàng); chỉ dùng danh mục cấp 1 khi
 * không có danh mục con nào khớp. Danh mục ~70 dòng nên làm bằng Java.
 */
@Component
public class CategoryResolver {

    /** Ngưỡng gần đúng (hệ số Dice trên cặp ký tự): "leu trai" ~ "lều", "tui ngu" ~ "túi ngủ". */
    static final double FUZZY_MIN = 0.6;
    private static final int SUGGESTIONS = 5;

    private final CatalogReadPort catalog;

    public CategoryResolver(CatalogReadPort catalog) {
        this.catalog = catalog;
    }

    /** `matched` rỗng → không nhận ra; `suggestions` = vài tên danh mục gần nhất để gợi ý. */
    public record Resolution(List<CategoryNode> matched, List<String> suggestions) {

        public boolean found() {
            return !matched.isEmpty();
        }

        public List<String> paths() {
            return matched.stream().map(CategoryNode::path).toList();
        }

        public List<String> names() {
            return matched.stream().map(CategoryNode::name).toList();
        }
    }

    public Resolution resolve(String input) {
        return resolve(input, catalog.categories());
    }

    static Resolution resolve(String input, List<CategoryNode> all) {
        if (input == null || input.isBlank()) {
            return new Resolution(List.of(), List.of());
        }
        String raw = input.trim();
        List<CategoryNode> bySlug = all.stream().filter(c -> c.slug().equalsIgnoreCase(raw)).toList();
        if (!bySlug.isEmpty()) {
            return new Resolution(bySlug, List.of());
        }
        String q = normalize(raw);
        String qCompact = q.replace(" ", "");

        List<CategoryNode> exact = preferLeaves(all, c -> {
            String n = normalize(c.name());
            return n.equals(q) || n.replace(" ", "").equals(qCompact);
        });
        if (!exact.isEmpty()) {
            return new Resolution(exact, List.of());
        }
        // "đèn" ⊂ "Đèn pin", "Đèn trại"…; "túi ngủ mùa đông" ⊃ "Túi ngủ"
        List<CategoryNode> byWords = preferLeaves(all, c -> {
            String n = normalize(c.name());
            return containsWords(n, q) || containsWords(q, n);
        });
        if (!byWords.isEmpty()) {
            return new Resolution(byWords, List.of());
        }
        double best = all.stream().mapToDouble(c -> dice(qCompact, compact(c.name()))).max().orElse(0);
        if (best >= FUZZY_MIN) {
            List<CategoryNode> fuzzy = preferLeaves(all, c -> dice(qCompact, compact(c.name())) >= best - 0.05);
            return new Resolution(fuzzy, List.of());
        }
        List<String> suggestions = all.stream()
                .sorted(Comparator.comparingDouble((CategoryNode c) -> -dice(qCompact, compact(c.name()))))
                .map(CategoryNode::name).distinct().limit(SUGGESTIONS).toList();
        return new Resolution(List.of(), suggestions);
    }

    /** Câu tìm chỉ lặp lại tên loại hàng (vd. "lều" khi đã lọc danh mục Lều) → nên bỏ để không lọc mất món. */
    public static boolean onlyRepeatsCategory(String query, Resolution r) {
        if (query == null || query.isBlank() || !r.found()) {
            return false;
        }
        String q = normalize(query);
        return r.matched().stream().map(c -> normalize(c.name()))
                .anyMatch(n -> n.equals(q) || n.replace(" ", "").equals(q.replace(" ", "")));
    }

    private static List<CategoryNode> preferLeaves(List<CategoryNode> all, Predicate<CategoryNode> match) {
        List<CategoryNode> hits = all.stream().filter(match).toList();
        List<CategoryNode> leaves = hits.stream().filter(c -> c.parentId() != null).toList();
        return leaves.isEmpty() ? hits : leaves;
    }

    private static boolean containsWords(String text, String words) {
        return !words.isBlank() && (" " + text + " ").contains(" " + words + " ");
    }

    /** Hệ số Dice trên cặp ký tự liền nhau (0..1). */
    static double dice(String a, String b) {
        if (a.length() < 2 || b.length() < 2) {
            return a.equals(b) ? 1 : 0;
        }
        List<String> ba = bigrams(a);
        List<String> bb = bigrams(b);
        boolean[] used = new boolean[bb.size()];
        int common = 0;
        for (String x : ba) {
            for (int j = 0; j < bb.size(); j++) {
                if (!used[j] && x.equals(bb.get(j))) {
                    used[j] = true;
                    common++;
                    break;
                }
            }
        }
        return 2.0 * common / (ba.size() + bb.size());
    }

    private static List<String> bigrams(String s) {
        return IntStream.range(0, s.length() - 1).mapToObj(i -> s.substring(i, i + 2)).toList();
    }

    private static String compact(String s) {
        return normalize(s).replace(" ", "");
    }

    static String normalize(String s) {
        return TextUtil.fold(s);
    }
}
