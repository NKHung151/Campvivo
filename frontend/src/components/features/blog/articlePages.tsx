import type { Metadata } from "next";
import { notFound } from "next/navigation";
import { Shell } from "@/components/features/layout/Shell";
import { ArticleDetail, ArticleList } from "@/components/features/blog/News";
import { ARTICLE_CATEGORY } from "@/lib/articles";
import { ARTICLES_PER_PAGE, getArticleDetail, latestArticles, listArticles } from "@/services/articleApi";
import type { ArticleCategory } from "@/types/api/common";

/**
 * Dựng trang danh sách / chi tiết bài viết cho một loại (dùng chung cho /blog, /journal, /guides).
 * `/journal` dùng giao diện trang journal, hai loại còn lại dùng giao diện news.
 */

const shellPage = (c: ArticleCategory) => (c === "JOURNAL" ? "journal" : "news");

/** "2" → 2; số trang sai → 404. */
export function parsePage(raw: string): number {
  const page = Number(raw);
  if (!/^\d+$/.test(raw) || !Number.isInteger(page) || page < 1) notFound();
  return page;
}

export function listMetadata(category: ArticleCategory, page = 1): Metadata {
  const label = ARTICLE_CATEGORY[category].label;
  return { title: `${label}${page > 1 ? ` - Trang ${page}` : ""} | Campvivo`, description: ARTICLE_CATEGORY[category].hint };
}

/** Trạng thái lỗi: API bài viết không trả lời được (backend tắt, lỗi mạng) — không để trang 500 trắng. */
function LoadError({ category }: { category: ArticleCategory }) {
  return (
    <Shell page={shellPage(category)}>
      <div className="container cv-article-error">
        <h1>{ARTICLE_CATEGORY[category].label}</h1>
        <p className="cv-empty">Không tải được bài viết lúc này. Vui lòng tải lại trang sau ít phút.</p>
      </div>
    </Shell>
  );
}

export async function ArticleListPage({ category, page, intro }: { category: ArticleCategory; page: number; intro?: React.ReactNode }) {
  let res;
  try {
    res = await listArticles({ category, page, limit: ARTICLES_PER_PAGE });
  } catch {
    return <LoadError category={category} />;
  }
  const latest = await latestArticles(5);
  // Trang vượt quá số trang hiện có → 404 (trang 1 luôn hiện, kể cả khi chưa có bài)
  if (page > 1 && page > res.pagination.totalPages) notFound();
  return (
    <Shell page={shellPage(category)}>
      <ArticleList category={category} articles={res.data} pagination={res.pagination} latest={latest} intro={intro} />
    </Shell>
  );
}

export async function detailMetadata(category: ArticleCategory, slug: string): Promise<Metadata> {
  const a = await getArticleDetail(decodeURIComponent(slug)).catch(() => null);
  if (!a || a.category !== category) return {};
  return { title: `${a.title} | Campvivo`, description: a.summary ?? undefined };
}

export async function ArticleDetailPage({ category, slug }: { category: ArticleCategory; slug: string }) {
  let a;
  try {
    a = await getArticleDetail(decodeURIComponent(slug));
  } catch {
    return <LoadError category={category} />;
  }
  // Bài không có, chưa đăng, hoặc thuộc loại khác (link /blog/… cho bài Hành trình) → 404
  if (!a || a.category !== category) notFound();
  const related = (await latestArticles(4, category)).filter((r) => r.id !== a.id).slice(0, 3);
  return (
    <Shell page={shellPage(category)}>
      <ArticleDetail a={a} related={related} wrapperClass={category === "JOURNAL" ? "ServiceDetail" : "NewsDetail"} />
    </Shell>
  );
}
