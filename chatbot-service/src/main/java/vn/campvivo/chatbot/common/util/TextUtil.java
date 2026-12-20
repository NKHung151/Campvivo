package vn.campvivo.chatbot.common.util;

import org.jsoup.Jsoup;

import java.text.NumberFormat;
import java.text.Normalizer;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Tiện ích chữ cho dữ liệu đưa vào model: bỏ HTML, rút gọn, bỏ dấu để so khớp, định dạng tiền.
 */
public final class TextUtil {

    private static final Locale VI = Locale.forLanguageTag("vi-VN");

    private TextUtil() {
    }

    /** HTML (mô tả sản phẩm/combo) → chữ thường, gộp khoảng trắng. null → "". */
    public static String htmlToText(String html) {
        if (html == null || html.isBlank()) {
            return "";
        }
        return Jsoup.parse(html).text().replaceAll("\\s+", " ").trim();
    }

    /** Cắt còn tối đa `max` ký tự, thêm "…" nếu bị cắt. */
    public static String truncate(String text, int max) {
        if (text == null) {
            return "";
        }
        return text.length() <= max ? text : text.substring(0, Math.max(0, max - 1)).trim() + "…";
    }

    /** Không dấu, viết thường, đ → d, ký tự khác chữ/số → khoảng trắng ("Lều Coleman-2" → "leu coleman 2"). */
    public static String fold(String s) {
        if (s == null) {
            return "";
        }
        String noMarks = Normalizer.normalize(s.toLowerCase(Locale.ROOT), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return noMarks.replace('đ', 'd').replaceAll("[^a-z0-9]+", " ").trim();
    }

    /** Mọi từ (≥ 2 ký tự) của `words` đều có mặt nguyên từ trong `text` (so không dấu). `words` rỗng → false. */
    public static boolean containsAllWords(String text, String words) {
        String t = " " + fold(text) + " ";
        List<String> ws = Arrays.stream(fold(words).split(" ")).filter(w -> w.length() >= 2).toList();
        return !ws.isEmpty() && ws.stream().allMatch(w -> t.contains(" " + w + " "));
    }

    /** 1250000 → "1.250.000đ" (giống cách hiển thị giá ở storefront). */
    public static String formatVnd(long amount) {
        return NumberFormat.getIntegerInstance(VI).format(amount) + "đ";
    }
}
