import type { LinkItem } from "@/types/shop";
import { SmartLink } from "@/components/ui/SmartLink";

/** `current`: tên trang đang xem, thêm cuối đường dẫn dạng chữ (không phải link). */
export function Breadcrumb({ items, current }: { items: LinkItem[]; current?: string }) {
  return (
    <nav id="Breadcrumb" aria-label="Breadcrumb">
      <ol className="road">
        {items.map((b, i) => (
          <li key={b.href + i}>
            <SmartLink className={`lv1${i ? " arrow" : ""}`} href={b.href} title={b.name}>
              {b.name}
            </SmartLink>
          </li>
        ))}
        {current && (
          <li>
            <span className={`lv1 cv-crumb-current${items.length ? " arrow" : ""}`} aria-current="page">
              {current}
            </span>
          </li>
        )}
      </ol>
    </nav>
  );
}
