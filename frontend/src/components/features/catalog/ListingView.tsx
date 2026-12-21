"use client";
/* eslint-disable @next/next/no-img-element -- catalogue imagery is served as-is */

import { useMemo, useRef, useState } from "react";
import { usePathname, useSearchParams } from "next/navigation";
import type { LinkItem, ProductCard } from "@/types/shop";
import { applyFilters, buildGroups, discountPct, readSelected, type FilterGroupKey } from "@/lib/listingFilters";
import { FilterGroupBox } from "@/components/features/catalog/FilterGroupBox";
import { GridCard } from "@/components/features/catalog/ProductCard";
import { Pagination } from "@/components/ui/Pagination";
import { SmartLink } from "@/components/ui/SmartLink";
import { Breadcrumb } from "@/components/features/layout/Breadcrumb";
import { CompareBar, useCompare } from "@/components/features/catalog/Compare";

/** Thứ tự mặc định (không có `?sort`) là mới nhất trước — đúng thứ tự API trả về. */
const SORTS = [
  { key: "", label: "Mới nhất" },
  { key: "price", label: "Giá thấp đến cao" },
  { key: "price-desc", label: "Giá cao đến thấp" },
  { key: "discount", label: "Giảm giá" },
];

/** Số sản phẩm mỗi trang — chia hết cho 2, 3 và 4 cột nên hàng cuối của trang đầy không bị lẻ. */
const PAGE_SIZE = 24;

export interface ListingProps {
  title: string;
  breadcrumbs: LinkItem[];
  intro: string | null;
  sideCats: LinkItem[];
  guide: string | null;
  products: ProductCard[];
  bottomHtml: string | null;
  showTitleGroup?: boolean;
  tabs?: { products: string; articles: string | null } | null;
  emptyText?: string;
  /** Brand pages don't show the compare widget. */
  enableCompare?: boolean;
  /** Brand pages render the grid in #BrandCategory instead of #ProductCategory. */
  gridId?: string;
  /** Tiêu đề khối liên kết bên trái (mặc định "Danh mục"). */
  sideTitle?: string;
  /** Hiện nhóm lọc "Thương hiệu" (trang của một hãng và combo thì không cần). */
  brandFilter?: boolean;
  /** Tên trang hiện cuối đường dẫn, bỏ tiêu đề lớn (trang danh mục DB). */
  titleInBreadcrumb?: boolean;
  /** Đơn vị đếm ở thanh phân trang (mặc định "sản phẩm"). */
  unit?: string;
}

/**
 * Trang danh sách dùng chung (danh mục, thương hiệu, combo, khuyến mãi): cột lọc trái + lưới + phân trang.
 * Lọc / sắp xếp / số trang nằm trên URL (`?brand=&price=&sale=1&stock=1&sort=&page=`) để F5, quay lại và gửi link vẫn giữ;
 * lọc chạy ở client trên danh sách đã tải nên đổi URL bằng History API, không gọi lại server.
 */
export function ListingView(props: ListingProps) {
  const { title, breadcrumbs, intro, sideCats, guide, products, bottomHtml } = props;
  const [open, setOpen] = useState<Record<string, boolean>>({});
  const [swatchImg, setSwatchImg] = useState<Record<string, string>>({});
  const compare = useCompare();
  /** Đường dẫn trang hiện tại — tô đậm mục đang xem trong khối "Danh mục". */
  const rawPath = usePathname() ?? "";
  const pathname = decodeURIComponent(rawPath);
  const params = useSearchParams();
  const category = params.get("category");
  const here = category ? `${pathname}?category=${category}` : pathname;

  const sort = SORTS.some((s) => s.key === params.get("sort")) ? params.get("sort")! : "";
  const query = params.toString();
  const selected = useMemo(() => readSelected(new URLSearchParams(query), products), [query, products]);
  const groups = useMemo(() => buildGroups(products, selected, Boolean(props.brandFilter)), [products, selected, props.brandFilter]);

  const urlWith = (change: (p: URLSearchParams) => void) => {
    const p = new URLSearchParams(query);
    change(p);
    const q = p.toString();
    return q ? `${rawPath}?${q}` : rawPath;
  };
  const topRef = useRef<HTMLDivElement>(null);
  /** Đang ở giữa / cuối danh sách thì về đầu danh sách (kết quả mới ngắn hơn sẽ không để khách kẹt ở chân trang); đang ở trên thì đứng yên. */
  const backToTop = () => {
    const el = topRef.current;
    if (el && el.getBoundingClientRect().top < 0) el.scrollIntoView({ block: "start" });
  };
  /** Đổi lọc / sắp xếp: về trang 1 và thay URL tại chỗ (nút quay lại không phải lùi qua từng ô đã tích). */
  const replace = (change: (p: URLSearchParams) => void) => {
    const url = urlWith((p) => {
      p.delete("page");
      change(p);
    });
    window.history.replaceState(null, "", url);
    backToTop();
  };
  /** Màn hẹp: cột lọc gập lại sau nút "Bộ lọc". */
  const [showFilters, setShowFilters] = useState(false);

  const list = useMemo(() => {
    const by = applyFilters(products, selected);
    if (sort === "price") by.sort((a, b) => (a.price ?? 0) - (b.price ?? 0));
    if (sort === "price-desc") by.sort((a, b) => (b.price ?? 0) - (a.price ?? 0));
    if (sort === "discount") by.sort((a, b) => discountPct(b) - discountPct(a));
    return by;
  }, [products, selected, sort]);

  const pages = Math.max(1, Math.ceil(list.length / PAGE_SIZE));
  // ?page sai hoặc vượt quá → kéo về trang hợp lệ gần nhất
  const page = Math.min(pages, Math.max(1, Math.floor(Number(params.get("page"))) || 1));
  const shown = list.slice((page - 1) * PAGE_SIZE, page * PAGE_SIZE);
  const pageHref = (n: number) => urlWith((p) => (n > 1 ? p.set("page", String(n)) : p.delete("page")));
  const goTo = (n: number) => {
    window.history.pushState(null, "", pageHref(n));
    backToTop();
  };

  const toggle = (key: FilterGroupKey, value: string) =>
    replace((p) => {
      p.delete(key);
      const cur = selected[key];
      (cur.includes(value) ? cur.filter((v) => v !== value) : [...cur, value]).forEach((v) => p.append(key, v));
    });
  const clearFilters = () => replace((p) => (Object.keys(selected) as FilterGroupKey[]).forEach((k) => p.delete(k)));

  const filterCount = Object.values(selected).flat().length;

  const sortLabel = SORTS.find((s) => s.key === sort)?.label;

  const cards = shown.map((p) => (
    <GridCard
      key={p.slug}
      p={p}
      comparing={compare.has(p.slug)}
      onCompare={props.enableCompare === false ? undefined : compare.toggle}
      activeImg={swatchImg[p.slug]}
      onSwatch={(img) => setSwatchImg((m) => ({ ...m, [p.slug]: img }))}
    />
  ));
  if (guide && cards.length >= 3) {
    cards.splice(
      3,
      0,
      <article className="item guide-card" aria-label="Hướng dẫn chọn mua" key="__guide">
        <div className="gc-inner">
          <div className="gc-body">{guide}</div>
          <div className="gc-author">— Campvivology</div>
        </div>
      </article>,
    );
  }

  return (
    <>
      <div className="pageContent">
        {breadcrumbs.length > 0 && <Breadcrumb items={breadcrumbs} current={props.titleInBreadcrumb ? title : undefined} />}
        <div ref={topRef} className={`pageSort border-none${props.titleInBreadcrumb ? " cv-no-title" : ""}`}>
          {props.titleInBreadcrumb ? (
            // Tên trang đã nằm cuối đường dẫn → tiêu đề lớn chỉ giữ cho trình đọc màn hình
            <h1 className="cv-sr-only">{title}</h1>
          ) : props.showTitleGroup === false ? (
            <h1 className="titleHead">{title}</h1>
          ) : (
            <div className="titleHead-group">
              <h1 className="titleHead">{title}</h1>
            </div>
          )}
          <div className="sortList">
            <div className="lb">
              Sắp xếp theo: <span id="sortNameId">{sortLabel}</span>
            </div>
            <div className="boundSort">
              {SORTS.map((s) => (
                <a
                  key={s.key}
                  className={sort === s.key ? "current" : ""}
                  href="#"
                  onClick={(e) => {
                    e.preventDefault();
                    replace((p) => (s.key ? p.set("sort", s.key) : p.delete("sort")));
                  }}
                >
                  {s.label}
                </a>
              ))}
            </div>
          </div>
        </div>
        {intro && <p className="cate-intro">{intro}</p>}
        {props.tabs && (
          <div className="pr-category-tab">
            <span className="category-tab product-tab active">{props.tabs.products}</span>
            {props.tabs.articles && <span className="category-tab article-tab">{props.tabs.articles}</span>}
          </div>
        )}
        <button type="button" className="cv-filter-toggle" aria-expanded={showFilters} aria-controls="ProductCategoryLeft" onClick={() => setShowFilters((v) => !v)}>
          {showFilters ? "Ẩn bộ lọc" : "Danh mục & bộ lọc"}
          {filterCount > 0 && ` (${filterCount})`}
        </button>
        <div id="ProductCategoryLeft" className={showFilters ? "open" : undefined}>
          {sideCats.length > 0 && (
            <div id="SubProductLeftCategory">
              {/* Xổ / thu gọn giống các nhóm lọc bên dưới (mặc định mở) */}
              <div
                className={`TopBar cv-side-toggle${open.__cats === false ? "" : " active"}`}
                role="button"
                tabIndex={0}
                aria-expanded={open.__cats !== false}
                onClick={() => setOpen((o) => ({ ...o, __cats: o.__cats === false }))}
                onKeyDown={(e) => {
                  if (e.key === "Enter" || e.key === " ") {
                    e.preventDefault();
                    setOpen((o) => ({ ...o, __cats: o.__cats === false }));
                  }
                }}
              >
                {props.sideTitle ?? "Danh mục"}
              </div>
              <div id="smoothmenu2" className="ddsmoothmenu-v" hidden={open.__cats === false}>
                <ul>
                  {sideCats.map((c) => (
                    <li key={c.href}>
                      <div className="item_categoryLeft">
                        <span />
                        <SmartLink
                          className={`cate${c.href === here ? " current" : ""}`}
                          aria-current={c.href === here ? "page" : undefined}
                          title={c.name}
                          href={c.href}
                        >
                          {c.name}
                        </SmartLink>
                      </div>
                    </li>
                  ))}
                </ul>
              </div>
            </div>
          )}
          {filterCount > 0 && (
            <div className="cv-fsummary">
              <span>
                <b>{list.length}</b> {props.unit ?? "sản phẩm"}
              </span>
              <button type="button" onClick={clearFilters}>
                Xoá bộ lọc
              </button>
            </div>
          )}
          {groups.map((g) => (
            <FilterGroupBox key={g.key} group={g} selected={selected[g.key]} onToggle={(v) => toggle(g.key, v)} />
          ))}
        </div>
        <div id="ProductCategoryRight">
          <div id={props.gridId ?? "ProductCategory"}>
            {cards.length ? (
              <div className="group_items">{cards}</div>
            ) : (
              <div className="cv-empty">{props.emptyText ?? "Không tìm thấy sản phẩm phù hợp với tiêu chí đã chọn."}</div>
            )}
          </div>
          <Pagination page={page} pages={pages} href={pageHref} onGo={goTo} total={list.length} pageSize={PAGE_SIZE} unit={props.unit ?? "sản phẩm"} />
        </div>
        <div className="cb h20" />
        {bottomHtml && <div className="motaThuonghieu" dangerouslySetInnerHTML={{ __html: bottomHtml }} />}
        <div className="cb h20" />
        <div className="cb h20" />
      </div>
      {props.enableCompare !== false && <CompareBar compare={compare} />}
    </>
  );
}
