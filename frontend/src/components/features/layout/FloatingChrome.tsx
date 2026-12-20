"use client";

import { useEffect } from "react";
import { useShop } from "@/components/features/shop/ShopProvider";
import { CALL_HTML, ZALO_ICON_HTML } from "@/components/features/layout/widget-html";
import { ZALO_URL } from "@/lib/contact";

/** Floating call/Zalo buttons + the small confirmation toast used by mocked actions. */
export function FloatingChrome() {
  const { toast } = useShop();

  // Dead links (dead-link.ts), including ones inside article/product HTML: do nothing on click.
  useEffect(() => {
    const onClick = (e: MouseEvent) => {
      if ((e.target as Element | null)?.closest?.("a[data-dead]")) e.preventDefault();
    };
    document.addEventListener("click", onClick, true);
    return () => document.removeEventListener("click", onClick, true);
  }, []);

  return (
    <>
      <div className="cv-widget">
        <span dangerouslySetInnerHTML={{ __html: CALL_HTML }} />
        {ZALO_URL && (
          <a
            href={ZALO_URL}
            target="_blank"
            rel="noopener noreferrer"
            title="Nhắn tin Zalo với Campvivo"
            aria-label="Nhắn tin Zalo với Campvivo"
            dangerouslySetInnerHTML={{ __html: ZALO_ICON_HTML }}
          />
        )}
      </div>
      {toast && (
        <div className="cv-toast" role="status">
          {toast}
        </div>
      )}
    </>
  );
}
