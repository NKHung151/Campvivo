package vn.campvivo.chatbot.conversation;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import vn.campvivo.chatbot.conversation.ConversationModels.ChatRole;
import vn.campvivo.chatbot.conversation.ConversationModels.MessageResponse;
import vn.campvivo.chatbot.tools.ChatCard;

import java.time.OffsetDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** D-53: lịch sử gửi kèm model — dòng sản phẩm đã gợi ý (không giá), cắt theo tổng ký tự giữ trọn cặp hỏi–đáp. */
class HistoryBuilderTest {

    private static long seq;

    private static MessageResponse user(String text) {
        return new MessageResponse(++seq, ChatRole.USER, text, List.of(), List.of(), OffsetDateTime.now());
    }

    private static MessageResponse bot(String text, ChatCard... cards) {
        return new MessageResponse(++seq, ChatRole.ASSISTANT, text, List.of(cards), List.of(), OffsetDateTime.now());
    }

    private static ChatCard card(String type, String slug, String name) {
        return new ChatCard(type, 1, slug, name, 1_250_000, null, null, 3, null, null);
    }

    private static List<String> texts(List<Message> messages) {
        return messages.stream().map(Message::getText).toList();
    }

    @Test
    void assistantMessagesWithCardsGetTheSuggestedLineWithoutPrices() {
        List<Message> history = HistoryBuilder.toMessages(List.of(
                user("Lều 2 người?"),
                bot("Có 2 mẫu:", card("PRODUCT", "leu-a", "Lều A"), card("COMBO", "combo-b", "Combo B")),
                user("Cảm ơn"),
                bot("Không có gì")), 8000);

        assertThat(texts(history)).containsExactly(
                "Lều 2 người?",
                "Có 2 mẫu:\n\n[Sản phẩm đã gợi ý: 1) Lều A (slug: leu-a) 2) combo Combo B (slug: combo-b)]",
                "Cảm ơn",
                "Không có gì");
        assertThat(history.get(1).getText()).doesNotContain("1.250.000").doesNotContain("1250000");
    }

    @Test
    void dropsOldestPairsWhenOverTheCharLimitButKeepsTheLatestPair() {
        String longAnswer = "x".repeat(600);
        List<MessageResponse> recent = List.of(
                user("q1"), bot(longAnswer),
                user("q2"), bot(longAnswer),
                user("q3"), bot(longAnswer));

        assertThat(texts(HistoryBuilder.toMessages(recent, 1300))).containsExactly("q2", longAnswer, "q3", longAnswer);
        // Một cặp đã vượt giới hạn vẫn giữ cặp mới nhất (hỏi tiếp cần ngữ cảnh gần nhất)
        assertThat(texts(HistoryBuilder.toMessages(recent, 500))).containsExactly("q3", longAnswer);
    }

    @Test
    void historyNeverStartsWithAnAssistantMessage() {
        // history-size cắt mất câu hỏi của câu trả lời đầu
        List<Message> history = HistoryBuilder.toMessages(List.of(bot("trả lời cũ"), user("q"), bot("a")), 8000);

        assertThat(texts(history)).containsExactly("q", "a");
        assertThat(history.get(0)).isInstanceOf(UserMessage.class);
    }
}
