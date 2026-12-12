/* eslint-disable @next/next/no-img-element */
import type { ArticleSummary } from "@/types/api/catalog";
import type { ArticleCategory, Pagination } from "@/types/api/common";
import type { ArticleDetail as ArticleDetailData } from "@/types/api/article";
import type { LinkItem } from "@/types/shop";
import { ARTICLE_CATEGORIES, ARTICLE_CATEGORY, KNOWLEDGE_LABEL, articleDate, articleUrl } from "@/lib/articles";
import { SmartLink } from "@/components/ui/SmartLink";
import { DEAD } from "@/lib/dead-link";
import { FavoriteButton } from "@/components/features/favorite/FavoriteButton";

/**
 * Bài viết phía cửa hàng (FR-21a) — dữ liệu từ `GET /articles`, `GET /articles/{slug}` (chỉ bài đã xuất bản).
 * Giữ nguyên khung giao diện cũ (class tour_list / NewsDetail / ServiceDetail của trang news, journal).
 */

function NewsBreadcrumb({ items, extraClass = "" }: { items: LinkItem[]; extraClass?: string }) {
  return (
    <div id="Breadcrumb" className={`container${extraClass}`}>
      <div className="road">
        {items.map((b, i) =>
          i === items.length - 1 ? (
            <span key={b.href + i} className={`lv1${i ? " arrow" : ""}`}>
              {b.name}
            </span>
          ) : (
            <SmartLink key={b.href + i} className={`lv1${i ? " arrow" : ""}`} href={b.href} title={b.name}>
              {b.name}
            </SmartLink>
          ),
        )}
      </div>
    </div>
  );
}

/** Ảnh bài viết; bài chưa có ảnh (không xảy ra với bài đã xuất bản) → khung trống cùng kích thước. */
function Thumb({ src, alt, width }: { src: string | null; alt: string; width: number }) {
  return (
    <div className="khungAnhCrop">
      {src ? <img loading="lazy" alt={alt} width={width} src={src} /> : <span className="cv-article-noimg" aria-hidden="true" />}
    </div>
  );
}

/** Thẻ bài trong lưới danh sách / bài cùng loại / trang chủ. */
export function ArticleCardItem({ a, imgWidth = 300 }: { a: ArticleSummary; imgWidth?: number }) {
  return (
    <SmartLink className="item" href={articleUrl(a.category, a.slug)} title={a.title}>
      <Thumb src={a.thumbnailUrl} alt={a.title} width={imgWidth} />
      <div className="info">
        <h2 className="title">{a.title}</h2>
        <div className="datetime">{articleDate(a.publishedAt)}</div>
        {a.summary && <div className="desc">{a.summary}</div>}
      </div>
    </SmartLink>
  );
}

/** Cột trái: chuyển nhanh giữa 3 loại bài + mấy bài mới nhất. */
function ArticleNav({ current, latest }: { current: ArticleCategory; latest: ArticleSummary[] }) {
  return (
    <div className="tour_col_l cv-article-nav">
      <div className="filterFrame">
        <div className="top">{KNOWLEDGE_LABEL}</div>
        <ul>
          {ARTICLE_CATEGORIES.map((c) => (
            <li key={c}>
              <SmartLink className={`cate${c === current ? " active" : ""}`} href={ARTICLE_CATEGORY[c].path} title={ARTICLE_CATEGORY[c].hint}>
                {ARTICLE_CATEGORY[c].label}
              </SmartLink>
            </li>
          ))}
        </ul>
      </div>
      {latest.length > 0 && (
        <div className="filterFrame">
          <div className="top">Bài mới nhất</div>
          <ul>
            {latest.map((a) => (
              <li key={a.id}>
                <SmartLink className="cv-article-nav-latest" href={articleUrl(a.category, a.slug)} title={a.title}>
                  {a.title}
                </SmartLink>
              </li>
            ))}
          </ul>
        </div>
      )}
    </div>
  );
}

function Pager({ pagination, basePath }: { pagination: Pagination; basePath: string }) {
  const { currentPage: page, totalPages: pages } = pagination;
  if (pages <= 1) return null;
  const pageHref = (n: number) => (n === 1 ? basePath : `${basePath}/page/${n}`);
  return (
    <div className="SplitPages">
      {page > 1 && <SmartLink className="prev" title="Trang trước" href={pageHref(page - 1)} />}
      {Array.from({ length: pages }, (_, i) => i + 1).map((n) =>
        n === page ? (
          <a className="current" key={n} aria-current="page">
            {n}
          </a>
        ) : (
          <SmartLink className="other" href={pageHref(n)} key={n}>
            {String(n)}
          </SmartLink>
        ),
      )}
      {page < pages && <SmartLink className="next" title="Trang sau" href={pageHref(page + 1)} />}
      {page < pages && <SmartLink className="last" title="Trang cuối" href={pageHref(pages)} />}
    </div>
  );
}

/** Trang danh sách một loại bài (phân trang ở server). `intro`: khối giới thiệu riêng (trang Hướng dẫn chọn đồ). */
export function ArticleList({
  category,
  articles,
  pagination,
  latest,
  intro,
}: {
  category: ArticleCategory;
  articles: ArticleSummary[];
  pagination: Pagination;
  latest: ArticleSummary[];
  intro?: React.ReactNode;
}) {
  const meta = ARTICLE_CATEGORY[category];
  return (
    <>
      <NewsBreadcrumb
        items={[
          { name: "Trang chủ", href: "/" },
          { name: KNOWLEDGE_LABEL, href: ARTICLE_CATEGORY[ARTICLE_CATEGORIES[0]].path },
          { name: meta.label, href: meta.path },
        ]}
      />
      {intro}
      <div className="container">
        <div className="tour_heading_1">
          <h1>{meta.label}</h1> <span>({pagination.totalItems.toLocaleString("vi-VN")} bài viết)</span>
        </div>
        <div className="tour_category">
          <ArticleNav current={category} latest={latest} />
          <div className="tour_col_r">
            {articles.length ? (
              <div className="tour_list">
                {articles.map((a) => (
                  <ArticleCardItem a={a} key={a.id} />
                ))}
              </div>
            ) : (
              <p className="cv-empty">Chưa có bài viết nào trong mục này.</p>
            )}
            <Pager pagination={pagination} basePath={meta.path} />
          </div>
        </div>
      </div>
    </>
  );
}

/** Trang chi tiết bài. `wrapperClass`: giao diện NewsDetail (Mẹo, Hướng dẫn) hoặc ServiceDetail (Hành trình). */
export function ArticleDetail({
  a,
  related,
  wrapperClass = "NewsDetail",
}: {
  a: ArticleDetailData;
  related: ArticleSummary[];
  wrapperClass?: string;
}) {
  const meta = ARTICLE_CATEGORY[a.category];
  return (
    <>
      <NewsBreadcrumb
        extraClass=" container2"
        items={[
          { name: "Trang chủ", href: "/" },
          { name: meta.label, href: meta.path },
          { name: a.title, href: articleUrl(a.category, a.slug) },
        ]}
      />
      <div className={wrapperClass}>
        <div className="container container2">
          <h1 className="title">{a.title}</h1>
          <div className="totalview cv-article-meta">
            <span>Ngày đăng {articleDate(a.publishedAt)}</span>
            {a.authorName && <span> · {a.authorName}</span>}
            <span className="cv-article-fav">
              <FavoriteButton item={{ type: "ARTICLE", id: a.id }} />
            </span>
          </div>
          {a.summary && <p className="cv-article-summary">{a.summary}</p>}
          {a.thumbnailUrl && <img className="cv-article-cover" src={a.thumbnailUrl} alt={a.title} />}
          <div className="contentview TextSize" dangerouslySetInnerHTML={{ __html: a.content }} />
          <div id="CommonAddthisNewsDetail">
            <span>Chia sẻ bài viết:</span>
            <a rel="noreferrer" href={DEAD} data-dead="" className="share_bt facebook">
              <svg width="16" height="16" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true">
                <path d="M14 9V7c0-.8.5-1 1-1h2V3h-3c-2.8 0-4 1.9-4 4v2H8v3h2v9h4v-9h3l.5-3H14z" />
              </svg>
            </a>
            <a rel="noreferrer" href={DEAD} data-dead="" className="share_bt twitter">
              <svg width="16" height="16" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true">
                <path d="M18 3h3l-7 8 8 10h-6l-5-6-5 6H3l7-8L2 3h6l4 5z" />
              </svg>
            </a>
            <div className="cb" />
          </div>
          {related.length > 0 && (
            <div id="SubNewsOtherItems">
              <div className="head">Bài cùng mục {meta.label}</div>
              <div className="tour_list">
                {related.map((r) => (
                  <ArticleCardItem a={r} imgWidth={250} key={r.id} />
                ))}
              </div>
            </div>
          )}
        </div>
      </div>
    </>
  );
}

/** Khối "Kiến thức outdoor" ở trang chủ: mấy bài mới nhất của cả 3 loại. Chưa có bài nào → không hiện. */
export function HomeKnowledge({ articles }: { articles: ArticleSummary[] }) {
  if (!articles.length) return null;
  return (
    <section className="cv-home-knowledge" aria-labelledby="cv-home-knowledge-title">
      <div className="cv-home-knowledge-head">
        <h2 className="heading" id="cv-home-knowledge-title">
          {KNOWLEDGE_LABEL} outdoor
        </h2>
        <nav className="cv-home-knowledge-cats" aria-label={KNOWLEDGE_LABEL}>
          {ARTICLE_CATEGORIES.map((c) => (
            <SmartLink key={c} href={ARTICLE_CATEGORY[c].path} title={ARTICLE_CATEGORY[c].hint}>
              {ARTICLE_CATEGORY[c].label}
            </SmartLink>
          ))}
        </nav>
      </div>
      <div className="cv-home-knowledge-list">
        {articles.map((a) => (
          <KnowledgeCard a={a} key={a.id} />
        ))}
      </div>
    </section>
  );
}

/** Thẻ bài gọn (ảnh, loại, tiêu đề, tóm tắt) — trang chủ và tab "Bài viết" của danh sách yêu thích. */
export function KnowledgeCard({ a }: { a: ArticleSummary }) {
  return (
    <SmartLink className="cv-home-knowledge-item" href={articleUrl(a.category, a.slug)} title={a.title}>
      <span className="cv-home-knowledge-img">
        {a.thumbnailUrl ? <img loading="lazy" alt={a.title} width={300} src={a.thumbnailUrl} /> : <span className="cv-article-noimg" aria-hidden="true" />}
      </span>
      <span className="cv-home-knowledge-cat">{ARTICLE_CATEGORY[a.category].label}</span>
      <span className="cv-home-knowledge-title">{a.title}</span>
      {a.summary && <span className="cv-home-knowledge-desc">{a.summary}</span>}
    </SmartLink>
  );
}
