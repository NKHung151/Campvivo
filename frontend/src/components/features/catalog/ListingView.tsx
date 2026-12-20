"use client";
/* eslint-disable @next/next/no-img-element -- catalogue imagery is served as-is */

import { useMemo, useRef, useState } from "react";
import { usePathname, useSearchParams } from "next/navigation";
import type { Filter, LinkItem, ProductCard } from "@/types/shop";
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

const COLORS: Record<string, string[]> = {
  "Xanh lá": ["xanh lá", "xanh rêu", "green", "olive", "army"],
  "Xanh lam": ["xanh lam", "xanh dương", "xanh navy", "blue", "navy"],
  "Ghi xám": ["ghi", "xám", "grey", "gray"],
  "Rằn ri": ["rằn ri", "camo"],
  "Nhiều màu": ["nhiều màu", "multi"],
};

const fold = (s: string) =>
  s
    .toLowerCase()
    .normalize("NFD")
    .replace(/[̀-ͯ]/g, "")
    .replace(/đ/g, "d");

const discountPct = (p: ProductCard) => (p.oldPrice && p.price ? 1 - p.price / p.oldPrice : 0);

/** Khoảng giá (giá đang bán — sau chiến dịch), bật bằng prop `priceFilter`. `max` không tính. */
const PRICE_RANGES = [
  { label: "Dưới 500.000đ", min: 0, max: 500_000 },
  { label: "500.000đ – 1 triệu", min: 500_000, max: 1_000_000 },
  { label: "1 – 3 triệu", min: 1_000_000, max: 3_000_000 },
  { label: "3 – 5 triệu", min: 3_000_000, max: 5_000_000 },
  { label: "Trên 5 triệu", min: 5_000_000, max: Infinity },
];

/** Số sản phẩm mỗi trang — chia hết cho 2, 3 và 4 cột nên hàng cuối của trang đầy không bị lẻ. */
const PAGE_SIZE = 24;

/** Tên tham số trên URL của một nhóm lọc. */
const filterParam = (title: string, i: number) => (fold(title) === "thuong hieu" ? "brand" : `f${i}`);

/**
 * Filters are evaluated against what the mock data knows about a product (brand, name, price).
 * The catalog API should filter on real attributes; name matching is a local stand-in.
 */
function matches(p: ProductCard, group: string, option: string): boolean {
  const name = fold(p.name);
  if (/thuong hieu/.test(fold(group))) {
    const b = fold(p.brand);
    const o = fold(option).replace(/\b(usa|korea|china|italia|outdoor)\b/g, "").trim();
    return Boolean(b) && (b.includes(o) || o.includes(b) || name.includes(o));
  }
  if (/mau sac/.test(fold(group))) {
    const words = COLORS[option] ?? [option.toLowerCase()];
    return words.some((w) => name.includes(fold(w)));
  }
  const o = fold(option).split(/\s+-\s+/)[0];
  const lit = o.match(/(\d+(?:\+\d+)?)\s*(lit|l)\b/);
  if (lit) return new RegExp(`\\b${lit[1].replace("+", "\\+")}\\s*l`).test(name);
  return name.includes(o);
}

export interface ListingProps {
  title: string;
  breadcrumbs: LinkItem[];
  intro: string | null;
  sideCats: LinkItem[];
  filters: Filter[];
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
  /** Hiện bộ lọc khoảng giá (trang /promotions, danh mục DB). */
  priceFilter?: boolean;
  /** Hiện bộ lọc "Còn hàng" (danh mục DB — thẻ có `inStock`). */
  stockFilter?: boolean;
  /** Tên trang hiện cuối đường dẫn, bỏ tiêu đề lớn (trang danh mục DB). */
  titleInBreadcrumb?: boolean;
  /** Đơn vị đếm ở thanh phân trang (mặc định "sản phẩm"). */
  unit?: string;
  /** Ẩn bộ lọc "Đang giảm giá" khi mọi sản phẩm đều đang giảm (trang /promotions). */
  hideSaleFilter?: boolean;
}

/**
 * Trang danh sách dùng chung (danh mục, thương hiệu, combo, khuyến mãi): cột lọc trái + lưới + phân trang.
 * Lọc / sắp xếp / số trang nằm trên URL (`?brand=&price=&sale=1&stock=1&sort=&page=`) để F5, quay lại và gửi link vẫn giữ;
 * lọc chạy ở client trên danh sách đã tải nên đổi URL bằng History API, không gọi lại server.
 */
export function ListingView(props: ListingProps) {
  const { title, breadcrumbs, intro, sideCats, filters, guide, products, bottomHtml } = props;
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
  const onSale = params.get("sale") === "1";
  const inStockOnly = params.get("stock") === "1";
  const priceIdx = PRICE_RANGES.findIndex((r) => `${r.min}` === params.get("price"));
  const priceRange = priceIdx >= 0 ? priceIdx : null;
  const query = params.toString();
  const selected = useMemo(() => {
    const p = new URLSearchParams(query);
    return Object.fromEntries(filters.map((f, i) => [`${i}:${f.title}`, p.getAll(filterParam(f.title, i)).filter((o) => f.options.includes(o))]));
  }, [filters, query]);

  const urlWith = (change: (p: URLSearchParams) => void) => {
    const p = new URLSearchParams(query);
    change(p);
    const q = p.toString();
    return q ? `${rawPath}?${q}` : rawPath;
  };
  /** Đổi lọc / sắp xếp: về trang 1 và thay URL tại chỗ (nút quay lại không phải lùi qua từng ô đã tích). */
  const setParam = (name: string, value: string | null) =>
    window.history.replaceState(null, "", urlWith((p) => {
      p.delete("page");
      if (value) p.set(name, value);
      else p.delete(name);
    }));
  const topRef = useRef<HTMLDivElement>(null);
  /** Màn hẹp: cột lọc gập lại sau nút "Bộ lọc". */
  const [showFilters, setShowFilters] = useState(false);

  const list = useMemo(() => {
    let l = products.filter((p) => (!onSale || discountPct(p) > 0) && (!inStockOnly || p.inStock !== false));
    if (priceRange !== null) {
      const r = PRICE_RANGES[priceRange];
      l = l.filter((p) => (p.price ?? 0) >= r.min && (p.price ?? 0) < r.max);
    }
    for (const [group, opts] of Object.entries(selected)) {
      if (opts.length) l = l.filter((p) => opts.some((o) => matches(p, group.replace(/^\d+:/, ""), o)));
    }
    const by = [...l];
    if (sort === "price") by.sort((a, b) => (a.price ?? 0) - (b.price ?? 0));
    if (sort === "price-desc") by.sort((a, b) => (b.price ?? 0) - (a.price ?? 0));
    if (sort === "discount") by.sort((a, b) => discountPct(b) - discountPct(a));
    return by;
  }, [products, onSale, inStockOnly, priceRange, selected, sort]);

  const pages = Math.max(1, Math.ceil(list.length / PAGE_SIZE));
  // ?page sai hoặc vượt quá → kéo về trang hợp lệ gần nhất
  const page = Math.min(pages, Math.max(1, Math.floor(Number(params.get("page"))) || 1));
  const shown = list.slice((page - 1) * PAGE_SIZE, page * PAGE_SIZE);
  const pageHref = (n: number) => urlWith((p) => (n > 1 ? p.set("page", String(n)) : p.delete("page")));
  const goTo = (n: number) => {
    window.history.pushState(null, "", pageHref(n));
    topRef.current?.scrollIntoView({ block: "start" });
  };

  const toggle = (title: string, i: number, opt: string) =>
    window.history.replaceState(null, "", urlWith((p) => {
      const name = filterParam(title, i);
      const cur = p.getAll(name);
      p.delete("page");
      p.delete(name);
      (cur.includes(opt) ? cur.filter((x) => x !== opt) : [...cur, opt]).forEach((x) => p.append(name, x));
    }));

  const filterCount = Object.values(selected).flat().length + Number(onSale) + Number(inStockOnly) + Number(priceRange !== null);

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
                    setParam("sort", s.key);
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
          {props.priceFilter && (
            <div id="price-option" className="filter-wrap">
              <div className="filter">
                <div className={`title${open.__price === false ? "" : " active"}`} onClick={() => setOpen((o) => ({ ...o, __price: o.__price === false }))}>
                  Khoảng giá
                </div>
                {open.__price !== false && (
                  <div className="filterFrame">
                    {PRICE_RANGES.map((r, i) => (
                      <a
                        key={r.label}
                        className={`sub-filter nm${priceRange === i ? " current" : ""}`}
                        href="#"
                        onClick={(e) => {
                          e.preventDefault();
                          setParam("price", priceRange === i ? null : `${r.min}`);
                        }}
                      >
                        {r.label}
                      </a>
                    ))}
                  </div>
                )}
              </div>
            </div>
          )}
          <div id="promotion-option" className="filter-wrap" hidden={props.hideSaleFilter}>
            <div className="filter">
              <div className={`title${open.__promo === false ? "" : " active"}`} onClick={() => setOpen((o) => ({ ...o, __promo: o.__promo === false }))}>
                Khuyến mại
              </div>
              {open.__promo !== false && (
                <div className="filterFrame">
                  <a
                    className={`sub-filter nm${onSale ? " current" : ""}`}
                    href="#"
                    onClick={(e) => {
                      e.preventDefault();
                      setParam("sale", onSale ? null : "1");
                    }}
                  >
                    Đang giảm giá{" "}
                    <svg xmlns="http://www.w3.org/2000/svg" width="18" height="18" viewBox="0 0 24 24">
                      <path d="m19.1 9.45-9 12a.75.75 0 0 1-.6.3.92.92 0 0 1-.28-.05.74.74 0 0 1-.46-.79l.89-7.16H5.5a.74.74 0 0 1-.6-.3.76.76 0 0 1-.12-.67l3-10a.76.76 0 0 1 .72-.53h7a.74.74 0 0 1 .64.36.76.76 0 0 1 0 .73l-2.43 4.91h4.79a.76.76 0 0 1 .67.41.75.75 0 0 1-.07.79z" fill="#000" />
                    </svg>
                  </a>
                </div>
              )}
            </div>
          </div>
          {props.stockFilter && (
            <div id="stock-option" className="filter-wrap">
              <div className="filter">
                <div className={`title${open.__stock === false ? "" : " active"}`} onClick={() => setOpen((o) => ({ ...o, __stock: o.__stock === false }))}>
                  Tình trạng
                </div>
                {open.__stock !== false && (
                  <div className="filterFrame">
                    <a
                      className={`sub-filter nm${inStockOnly ? " current" : ""}`}
                      href="#"
                      onClick={(e) => {
                        e.preventDefault();
                        setParam("stock", inStockOnly ? null : "1");
                      }}
                    >
                      Còn hàng
                    </a>
                  </div>
                )}
              </div>
            </div>
          )}
          {filters.length > 0 && (
            <div id="spft" className="filter-wrap">
              {filters.map((f, fi) => {
                const gk = `${fi}:${f.title}`;
                const isOpen = open[gk] !== false;
                return (
                  <div className="filter" key={gk}>
                    <div className={`title${isOpen ? " active" : ""}`} onClick={() => setOpen((o) => ({ ...o, [gk]: !isOpen }))}>
                      {f.title}
                    </div>
                    {isOpen && (
                      <div className="filterFrame">
                        {/* Mock data repeats some options (e.g. "Merida" twice); they filter identically. */}
                        {[...new Set(f.options)].map((o) => (
                          <a
                            key={o}
                            className={`sub-filter nm${selected[gk]?.includes(o) ? " current" : ""}`}
                            href="#"
                            onClick={(e) => {
                              e.preventDefault();
                              toggle(f.title, fi, o);
                            }}
                          >
                            {o}
                          </a>
                        ))}
                      </div>
                    )}
                  </div>
                );
              })}
            </div>
          )}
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
