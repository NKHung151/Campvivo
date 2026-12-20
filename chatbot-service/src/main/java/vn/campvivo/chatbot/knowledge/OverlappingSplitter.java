package vn.campvivo.chatbot.knowledge;

import com.knuddels.jtokkit.Encodings;
import com.knuddels.jtokkit.api.Encoding;
import com.knuddels.jtokkit.api.EncodingType;
import org.springframework.ai.document.Document;
import org.springframework.ai.reader.pdf.PagePdfDocumentReader;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Thêm chồng lấn (overlap) giữa các đoạn liền nhau do `TokenTextSplitter` tách (Spring AI 1.1 không có tham số
 * overlap): đầu đoạn i+1 được ghép phần đuôi của đoạn i, tối đa `overlapTokens` token, lấy trọn câu (câu cuối dài quá
 * thì lấy trọn từ) — ý nằm ở ranh giới 2 đoạn không bị cắt đôi khi truy hồi. Chỉ ghép khi 2 đoạn cùng trang hoặc trang
 * liền nhau (PDF) / cùng tài liệu không trang; đoạn i+1 giữ metadata (số trang) của chính nó để trích nguồn đúng.
 * Mỗi đoạn kết quả ≤ chunk-size + `overlapTokens` token. Đếm token bằng CL100K_BASE như `TokenTextSplitter`.
 */
public class OverlappingSplitter {

    private static final Encoding ENCODING = Encodings.newLazyEncodingRegistry().getEncoding(EncodingType.CL100K_BASE);
    /** Ranh giới câu: sau . ! ? … (kèm khoảng trắng) hoặc xuống dòng. */
    private static final Pattern SENTENCE_END = Pattern.compile("(?<=[.!?…])\\s+|\\n+");
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");

    private final int overlapTokens;

    public OverlappingSplitter(int overlapTokens) {
        this.overlapTokens = overlapTokens;
    }

    public List<Document> apply(List<Document> chunks) {
        if (overlapTokens <= 0 || chunks.size() < 2) {
            return chunks;
        }
        List<Document> result = new ArrayList<>(chunks.size());
        result.add(chunks.get(0));
        for (int i = 1; i < chunks.size(); i++) {
            Document prev = chunks.get(i - 1);
            Document current = chunks.get(i);
            String tail = adjacent(prev, current) ? tail(prev.getText()) : "";
            result.add(tail.isEmpty() ? current
                    : new Document(tail + "\n" + current.getText().strip(), current.getMetadata()));
        }
        return result;
    }

    /**
     * Phần đuôi của `text`, tính cả ký tự nối "\n" vẫn ≤ overlapTokens token: các câu cuối; câu cuối quá dài → các từ
     * cuối (bắt đầu bằng "… ").
     */
    String tail(String text) {
        String stripped = text.strip();
        int budget = overlapTokens - ENCODING.countTokens("\n");
        // Vị trí đầu mỗi câu; lấy đoạn từ đầu một câu tới hết — giữ nguyên xuống dòng / định dạng gốc
        List<Integer> starts = new ArrayList<>(List.of(0));
        Matcher m = SENTENCE_END.matcher(stripped);
        while (m.find()) {
            if (m.end() < stripped.length()) {
                starts.add(m.end());
            }
        }
        String best = "";
        for (int i = starts.size() - 1; i >= 0; i--) {
            String candidate = stripped.substring(starts.get(i)).strip();
            if (ENCODING.countTokens(candidate) > budget) {
                break;
            }
            best = candidate;
        }
        if (!best.isEmpty()) {
            return best;
        }
        // Câu cuối dài hơn overlap → lấy các từ cuối
        String[] words = WHITESPACE.split(stripped);
        List<String> lastWords = new ArrayList<>();
        int tokens = ENCODING.countTokens("… ");
        for (int i = words.length - 1; i >= 0; i--) {
            int n = ENCODING.countTokens(words[i] + " ");
            if (tokens + n > budget) {
                break;
            }
            lastWords.add(0, words[i]);
            tokens += n;
        }
        return lastWords.isEmpty() ? "" : "… " + String.join(" ", lastWords);
    }

    static int countTokens(String text) {
        return ENCODING.countTokens(text);
    }

    /** Cùng trang / trang liền nhau; tài liệu không có trang (docx, txt, md) luôn liền. */
    private static boolean adjacent(Document a, Document b) {
        Integer pa = page(a);
        Integer pb = page(b);
        if (pa == null || pb == null) {
            return pa == null && pb == null;
        }
        return Math.abs(pb - pa) <= 1;
    }

    private static Integer page(Document d) {
        Object page = d.getMetadata().get(PagePdfDocumentReader.METADATA_START_PAGE_NUMBER);
        return page instanceof Number n ? n.intValue() : null;
    }
}
