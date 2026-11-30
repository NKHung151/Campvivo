import Link from "next/link";
import { comboHref, productHref, vnd } from "@/lib/format";
import type { ChatCard, ChatRole, ChatSource } from "@/types/api/chatbot";
import { formatMessage } from "./formatMessage";

/** Một tin nhắn trong khung chat: chữ + thẻ sản phẩm/combo + nguồn tài liệu (dữ liệu thẻ lấy từ DB, không từ chữ). */
export function ChatMessageView({
  role,
  content,
  cards = [],
  sources = [],
  streaming = false,
}: {
  role: ChatRole;
  content: string;
  cards?: ChatCard[];
  sources?: ChatSource[];
  streaming?: boolean;
}) {
  if (role === "USER") {
    return (
      <div className="cv-bot-msg is-user">
        <div className="cv-bot-bubble">{content}</div>
      </div>
    );
  }
  return (
    <div className="cv-bot-msg is-bot">
      <div className="cv-bot-bubble" aria-live={streaming ? "polite" : undefined}>
        {content ? formatMessage(content) : <TypingDots />}
        {streaming && content && <span className="cv-bot-caret" aria-hidden />}
      </div>
      {cards.length > 0 && (
        <div className="cv-bot-cards">
          {cards.map((c) => (
            <CardView key={`${c.type}-${c.id}`} card={c} />
          ))}
        </div>
      )}
      {sources.length > 0 && (
        <div className="cv-bot-sources">
          <span>Nguồn:</span>
          {sources.map((s) => (
            <span key={`${s.documentId}-${s.page}`} className="cv-bot-source">
              {s.title}
              {s.page !== null ? `, tr. ${s.page}` : ""}
            </span>
          ))}
        </div>
      )}
    </div>
  );
}

function CardView({ card }: { card: ChatCard }) {
  const href = card.type === "COMBO" ? comboHref(card.slug) : productHref(card.slug);
  return (
    <Link href={href} className="cv-bot-card">
      {card.primaryImageUrl ? (
        // eslint-disable-next-line @next/next/no-img-element
        <img src={card.primaryImageUrl} alt="" loading="lazy" />
      ) : (
        <span className="cv-bot-card-noimg" aria-hidden />
      )}
      <span className="cv-bot-card-body">
        {card.type === "COMBO" && <span className="cv-bot-card-badge">Combo</span>}
        <span className="cv-bot-card-name">{card.name}</span>
        <span className="cv-bot-card-price">
          {card.originalPrice != null && card.originalPrice > card.price && (
            <del className="cv-bot-card-old">{vnd(card.originalPrice, "đ")}</del>
          )}
          {vnd(card.price, "đ")}
          {card.suggestedQuantity !== null && card.suggestedQuantity > 1 && <span> × {card.suggestedQuantity}</span>}
        </span>
        {card.note && <span className="cv-bot-card-note">{card.note}</span>}
        {card.availableQuantity <= 0 && <span className="cv-bot-card-out">Tạm hết hàng</span>}
      </span>
    </Link>
  );
}

function TypingDots() {
  return (
    <span className="cv-bot-typing" aria-label="Trợ lý đang trả lời">
      <i />
      <i />
      <i />
    </span>
  );
}
