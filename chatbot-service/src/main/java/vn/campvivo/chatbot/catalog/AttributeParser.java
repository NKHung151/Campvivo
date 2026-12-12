package vn.campvivo.chatbot.catalog;

import vn.campvivo.chatbot.catalog.CatalogModels.Spec;
import vn.campvivo.chatbot.common.util.TextUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Đọc thông số định lượng từ tên + `specs` của sản phẩm lúc hỏi (D-54) — dữ liệu seed ghi lẫn lộn ("~ 600g", "1,5 kg",
 * "30 - 50L", "32 Oz (946ml)", "-20ºC đến -5ºC", "n/a"), không đọc được thì để trống (null) chứ không đoán.
 * <ul>
 *   <li>{@code people}: "Lều 4 người", "2-3 người" (lấy số lớn), spec "Sức chứa"/"Số người".</li>
 *   <li>{@code weightGrams}: spec "Trọng lượng…"/"Khối lượng…" (g, kg). Nhiều giá trị (nhiều biến thể) / khoảng →
 *       lấy NHỎ nhất (có ít nhất một loại đạt).</li>
 *   <li>{@code volumeLiters}: spec "Dung tích…"/"Thể tích…" rồi tên ("Balo 30L"); ml, L, lít. Nhiều giá trị / khoảng →
 *       lấy LỚN nhất. Áo mưa balo ("30-50L" = cỡ balo trùm được) → không có dung tích.</li>
 *   <li>{@code comfortTempC}: spec "Nhiệt độ thoải mái" → "Nhiệt độ giới hạn" → "Nhiệt độ"/"Nhiệt độ (ºC)" (bỏ nhiệt độ
 *       màu / tối đa / hoạt động, chỉ nhận −40…40°C), rồi tên ("ấm áp tới 0°C"). Khoảng → lấy số CAO hơn (an toàn).</li>
 * </ul>
 */
public final class AttributeParser {

    /** Thông số đã đọc; null = sản phẩm không ghi / không đọc được. */
    public record Attributes(Integer people, Integer weightGrams, Double volumeLiters, Integer comfortTempC) {}

    private static final Pattern PEOPLE = Pattern.compile("(\\d{1,2})\\s*(?:-\\s*(\\d{1,2})\\s*)?ng(?:ư|u)(?:ờ|o)i",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern FIRST_NUMBER = Pattern.compile("(\\d{1,2})");
    private static final Pattern WEIGHT = Pattern.compile("(\\d+(?:[.,]\\d+)?)\\s*(kg|g|gram|grams)\\b",
            Pattern.CASE_INSENSITIVE);
    /** Số liền trước "-" của khoảng "32-36g" (đơn vị chỉ ghi ở số sau). */
    private static final Pattern WEIGHT_RANGE = Pattern.compile("(\\d+(?:[.,]\\d+)?)\\s*[-~]\\s*(\\d+(?:[.,]\\d+)?)\\s*(kg|g)\\b",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern VOLUME = Pattern.compile(
            "(\\d+(?:[.,]\\d+)?)\\s*(?:-\\s*(\\d+(?:[.,]\\d+)?)\\s*)?\\(?\\s*(ml|l|lít|lit)\\b\\)?",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern TEMP = Pattern.compile("(-?\\d{1,3})\\s*(?:°|º|˚|độ)\\s*c?",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    /** Nhiệt độ bắt buộc có °/độ để không nhầm mã sản phẩm (Coleman C25); ngoài −40…40 (bếp 1300°C) bỏ. */
    private static final int MIN_TEMP = -40;
    private static final int MAX_TEMP = 40;

    private AttributeParser() {
    }

    public static Attributes parse(String name, List<Spec> specs) {
        List<Spec> s = specs == null ? List.of() : specs;
        OptionalInt people = people(name, s);
        return new Attributes(people.isPresent() ? people.getAsInt() : null, weightGrams(s), volumeLiters(name, s),
                comfortTempC(name, s));
    }

    /** Sức chứa (số người) — dùng cả cho tư vấn chuyến đi (lều trong combo). */
    public static OptionalInt people(String name, List<Spec> specs) {
        OptionalInt fromName = peopleFromText(name);
        if (fromName.isPresent()) {
            return fromName;
        }
        for (Spec s : specs) {
            String key = key(s);
            if (key.contains("suc chua") || key.contains("so nguoi") || key.contains("capacity")) {
                OptionalInt v = peopleFromText(s.value());
                if (v.isPresent()) {
                    return v;
                }
                Matcher m = FIRST_NUMBER.matcher(s.value() == null ? "" : s.value());
                if (m.find() && Integer.parseInt(m.group(1)) > 0) {
                    return OptionalInt.of(Integer.parseInt(m.group(1)));
                }
            }
        }
        return OptionalInt.empty();
    }

    static OptionalInt peopleFromText(String text) {
        if (text == null) {
            return OptionalInt.empty();
        }
        Matcher m = PEOPLE.matcher(text);
        if (!m.find()) {
            return OptionalInt.empty();
        }
        int value = Integer.parseInt(m.group(2) != null ? m.group(2) : m.group(1));
        return value > 0 ? OptionalInt.of(value) : OptionalInt.empty();
    }

    static Integer weightGrams(List<Spec> specs) {
        for (Spec s : specs) {
            String key = key(s);
            if (!(key.startsWith("trong luong") || key.startsWith("khoi luong") || key.startsWith("tong trong luong"))
                    || key.contains("long") || key.contains("chai")) {
                continue;  // "Trọng lượng lông" (lông vũ), "Khối lượng chai" không phải cả sản phẩm
            }
            Integer v = weightFromText(s.value(), key.contains("gram"));
            if (v != null) {
                return v;
            }
        }
        return null;
    }

    static Integer weightFromText(String text, boolean gramsByDefault) {
        if (text == null) {
            return null;
        }
        List<Double> grams = new ArrayList<>();
        Matcher r = WEIGHT_RANGE.matcher(text);
        while (r.find()) {
            grams.add(toGrams(r.group(1), r.group(3)));
        }
        Matcher m = WEIGHT.matcher(text);
        while (m.find()) {
            grams.add(toGrams(m.group(1), m.group(2)));
        }
        if (grams.isEmpty() && gramsByDefault) {
            Matcher n = Pattern.compile("^\\s*(\\d+(?:[.,]\\d+)?)\\s*$").matcher(text);
            if (n.find()) {
                grams.add(number(n.group(1)));
            }
        }
        return grams.stream().filter(g -> g > 0).min(Double::compare).map(g -> (int) Math.round(g)).orElse(null);
    }

    static Double volumeLiters(String name, List<Spec> specs) {
        String folded = TextUtil.fold(name);
        if (folded.contains("ao mua") || folded.contains("raincover") || folded.contains("rain cover")) {
            return null;  // "Áo mưa balo 30-50L": cỡ balo trùm được, không phải dung tích (seed xếp trong Balo)
        }
        for (Spec s : specs) {
            String key = key(s);
            // "Dung tích", "Thể tích", "Kích thước + Dung tích"; bỏ "Thể tích ba lô phù hợp" (áo mưa), bình nhiên liệu
            if ((key.contains("dung tich") || key.contains("the tich"))
                    && !key.contains("phu hop") && !key.contains("nhien lieu")) {
                Double v = volumeFromText(s.value());
                if (v != null) {
                    return v;
                }
            }
        }
        return volumeFromText(name);
    }

    static Double volumeFromText(String text) {
        if (text == null) {
            return null;
        }
        Double best = null;
        Matcher m = VOLUME.matcher(text);
        while (m.find()) {
            boolean ml = m.group(3).equalsIgnoreCase("ml");
            double value = number(m.group(2) != null ? m.group(2) : m.group(1)) / (ml ? 1000.0 : 1.0);
            if (value > 0 && (best == null || value > best)) {
                best = value;
            }
        }
        return best;
    }

    static Integer comfortTempC(String name, List<Spec> specs) {
        for (String wanted : List.of("nhiet do thoai mai", "nhiet do gioi han", "nhiet do")) {
            for (Spec s : specs) {
                String key = key(s);
                if (!key.startsWith(wanted) || key.contains("mau") || key.contains("toi da") || key.contains("hoat dong")) {
                    continue;
                }
                Integer v = tempFromText(s.value());
                if (v != null) {
                    return v;
                }
            }
        }
        return tempFromText(name);
    }

    static Integer tempFromText(String text) {
        if (text == null) {
            return null;
        }
        Integer warmest = null;
        Matcher m = TEMP.matcher(text);
        while (m.find()) {
            int t = Integer.parseInt(m.group(1));
            if (t >= MIN_TEMP && t <= MAX_TEMP && (warmest == null || t > warmest)) {
                warmest = t;
            }
        }
        // "12~25 độ C": số đầu không có ký hiệu độ
        Matcher range = Pattern.compile("(-?\\d{1,2})\\s*[~–-]\\s*(-?\\d{1,2})\\s*(?:°|º|˚|độ)").matcher(text);
        if (range.find()) {
            int hi = Math.max(Integer.parseInt(range.group(1)), Integer.parseInt(range.group(2)));
            if (hi >= MIN_TEMP && hi <= MAX_TEMP && (warmest == null || hi > warmest)) {
                warmest = hi;
            }
        }
        return warmest;
    }

    private static double toGrams(String number, String unit) {
        double v = number(number);
        return unit.equalsIgnoreCase("kg") ? v * 1000 : v;
    }

    private static double number(String s) {
        return Double.parseDouble(s.replace(',', '.'));
    }

    private static String key(Spec s) {
        return s.name() == null ? "" : TextUtil.fold(s.name());
    }
}
