import { ALL_ARTICLE_CATEGORIES, ARTICLE_CATEGORY as SHARED } from "@/lib/articles";
import type { ArticleCategory } from "@/types/api/common";

type Label = { label: string; page: string; hint: string; color: string };

/** Tên 3 loại bài cho admin — lấy từ lib/articles (dùng chung với cửa hàng). `page`: trang danh sách trên cửa hàng. */
export const ARTICLE_CATEGORY: Record<ArticleCategory, Label> = {
  GUIDE: { ...SHARED.GUIDE, page: SHARED.GUIDE.path },
  BLOG: { ...SHARED.BLOG, page: SHARED.BLOG.path },
  JOURNAL: { ...SHARED.JOURNAL, page: SHARED.JOURNAL.path },
  PAGE: { ...SHARED.PAGE, page: SHARED.PAGE.path },
};

/** Admin chọn được cả 4 loại (3 loại kiến thức + trang thông tin). */
export const ARTICLE_CATEGORIES = ALL_ARTICLE_CATEGORIES;

export const fmtDate = (iso: string | null) =>
  iso ? new Date(iso).toLocaleDateString("vi-VN", { day: "2-digit", month: "2-digit", year: "numeric" }) : "—";

export const fmtDateTime = (iso: string | null) =>
  iso
    ? new Date(iso).toLocaleString("vi-VN", { day: "2-digit", month: "2-digit", year: "numeric", hour: "2-digit", minute: "2-digit" })
    : "—";
