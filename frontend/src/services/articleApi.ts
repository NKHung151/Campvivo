import { cache } from "react";
import type { ArticleSummary } from "@/types/api/catalog";
import type { ArticleCategory, Page } from "@/types/api/common";
import type { ArticleDetail } from "@/types/api/article";
import { isApiError } from "@/services/apiError";
import { serverGet, serverGetPage } from "@/services/serverApi";

/**
 * Bài viết public (FR-21a, api.md mục 4.3) — gọi từ server component. Chỉ bài đã xuất bản, mới nhất trước.
 * Không cache: admin đăng / gỡ bài là cửa hàng thấy ngay.
 */

export const ARTICLES_PER_PAGE = 9;

export function listArticles(query: { category?: ArticleCategory; page?: number; limit?: number }): Promise<Page<ArticleSummary>> {
  const params: Record<string, string | number> = { page: query.page ?? 1, limit: query.limit ?? ARTICLES_PER_PAGE };
  if (query.category) params.category = query.category;
  return serverGetPage<ArticleSummary>("/articles", { params });
}

/** Mấy bài mới nhất (menu, trang chủ, "bài cùng loại"); lỗi API → mảng rỗng để không làm hỏng cả trang. */
export async function latestArticles(limit: number, category?: ArticleCategory): Promise<ArticleSummary[]> {
  try {
    return (await listArticles({ category, page: 1, limit })).data;
  } catch {
    return [];
  }
}

/** Chi tiết bài đã xuất bản; không có / bài nháp → null (trang trả 404). */
export const getArticleDetail = cache(async (slug: string): Promise<ArticleDetail | null> => {
  if (!/^[a-z0-9-]+$/.test(slug)) return null;
  try {
    return await serverGet<ArticleDetail>(`/articles/${slug}`);
  } catch (e) {
    if (isApiError(e) && e.status === 404) return null;
    throw e;
  }
});

/** Mọi trang thông tin / chính sách đã xuất bản (loại PAGE — D-50), cho trang tổng hợp và cột trái. Lỗi → mảng rỗng. */
export const listInfoPages = cache(async (): Promise<ArticleSummary[]> => {
  try {
    return (await listArticles({ category: "PAGE", page: 1, limit: 50 })).data;
  } catch {
    return [];
  }
});
