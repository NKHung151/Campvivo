"use client";

import { usePathname } from "next/navigation";
import { useEffect, useState } from "react";
import { useAuth } from "@/components/features/auth/AuthProvider";
import { getChatbotStatus } from "@/services/chatbotService";
import { ChatPanel } from "./ChatPanel";

/**
 * Nút chat nổi góc phải mọi trang storefront (FR-28, pages.md). Chỉ khách hàng (CUSTOMER) chat được; chưa đăng
 * nhập → mời đăng nhập; nhân viên/admin → ẩn; admin tắt chatbot ở dashboard → ẩn (hỏi lại mỗi lần đổi trang).
 * Quyền và trạng thái bật/tắt thật luôn do chatbot-service kiểm.
 */
export function ChatLauncher() {
  const { status, user } = useAuth();
  const pathname = usePathname();
  const [open, setOpen] = useState(false);
  // Admin tắt chatbot (D-55) → ẩn nút. Không hỏi được (service chưa chạy) thì giữ nút như cũ: lỗi hiện khi gửi tin.
  const [enabled, setEnabled] = useState<boolean | null>(null);

  useEffect(() => {
    let alive = true;
    getChatbotStatus()
      .then((s) => alive && setEnabled(s.enabled))
      .catch(() => alive && setEnabled(true));
    return () => {
      alive = false;
    };
  }, [pathname]);

  if (enabled !== true) return null;
  if (status === "loading" || status === "error") return null;
  if (status === "authenticated" && user?.role !== "CUSTOMER") return null;
  // Đang ở trang đăng nhập/đăng ký thì không chen nút chat
  if (pathname.startsWith("/login") || pathname.startsWith("/register")) return null;

  // Quay lại đúng trang đang xem sau khi đăng nhập
  const goLogin = () => {
    const { pathname: path, search } = window.location;
    window.location.href = `/login?redirect=${encodeURIComponent(path + search)}`;
  };

  return (
    <div className={`cv-bot${open ? " is-open" : ""}`}>
      {open &&
        (status === "authenticated" ? (
          <ChatPanel onClose={() => setOpen(false)} />
        ) : (
          <div className="cv-bot-panel cv-bot-guest" role="dialog" aria-label="Trợ lý Campvivo">
            <header className="cv-bot-head">
              <div className="cv-bot-title">
                <strong>Trợ lý Campvivo</strong>
                <span>Tư vấn đồ dã ngoại, combo, chính sách</span>
              </div>
              <button type="button" className="cv-bot-icon-btn" onClick={() => setOpen(false)} aria-label="Đóng">
                ✕
              </button>
            </header>
            <div className="cv-bot-body cv-bot-welcome">
              <p>Đăng nhập để chat với trợ lý: tìm sản phẩm theo tầm giá, tư vấn combo theo số người và ngân sách.</p>
              <button type="button" className="cv-ui-btn cv-ui-btn--primary" onClick={goLogin}>
                Đăng nhập
              </button>
            </div>
          </div>
        ))}
      <button
        type="button"
        className="cv-bot-launcher"
        onClick={() => setOpen((v) => !v)}
        aria-label={open ? "Đóng trợ lý" : "Mở trợ lý Campvivo"}
        aria-expanded={open}
      >
        {open ? "✕" : "💬"}
        {!open && <span>Hỏi trợ lý</span>}
      </button>
    </div>
  );
}
