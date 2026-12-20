package vn.campvivo.chatbot.knowledge;

import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;
import org.springframework.ai.reader.pdf.PagePdfDocumentReader;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** B7: đoạn sau ghép đuôi đoạn trước (trọn câu), không vượt overlap, không ghép qua trang xa, giữ số trang. */
class OverlappingSplitterTest {

    private static Document doc(String text) {
        return new Document(text);
    }

    private static Document page(String text, int page) {
        return new Document(text, Map.of(PagePdfDocumentReader.METADATA_START_PAGE_NUMBER, page));
    }

    @Test
    void nextChunkStartsWithTheLastSentencesOfThePreviousOne() {
        List<Document> out = new OverlappingSplitter(30).apply(List.of(
                doc("Cửa hàng nhận đổi trả trong 7 ngày. Sản phẩm phải còn nguyên tem mác. Phí ship đổi hàng do shop chịu."),
                doc("Hoàn tiền trong 3 ngày làm việc.")));

        String second = out.get(1).getText();
        assertThat(second).endsWith("Hoàn tiền trong 3 ngày làm việc.");
        assertThat(second).startsWith("Sản phẩm phải còn nguyên tem mác. Phí ship đổi hàng do shop chịu.")
                .doesNotContain("7 ngày");  // câu đầu vượt overlap 30 token → không lấy, và không cắt giữa câu
        assertThat(out.get(0).getText()).isEqualTo(
                "Cửa hàng nhận đổi trả trong 7 ngày. Sản phẩm phải còn nguyên tem mác. Phí ship đổi hàng do shop chịu.");
    }

    @Test
    void overlapKeepsTheOriginalLineBreaks() {
        List<Document> out = new OverlappingSplitter(40).apply(List.of(
                doc("## 4. Bảo hành\n- Lỗi đường may: đổi mới.\n- Lỗi khoá kéo: sửa miễn phí."),
                doc("## 5. Liên hệ")));

        assertThat(out.get(1).getText())
                .endsWith("- Lỗi đường may: đổi mới.\n- Lỗi khoá kéo: sửa miễn phí.\n## 5. Liên hệ");
    }

    @Test
    void neverAddsMoreThanTheOverlapBudget() {
        StringBuilder text = new StringBuilder();
        for (int i = 1; i <= 40; i++) {
            text.append("Câu số ").append(i).append(" nói về cách dựng lều khi trời mưa. ");
        }
        List<Document> in = List.of(doc(text.toString()), doc(text.toString()), doc("Đoạn cuối ngắn."));
        for (int overlap : List.of(10, 50, 100)) {
            List<Document> out = new OverlappingSplitter(overlap).apply(in);
            for (int i = 1; i < out.size(); i++) {
                int added = OverlappingSplitter.countTokens(out.get(i).getText())
                        - OverlappingSplitter.countTokens(in.get(i).getText());
                assertThat(added).isPositive().isLessThanOrEqualTo(overlap);
            }
        }
    }

    @Test
    void longLastSentenceFallsBackToLastWords() {
        String longSentence = "Lều " + "rất ".repeat(200) + "chắc chắn";
        List<Document> out = new OverlappingSplitter(20).apply(List.of(doc(longSentence), doc("Tiếp theo.")));

        assertThat(out.get(1).getText()).startsWith("… ").contains("rất chắc chắn\nTiếp theo.");
        assertThat(OverlappingSplitter.countTokens(out.get(1).getText())
                - OverlappingSplitter.countTokens("Tiếp theo.")).isLessThanOrEqualTo(20);
    }

    @Test
    void onlyJoinsSameOrNeighbouringPagesAndKeepsOwnPageNumber() {
        List<Document> out = new OverlappingSplitter(50).apply(List.of(
                page("Trang một nói về bảo hành.", 1),
                page("Trang hai nói về đổi trả.", 2),
                page("Trang năm nói về giao hàng.", 5)));

        assertThat(out.get(1).getText()).isEqualTo("Trang một nói về bảo hành.\nTrang hai nói về đổi trả.");
        assertThat(out.get(1).getMetadata()).containsEntry(PagePdfDocumentReader.METADATA_START_PAGE_NUMBER, 2);
        assertThat(out.get(2).getText()).isEqualTo("Trang năm nói về giao hàng.");
    }

    @Test
    void singleChunkOrZeroOverlapIsUnchanged() {
        List<Document> one = List.of(doc("Chỉ một đoạn."));
        assertThat(new OverlappingSplitter(100).apply(one)).isSameAs(one);
        List<Document> two = List.of(doc("Một."), doc("Hai."));
        assertThat(new OverlappingSplitter(0).apply(two)).isSameAs(two);
    }

    @Test
    void embeddingTextIsPrefixedWithTheDocumentTitle() {
        assertThat(IngestionService.embeddingText("Chính sách đổi trả", "Đổi trong 7 ngày."))
                .isEqualTo("Tài liệu: Chính sách đổi trả\nĐổi trong 7 ngày.");
        assertThat(IngestionService.embeddingText(" ", "Nội dung")).isEqualTo("Nội dung");
    }
}
