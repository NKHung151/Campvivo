package vn.campvivo.chatbot.conversation;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import reactor.core.Disposable;
import vn.campvivo.chatbot.ai.SystemPrompt;
import vn.campvivo.chatbot.common.config.ChatbotProperties;
import vn.campvivo.chatbot.common.exception.BusinessException;
import vn.campvivo.chatbot.common.exception.ErrorCode;
import vn.campvivo.chatbot.common.util.TextUtil;
import vn.campvivo.chatbot.conversation.ConversationModels.ChatRole;
import vn.campvivo.chatbot.conversation.ConversationModels.MessageResponse;
import vn.campvivo.chatbot.conversation.ConversationModels.NewMessage;
import vn.campvivo.chatbot.tools.AdvisorTools;
import vn.campvivo.chatbot.tools.CatalogTools;
import vn.campvivo.chatbot.tools.KnowledgeTools;
import vn.campvivo.chatbot.tools.PromotionTools;
import vn.campvivo.chatbot.tools.ToolSession;

import java.io.IOException;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Gửi tin nhắn và trả lời dạng SSE (api.md 4.13): lưu tin USER → gọi model kèm lịch sử + tool → đẩy `delta` khi có
 * chữ → xong thì đẩy `cards`, `sources`, lưu tin ASSISTANT, đẩy `done`. Kiểm tra quyền/giới hạn/độ dài/đang bận làm
 * TRƯỚC khi mở stream để lỗi trả về JSON thường.
 * <p>
 * D-53: lượt hỏi không có câu trả lời (model lỗi, trả lời rỗng, quá giờ, khách bấm Dừng / đóng kết nối) thì XOÁ tin
 * USER vừa lưu (và trả tiêu đề về mặc định nếu tin đó vừa đặt tiêu đề) — không còn câu hỏi mồ côi trong lịch sử, không
 * tính vào giới hạn tần suất. Mỗi khách chỉ một lượt đang trả lời; gửi tiếp khi chưa xong → 409 CHAT_BUSY (tập
 * `inFlight` trong bộ nhớ — đúng khi chạy 1 instance).
 */
@Service
public class ChatStreamService {

    private static final Logger log = LoggerFactory.getLogger(ChatStreamService.class);
    private static final Duration STREAM_TIMEOUT = Duration.ofMinutes(2);
    private static final int TITLE_MAX = 60;

    private final ChatClient chatClient;
    private final SystemPrompt systemPrompt;
    private final ConversationService conversations;
    private final ConversationRepository conversationRepository;
    private final MessageRepository messages;
    private final HistoryBuilder historyBuilder;
    private final ChatRateLimiter rateLimiter;
    private final CatalogTools catalogTools;
    private final KnowledgeTools knowledgeTools;
    private final AdvisorTools advisorTools;
    private final PromotionTools promotionTools;
    private final ChatbotProperties props;
    /** userId đang có lượt trả lời dở. */
    private final Set<Long> inFlight = ConcurrentHashMap.newKeySet();

    public ChatStreamService(ChatClient chatClient, SystemPrompt systemPrompt, ConversationService conversations,
                             ConversationRepository conversationRepository, MessageRepository messages,
                             HistoryBuilder historyBuilder, ChatRateLimiter rateLimiter, CatalogTools catalogTools,
                             KnowledgeTools knowledgeTools, AdvisorTools advisorTools, PromotionTools promotionTools,
                             ChatbotProperties props) {
        this.chatClient = chatClient;
        this.systemPrompt = systemPrompt;
        this.conversations = conversations;
        this.conversationRepository = conversationRepository;
        this.messages = messages;
        this.historyBuilder = historyBuilder;
        this.rateLimiter = rateLimiter;
        this.catalogTools = catalogTools;
        this.knowledgeTools = knowledgeTools;
        this.advisorTools = advisorTools;
        this.promotionTools = promotionTools;
        this.props = props;
    }

    public SseEmitter send(long userId, UUID conversationId, String rawContent) {
        String content = rawContent == null ? "" : rawContent.strip();
        int max = props.chatbot().messageMaxLength();
        if (content.isEmpty() || content.length() > max) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, ErrorCode.VALIDATION_ERROR.getMessage(),
                    Map.of("fieldErrors", Map.of("content", content.isEmpty()
                            ? "Vui lòng nhập nội dung." : "Tin nhắn tối đa " + max + " ký tự.")));
        }
        var conversation = conversations.requireOwned(userId, conversationId);
        rateLimiter.check(userId);
        if (!inFlight.add(userId)) {
            throw new BusinessException(ErrorCode.CHAT_BUSY);
        }
        Turn turn = null;
        try {
            List<Message> history = historyBuilder.build(conversationId);
            MessageResponse question = messages.insert(
                    new NewMessage(conversationId, ChatRole.USER, content, List.of(), List.of(), null, null));
            conversationRepository.touch(conversationId,
                    TextUtil.truncate(content.replaceAll("\\s+", " "), TITLE_MAX));
            turn = new Turn(userId, conversationId, question.id(),
                    ConversationRepository.DEFAULT_TITLE.equals(conversation.title()));
            turn.start(history, content);
            return turn.emitter;
        } catch (RuntimeException e) {
            if (turn == null) {
                inFlight.remove(userId);
            } else {
                turn.abort(false);
            }
            throw e;
        }
    }

    /** Một lượt hỏi–đáp: chỉ một trong ba kết thúc (xong / lỗi / huỷ) được chạy, nhờ cờ `finished`. */
    private final class Turn {
        private final long userId;
        private final UUID conversationId;
        private final long questionId;
        private final boolean questionSetTitle;
        private final SseEmitter emitter = new SseEmitter(STREAM_TIMEOUT.toMillis());
        private final ToolSession session = new ToolSession(props.chatbot().maxToolCalls());
        private final StringBuilder answer = new StringBuilder();
        private final AtomicReference<Usage> usage = new AtomicReference<>();
        private final AtomicReference<Disposable> subscription = new AtomicReference<>();
        private final AtomicBoolean finished = new AtomicBoolean(false);

        Turn(long userId, UUID conversationId, long questionId, boolean questionSetTitle) {
            this.userId = userId;
            this.conversationId = conversationId;
            this.questionId = questionId;
            this.questionSetTitle = questionSetTitle;
        }

        void start(List<Message> history, String content) {
            // Client đóng kết nối (bấm Dừng, đóng tab) → huỷ gọi model, không lưu gì
            emitter.onCompletion(() -> abort(false));
            emitter.onError(e -> abort(false));
            emitter.onTimeout(() -> abort(true));
            Disposable d = chatClient.prompt()
                    .system(systemPrompt.render())
                    .messages(history)
                    .user(content)
                    .tools(catalogTools, knowledgeTools, advisorTools, promotionTools)
                    .toolContext(Map.of(ToolSession.CONTEXT_KEY, session))
                    .stream()
                    .chatResponse()
                    .subscribe(this::onChunk,
                            error -> {
                                log.warn("Gọi model lỗi (hội thoại {}): {}", conversationId, error.toString());
                                abort(true);
                            },
                            this::complete);
            subscription.set(d);
            if (finished.get()) {
                d.dispose();
            }
        }

        private void onChunk(ChatResponse response) {
            if (finished.get()) {
                return;
            }
            if (response.getMetadata() != null && response.getMetadata().getUsage() != null
                    && response.getMetadata().getUsage().getPromptTokens() != null
                    && response.getMetadata().getUsage().getPromptTokens() > 0) {
                usage.set(response.getMetadata().getUsage());
            }
            if (response.getResult() == null || response.getResult().getOutput() == null) {
                return;
            }
            String text = response.getResult().getOutput().getText();
            if (text == null || text.isEmpty()) {
                return;
            }
            answer.append(text);
            if (!ChatStreamService.send(emitter, "delta", Map.of("text", text))) {
                abort(false);
            }
        }

        private void complete() {
            String text = answer.toString();
            if (text.isBlank()) {
                abort(true);
                return;
            }
            if (!finished.compareAndSet(false, true)) {
                return;
            }
            try {
                Usage u = usage.get();
                var cards = session.cards(text);
                var sources = session.sources();
                MessageResponse saved;
                try {
                    saved = messages.insert(new NewMessage(conversationId, ChatRole.ASSISTANT, text, cards, sources,
                            u == null ? null : u.getPromptTokens(), u == null ? null : u.getCompletionTokens()));
                } catch (RuntimeException e) {
                    // Hội thoại vừa bị xoá giữa chừng, DB lỗi...
                    log.warn("Lưu câu trả lời lỗi (hội thoại {}): {}", conversationId, e.toString());
                    rollbackQuestion();
                    sendError();
                    return;
                }
                conversationRepository.touch(conversationId, ConversationRepository.DEFAULT_TITLE);
                ChatStreamService.send(emitter, "cards", cards);
                ChatStreamService.send(emitter, "sources", sources);
                Map<String, Object> done = new LinkedHashMap<>();
                done.put("messageId", saved.id());
                done.put("promptTokens", u == null ? null : u.getPromptTokens());
                done.put("completionTokens", u == null ? null : u.getCompletionTokens());
                ChatStreamService.send(emitter, "done", done);
                emitter.complete();
            } finally {
                inFlight.remove(userId);
            }
        }

        /**
         * Kết thúc không có câu trả lời: huỷ gọi model, xoá câu hỏi. `notify` = còn báo lỗi được cho client (model
         * lỗi, quá giờ); false khi client đã đóng kết nối.
         */
        void abort(boolean notify) {
            if (!finished.compareAndSet(false, true)) {
                return;
            }
            try {
                Disposable d = subscription.get();
                if (d != null) {
                    d.dispose();
                }
                rollbackQuestion();
                if (notify) {
                    sendError();
                } else {
                    log.debug("Khách huỷ lượt hỏi (hội thoại {})", conversationId);
                }
            } finally {
                inFlight.remove(userId);
            }
        }

        private void rollbackQuestion() {
            try {
                messages.delete(questionId);
                if (questionSetTitle) {
                    conversationRepository.resetTitle(conversationId);
                }
            } catch (RuntimeException e) {
                log.warn("Không xoá được câu hỏi {} (hội thoại {}): {}", questionId, conversationId, e.toString());
            }
        }

        private void sendError() {
            ChatStreamService.send(emitter, "error", Map.of("errorCode", ErrorCode.AI_UNAVAILABLE.name(),
                    "message", ErrorCode.AI_UNAVAILABLE.getMessage()));
            try {
                emitter.complete();
            } catch (IllegalStateException ignored) {
                // emitter đã kết thúc
            }
        }
    }

    /** false = client đã đóng kết nối. */
    private static boolean send(SseEmitter emitter, String event, Object data) {
        try {
            emitter.send(SseEmitter.event().name(event).data(data, MediaType.APPLICATION_JSON));
            return true;
        } catch (IOException | IllegalStateException e) {
            log.debug("Không gửi được sự kiện {}: {}", event, e.getMessage());
            return false;
        }
    }
}
