package vn.campvivo.chatbot.tools;

import vn.campvivo.chatbot.catalog.AttributeParser;
import vn.campvivo.chatbot.catalog.AttributeParser.Attributes;
import vn.campvivo.chatbot.catalog.CatalogModels.ProductDetail;
import vn.campvivo.chatbot.catalog.CatalogModels.ProductPage;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Lọc theo thông số lúc hỏi (D-54): đọc thông số bằng {@link AttributeParser} trên các ứng viên đã lọc bằng SQL (danh
 * mục, giá, hãng, tồn — đã sắp xếp), giữ mẫu đạt, đếm mẫu KHÔNG ghi thông số cần lọc (`unknown`) để model nói thật.
 * Không thêm bảng: catalog ~400 sản phẩm nên parse mỗi lần hỏi đủ nhanh.
 */
record AttributeFilter(Integer minPeople, Integer maxWeightGrams, Double minVolumeLiters, Integer maxComfortTempC,
                       boolean lightest) {

    /** Kết quả lọc: trang đã cắt `limit`, `total` = số mẫu đạt, `unknown` = số mẫu thiếu thông số. */
    record Result(ProductPage page, int unknown, Map<String, Attributes> attributes, String available) {

        Result(ProductPage page, int unknown, Map<String, Attributes> attributes) {
            this(page, unknown, attributes, null);
        }
    }

    static final AttributeFilter NONE = new AttributeFilter(null, null, null, null, false);

    boolean active() {
        return minPeople != null || maxWeightGrams != null || minVolumeLiters != null || maxComfortTempC != null
                || lightest;
    }

    Result apply(List<ProductDetail> candidates, int limit) {
        List<ProductDetail> matched = new ArrayList<>();
        Map<String, Attributes> attrs = new LinkedHashMap<>();
        int unknown = 0;
        for (ProductDetail p : candidates) {
            Attributes a = AttributeParser.parse(p.card().name(), p.specs());
            Boolean ok = matches(a);
            if (ok == null) {
                unknown++;
            } else if (ok) {
                matched.add(p);
                attrs.put(p.card().slug(), a);
            }
        }
        if (lightest) {
            matched.sort(Comparator.comparing(p -> attrs.get(p.card().slug()).weightGrams()));
        }
        List<ProductDetail> page = matched.subList(0, Math.min(limit, matched.size()));
        return new Result(new ProductPage(List.copyOf(page), matched.size()), unknown, attrs,
                matched.isEmpty() ? available(candidates) : null);
    }

    /**
     * Giá trị thật các mẫu trong nhóm đang có (khi không mẫu nào đạt) — để model nói "shop chỉ có lều 1 người" thay vì
     * tự nghĩ ra cỡ khác.
     */
    String available(List<ProductDetail> candidates) {
        List<Attributes> all = candidates.stream().map(p -> AttributeParser.parse(p.card().name(), p.specs())).toList();
        List<String> parts = new ArrayList<>();
        if (minPeople != null) {
            List<Integer> v = all.stream().map(Attributes::people).filter(x -> x != null).distinct().sorted().toList();
            parts.add(v.isEmpty() ? "không mẫu nào ghi số người"
                    : "số người các mẫu hiện có: " + v.stream().map(x -> x + " người").toList());
        }
        if (maxWeightGrams != null) {
            all.stream().map(Attributes::weightGrams).filter(x -> x != null).min(Integer::compare)
                    .ifPresent(x -> parts.add("mẫu nhẹ nhất " + x + " g"));
        }
        if (minVolumeLiters != null) {
            all.stream().map(Attributes::volumeLiters).filter(x -> x != null).max(Double::compare)
                    .ifPresent(x -> parts.add("dung tích lớn nhất " + trim(x) + " L"));
        }
        if (maxComfortTempC != null) {
            all.stream().map(Attributes::comfortTempC).filter(x -> x != null).min(Integer::compare)
                    .ifPresent(x -> parts.add("túi ấm nhất chịu được " + x + "°C"));
        }
        return parts.isEmpty() ? null : String.join("; ", parts);
    }

    /** null = sản phẩm không ghi thông số cần lọc. */
    Boolean matches(Attributes a) {
        if (minPeople != null) {
            if (a.people() == null) {
                return null;
            }
            if (a.people() < minPeople) {
                return false;
            }
        }
        if (maxWeightGrams != null || lightest) {
            if (a.weightGrams() == null) {
                return null;
            }
            if (maxWeightGrams != null && a.weightGrams() > maxWeightGrams) {
                return false;
            }
        }
        if (minVolumeLiters != null) {
            if (a.volumeLiters() == null) {
                return null;
            }
            if (a.volumeLiters() < minVolumeLiters) {
                return false;
            }
        }
        if (maxComfortTempC != null) {
            if (a.comfortTempC() == null) {
                return null;
            }
            if (a.comfortTempC() > maxComfortTempC) {
                return false;
            }
        }
        return true;
    }

    /** Tên các thông số đang lọc, vd. "trọng lượng, dung tích". */
    String names() {
        List<String> names = new ArrayList<>();
        if (minPeople != null) {
            names.add("số người");
        }
        if (maxWeightGrams != null || lightest) {
            names.add("trọng lượng");
        }
        if (minVolumeLiters != null) {
            names.add("dung tích");
        }
        if (maxComfortTempC != null) {
            names.add("nhiệt độ túi ngủ");
        }
        return String.join(", ", names);
    }

    /** Thông số đọc được để hiện cho model (chỉ các thông số đang lọc). */
    Map<String, String> shown(Attributes a) {
        Map<String, String> m = new LinkedHashMap<>();
        if (minPeople != null && a.people() != null) {
            m.put("people", a.people() + " người");
        }
        if ((maxWeightGrams != null || lightest) && a.weightGrams() != null) {
            m.put("weight", a.weightGrams() >= 1000 ? trim(a.weightGrams() / 1000.0) + " kg" : a.weightGrams() + " g");
        }
        if (minVolumeLiters != null && a.volumeLiters() != null) {
            m.put("volume", trim(a.volumeLiters()) + " L");
        }
        if (maxComfortTempC != null && a.comfortTempC() != null) {
            m.put("comfortTemp", a.comfortTempC() + "°C");
        }
        return m;
    }

    private static String trim(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(Math.round(v * 100) / 100.0)
                .replace('.', ',');
    }
}
