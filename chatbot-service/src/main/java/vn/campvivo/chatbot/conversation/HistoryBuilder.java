package vn.campvivo.chatbot.conversation;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.stereotype.Component;
import vn.campvivo.chatbot.common.config.ChatbotProperties;
import vn.campvivo.chatbot.conversation.ConversationModels.ChatRole;
import vn.campvivo.chatbot.conversation.ConversationModels.MessageResponse;
import vn.campvivo.chatbot.tools.ChatCard;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Dựng lịch sử hội thoại gửi kèm cho model (D-53): tối đa `history-size` tin gần nhất và tổng không quá
 * `history-max-chars` ký tự — bỏ từ cặp hỏi–đáp cũ nhất, luôn giữ cặp mới nhất. Tin ASSISTANT có thẻ được nối thêm một
 * dòng "[Sản phẩm đã gợi ý: 1) tên (slug: …) …]" để khách hỏi tiếp "cái thứ 2", "cái đó" thì model biết slug — cố ý
 * KHÔNG kèm giá vì giá có thể đã đổi (cần giá thì model gọi lại tool).
 */
@Component
public class HistoryBuilder {

    static final String SUGGESTED_PREFIX = "[Sản phẩm đã gợi ý: ";

    private final MessageRepository messages;
    private final ChatbotProperties props;

    public HistoryBuilder(MessageRepository messages, ChatbotProperties props) {
        this.messages = messages;
        this.props = props;
    }

    public List<Message> build(UUID conversationId) {
        int size = props.chatbot().historySize();
        if (size <= 0) {
            return List.of();
        }
        return toMessages(messages.recent(conversationId, size), props.chatbot().historyMaxChars());
    }

    /** `recent` cũ trước. */
    static List<Message> toMessages(List<MessageResponse> recent, int maxChars) {
        List<List<Message>> turns = new ArrayList<>();
        List<Message> current = null;
        for (MessageResponse m : recent) {
            if (m.role() == ChatRole.USER || current == null) {
                current = new ArrayList<>();
                turns.add(current);
            }
            current.add(m.role() == ChatRole.USER
                    ? new UserMessage(m.content())
                    : new AssistantMessage(withSuggested(m.content(), m.cards())));
        }
        // Lấy từ cặp mới nhất ngược về, dừng khi vượt giới hạn ký tự (cặp mới nhất luôn giữ)
        List<List<Message>> kept = new ArrayList<>();
        int total = 0;
        for (int i = turns.size() - 1; i >= 0; i--) {
            int length = turns.get(i).stream().mapToInt(msg -> msg.getText().length()).sum();
            if (!kept.isEmpty() && total + length > maxChars) {
                break;
            }
            kept.add(turns.get(i));
            total += length;
        }
        Collections.reverse(kept);
        List<Message> result = new ArrayList<>();
        kept.forEach(result::addAll);
        // Lịch sử bắt đầu giữa chừng (tin ASSISTANT mất câu hỏi do giới hạn history-size) → bỏ
        while (!result.isEmpty() && !(result.get(0) instanceof UserMessage)) {
            result.remove(0);
        }
        return result;
    }

    static String withSuggested(String content, List<ChatCard> cards) {
        if (cards == null || cards.isEmpty()) {
            return content;
        }
        StringBuilder line = new StringBuilder(SUGGESTED_PREFIX);
        for (int i = 0; i < cards.size(); i++) {
            ChatCard c = cards.get(i);
            if (i > 0) {
                line.append(' ');
            }
            line.append(i + 1).append(") ").append("COMBO".equals(c.type()) ? "combo " : "").append(c.name())
                    .append(" (slug: ").append(c.slug()).append(')');
        }
        return content + "\n\n" + line.append(']');
    }
}
