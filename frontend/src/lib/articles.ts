import type { ArticleCategory } from "@/types/api/common";

/**
 * 3 loại bài viết (D-16) — tên hiển thị, trang danh sách, mô tả ngắn. Dùng chung cho cửa hàng và admin;
 * đổi tên chỉ cần sửa ở đây.
 */
export const ARTICLE_CATEGORY: Record<
  ArticleCategory,
  { label: string; path: string; hint: string; color: string }
> = {
  GUIDE: {
    label: "Hướng dẫn chọn đồ",
    path: "/guides",
    hint: "Chọn và dùng đúng từng loại trang bị: lều, túi ngủ, balo, giày, áo phao…",
    color: "gold",
  },
  BLOG: {
    label: "Mẹo & kinh nghiệm",
    path: "/blog",
    hint: "Mẹo cắm trại, leo núi, kỹ năng an toàn và bảo quản đồ",
    color: "green",
  },
  JOURNAL: {
    label: "Hành trình",
    path: "/journal",
    hint: "Điểm đến, cung trekking và câu chuyện chuyến đi",
    color: "geekblue",
  },
  // Trang thông tin, chính sách (D-50) — không nằm trong mục "Kiến thức", hiện ở /pages
  PAGE: {
    label: "Trang thông tin",
    path: "/pages",
    hint: "Giới thiệu, chính sách đổi trả, giao hàng, thanh toán, câu hỏi thường gặp",
    color: "purple",
  },
};

/** 3 loại bài KIẾN THỨC, theo thứ tự hiển thị: Hướng dẫn chọn đồ → Mẹo & kinh nghiệm → Hành trình. */
export const ARTICLE_CATEGORIES: ArticleCategory[] = ["GUIDE", "BLOG", "JOURNAL"];

/** Mọi loại bài (admin chọn khi viết): 3 loại kiến thức + trang thông tin. */
export const ALL_ARTICLE_CATEGORIES: ArticleCategory[] = [...ARTICLE_CATEGORIES, "PAGE"];

/** Tên mục chung của trang thông tin trên header / footer. */
export const INFO_PAGES_LABEL = "Hỗ trợ & chính sách";

/** Tên mục chung của 3 loại bài trên menu, footer, trang chủ. */
export const KNOWLEDGE_LABEL = "Kiến thức";

/** Đường dẫn chi tiết bài theo loại: /guides/…, /blog/…, /journal/…, trang thông tin /pages/… */
export const articleUrl = (category: ArticleCategory, slug: string) => `${ARTICLE_CATEGORY[category].path}/${slug}`;

/** "2026-12-04T07:31:29Z" → "04/12/2026" (giờ Việt Nam). */
export const articleDate = (iso: string | null | undefined) =>
  iso ? new Date(iso).toLocaleDateString("vi-VN", { day: "2-digit", month: "2-digit", year: "numeric", timeZone: "Asia/Ho_Chi_Minh" }) : "";
