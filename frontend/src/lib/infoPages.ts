import type { ArticleSummary } from "@/types/api/catalog";

/**
 * Nhóm các trang thông tin trên trang tổng hợp /pages (D-50). Trang admin mới tạo mà slug không có ở đây → nhóm "Thông tin khác".
 * Slug giữ như link footer cũ.
 */
export const INFO_PAGE_GROUPS: { title: string; slugs: string[] }[] = [
  {
    title: "Mua hàng",
    slugs: ["dat-hang-tai-campvivo-vn", "chinh-sach-thanh-toan", "giao-va-nhan-hang-campvivo-vn"],
  },
  {
    title: "Đổi trả & quyền lợi",
    slugs: ["chinh-sach-doi-tra-hang-tai-campvivo-vn", "cac-cau-hoi-thuong-gap-tai-campvivo-vn", "dieu-khoan-va-quy-dinh-chung", "bao-mat-thong-tin"],
  },
  {
    title: "Về Campvivo",
    slugs: ["gioi-thieu-ve-campvivo-vn", "he-thong-cua-hang", "ban-hang-doanh-nghiep-tai-campvivo-vn", "co-hoi-viec-lam-tai-campvivo-vn"],
  },
];

/** Slug của vài trang hay được dẫn tới từ chỗ khác (trang sản phẩm, footer). */
export const INFO_SLUG = {
  returns: "chinh-sach-doi-tra-hang-tai-campvivo-vn",
  shipping: "giao-va-nhan-hang-campvivo-vn",
  payment: "chinh-sach-thanh-toan",
  terms: "dieu-khoan-va-quy-dinh-chung",
} as const;

/** Chia trang theo nhóm, giữ thứ tự trong nhóm; nhóm rỗng bị bỏ. */
export function groupInfoPages(pages: ArticleSummary[]): { title: string; pages: ArticleSummary[] }[] {
  const bySlug = new Map(pages.map((p) => [p.slug, p]));
  const used = new Set<string>();
  const groups = INFO_PAGE_GROUPS.map((g) => ({
    title: g.title,
    pages: g.slugs.map((s) => bySlug.get(s)).filter((p): p is ArticleSummary => Boolean(p)),
  }));
  groups.forEach((g) => g.pages.forEach((p) => used.add(p.slug)));
  const rest = pages.filter((p) => !used.has(p.slug));
  if (rest.length) groups.push({ title: "Thông tin khác", pages: rest });
  return groups.filter((g) => g.pages.length > 0);
}
