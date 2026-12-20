import type { MouseEvent } from "react";
import Link from "next/link";

interface Props {
  page: number;
  pages: number;
  /** Địa chỉ của trang n — link thật nên mở tab mới / sao chép link đều được. */
  href: (n: number) => string;
  /** Có thì bấm thường sẽ gọi hàm này (danh sách đã có sẵn ở client); không có thì chuyển trang bình thường. */
  onGo?: (n: number) => void;
  total: number;
  pageSize: number;
  /** Đơn vị đếm trong dòng tổng: "sản phẩm", "combo", "bài viết". */
  unit: string;
}

/** Các số trang cần hiện; `null` = dấu "…". Luôn có trang đầu, trang cuối và lân cận trang đang xem. */
function pageItems(page: number, pages: number): (number | null)[] {
  if (pages <= 7) return Array.from({ length: pages }, (_, i) => i + 1);
  const keep = [1, page - 1, page, page + 1, pages].filter((n) => n >= 1 && n <= pages);
  const sorted = Array.from(new Set(keep)).sort((a, b) => a - b);
  return sorted.flatMap((n, i) => (i > 0 && n - sorted[i - 1] > 1 ? [null, n] : [n]));
}

/** Thanh phân trang dùng chung của cửa hàng (danh mục, thương hiệu, combo, khuyến mãi, bài viết). */
export function Pagination({ page, pages, href, onGo, total, pageSize, unit }: Props) {
  if (pages <= 1) return null;
  const link = (n: number, label: React.ReactNode, aria: string, className = "") => (
    <Link
      href={href(n)}
      prefetch={false}
      className={className}
      aria-label={aria}
      onClick={(e: MouseEvent<HTMLAnchorElement>) => {
        if (!onGo || e.ctrlKey || e.metaKey || e.shiftKey) return;
        e.preventDefault();
        onGo(n);
      }}
    >
      {label}
    </Link>
  );
  return (
    <nav className="cv-pager" aria-label="Phân trang">
      <ul>
        {page > 1 && <li>{link(page - 1, "‹ Trước", "Trang trước", "wide")}</li>}
        {pageItems(page, pages).map((n, i) => (
          <li key={n ?? `gap-${i}`}>
            {n === null ? <span className="gap">…</span> : n === page ? <span className="current" aria-current="page">{n}</span> : link(n, n, `Trang ${n}`)}
          </li>
        ))}
        {page < pages && <li>{link(page + 1, "Sau ›", "Trang sau", "wide")}</li>}
      </ul>
      <p>
        Hiện {(page - 1) * pageSize + 1}–{Math.min(page * pageSize, total)} trong {total.toLocaleString("vi-VN")} {unit}
      </p>
    </nav>
  );
}
