import { cache } from "react";
import type {
  Brand,
  BrandIndex,
  Category,
  HomeData,
  InfoPages,
  Landing,
  LinkItem,
  Listing,
  MenuItem,
  ProductCard,
} from "@/types/shop";
import type { ProductFull, RelatedItem, SidebarItem } from "@/types/product";
import type { Brand as ApiBrand, CategoryNode, ComboSummary, ItemSummary, ProductDetail } from "@/types/api/catalog";
import { latestArticles } from "@/services/articleApi";
import { ARTICLE_CATEGORIES, ARTICLE_CATEGORY, KNOWLEDGE_LABEL, articleUrl } from "@/lib/articles";
import {
  getBestSellersByCategory,
  getBrandList,
  getCampaign,
  getCategoryTree,
  listCampaigns,
  getProductDetail,
  listAllCombos,
  listAllProducts,
  listProducts,
  productsBySlugs,
} from "@/services/catalogApi";
import { brandHref, categoryHref, comboHref, productHref, vnd } from "@/lib/format";
import { comboCard, LOW_STOCK, toCard } from "@/lib/catalogCards";
import { toSlug } from "@/lib/slug";
import { CART_POPUPS } from "@/lib/storeContent";

/*
 * Dữ liệu storefront — TẤT CẢ lấy từ backend (catalogApi, articleApi): sản phẩm, danh mục, combo, thương hiệu, chiến dịch,
 * bài viết. Admin sửa là cửa hàng thấy ngay. Không còn đọc src/mocks/ (thư mục vẫn giữ trong repo).
 * Nội dung cố định của Campvivo (trang chính sách, khối cam kết…) nằm ở lib/storeContent.ts.
 */

/** Nội dung 2 popup ở giỏ hàng (lib/storeContent — tóm tắt, link sang trang chính sách trong DB). Giữ tên hàm cũ cho trang giỏ hàng. */
export function getCartData() {
  return CART_POPUPS;
}

/* ───────────── Sản phẩm (API) ───────────── */

// Thẻ sản phẩm / combo nằm ở lib/catalogCards (dùng được cả ở client); giữ export ở đây cho các chỗ đang import.
export { comboCard, toCard } from "@/lib/catalogCards";

/** Thẻ sản phẩm theo danh sách slug (khối chọn sẵn, đã xem, yêu thích). Slug không còn bán bị bỏ. */
export async function cardsFor(slugs: string[]): Promise<ProductCard[]> {
  return (await productsBySlugs(slugs)).map(toCard);
}

export async function searchProducts(query: string): Promise<ProductCard[]> {
  if (!query.trim()) return [];
  return (await listProducts({ q: query.trim(), limit: 100 })).data.map(toCard);
}

/** Bảng thông số (`products.specs`) dưới dạng HTML cho tab "Đặc tính". */
function specsTable(specs: { name: string; value: string }[]): string | null {
  if (!specs.length) return null;
  const esc = (s: string) => s.replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;");
  const rows = specs
    .map((s) => `<tr><td>${esc(s.name)}</td><td>${esc(s.value)}</td></tr>`)
    .join("");
  return `<table class="cv-specs"><tbody>${rows}</tbody></table>`;
}

function toRelated(p: ItemSummary): RelatedItem {
  const c = toCard(p);
  return {
    slug: c.slug,
    name: c.name,
    brand: c.brand,
    img: c.img,
    price: c.price,
    oldPrice: c.oldPrice,
    discount: c.discount,
    discountClass: null,
    rating: c.rating,
  };
}

function toSidebar(p: ItemSummary): SidebarItem {
  return {
    slug: p.slug,
    href: `/products/${p.slug}`,
    name: p.name,
    img: p.primaryImageUrl ?? "",
    brand: p.brand ?? "",
    price: vnd(p.price),
    rating: p.averageRating === null ? null : p.averageRating * 20,
  };
}

function toProductFull(
  d: ProductDetail,
  related: ItemSummary[],
  newest: ItemSummary[]
): ProductFull {
  const images = [...d.images].sort((a, b) => Number(b.isPrimary) - Number(a.isPrimary));
  const sale = d.originalPrice > d.price;
  return {
    id: d.id,
    slug: d.slug,
    name: d.name,
    brand: d.brand ?? "",
    brandHref: d.brand ? brandHref(toSlug(d.brand)) : null,
    sku: "",
    rating: d.averageRating === null ? 0 : d.averageRating * 20,
    reviewCount: d.reviewCount,
    sold: null,
    short: d.shortDescription ?? "",
    stockUrgency:
      d.availableQuantity > 0 && d.availableQuantity <= LOW_STOCK
        ? `Chỉ còn ${d.availableQuantity} sản phẩm`
        : null,
    price: d.price,
    oldPrice: sale ? d.originalPrice : null,
    savePct: sale ? `${Math.round((1 - d.price / d.originalPrice) * 100)}%` : null,
    saleEnds: d.campaign?.endDate ?? null,
    campaign: d.campaign ? { name: d.campaign.name, slug: d.campaign.slug } : null,
    // DB không lưu bảo hành → không hiện dòng "Bảo hành" trên trang sản phẩm
    warranty: null,
    maxQty: d.availableQuantity,
    // Biến thể (D-37): chọn từng tuỳ chọn (Màu sắc rồi Size); sản phẩm không có tuỳ chọn → không hiện ô chọn
    options: d.options,
    variants: d.options.length
      ? d.variants.map((v) => ({ id: v.id, values: v.values, inv: v.availableQuantity }))
      : [],
    viewsToday: null,
    images: images.map((i) => ({ big: i.url, thumb: i.url, alt: d.name })),
    breadcrumbs: [
      { name: "Sản phẩm", href: "/products" },
      ...d.category.path.map((c) => ({ name: c.name, href: categoryHref(c.slug) })),
    ],
    categoryName: d.category.name,
    catImg: images[0]?.url ?? null,
    descriptionHtml: d.description,
    specsHtml: specsTable(d.specs),
    social: null,
    fbt: [],
    articles: [],
    sidebar: {
      title: "Sản phẩm mới",
      items: newest
        .filter((p) => p.slug !== d.slug)
        .slice(0, 6)
        .map(toSidebar),
    },
    related: {
      title: "Sản phẩm cùng loại",
      items: related
        .filter((p) => p.slug !== d.slug)
        .slice(0, 12)
        .map(toRelated),
    },
  };
}

export const getProduct = cache(async (slug: string): Promise<ProductFull | null> => {
  const d = await getProductDetail(slug);
  if (!d) return null;
  const root = d.category.path[0]?.slug ?? d.category.slug;
  const [related, newest] = await Promise.all([
    listProducts({ category: d.category.slug, limit: 13 }),
    listProducts({ category: root, sortBy: "newest", limit: 7 }),
  ]);
  return toProductFull(d, related.data, newest.data);
});

/* ───────────── Danh mục & menu ───────────── */

function findWithAncestors(
  nodes: CategoryNode[],
  slug: string,
  trail: CategoryNode[] = []
): { node: CategoryNode; ancestors: CategoryNode[] } | null {
  for (const n of nodes) {
    if (n.slug === slug) return { node: n, ancestors: trail };
    const hit = findWithAncestors(n.children, slug, [...trail, n]);
    if (hit) return hit;
  }
  return null;
}

const catLink = (c: CategoryNode): LinkItem => ({ name: c.name, href: categoryHref(c.slug) });

/** Mục "Kiến thức" trên menu: 3 loại bài, mỗi loại 3 bài mới nhất kèm ảnh (FR-21a). Chưa có bài nào → không hiện mục. */
async function knowledgeMenu(): Promise<MenuItem[]> {
  const perCategory = await Promise.all(ARTICLE_CATEGORIES.map((c) => latestArticles(3, c)));
  if (perCategory.every((list) => list.length === 0)) return [];
  return [
    {
      name: KNOWLEDGE_LABEL,
      href: ARTICLE_CATEGORY[ARTICLE_CATEGORIES[0]].path,
      special: false,
      rightHtml: null,
      groups: ARTICLE_CATEGORIES.map((c, i) => ({
        name: ARTICLE_CATEGORY[c].label,
        href: ARTICLE_CATEGORY[c].path,
        links: perCategory[i].map((a) => ({ name: a.title, href: articleUrl(a.category, a.slug), img: a.thumbnailUrl ?? undefined })),
        more: [],
      })),
    },
  ];
}

/**
 * Một lần gọi "bán chạy theo danh mục" dùng chung cho menu (3 hoặc 6 món), ảnh danh mục (món đầu) và các dải sản phẩm (6 món):
 * cùng tham số nên React cache() chỉ gọi API một lần mỗi lượt dựng trang.
 */
const BEST_PER_CATEGORY = 6;

/** Số hãng hiện trong menu "Thương hiệu" (nhiều sản phẩm nhất trước); còn lại ở trang /brands. */
const MENU_BRANDS = 15;

/**
 * Menu chính, toàn bộ từ DB, gọi API SONG SONG:
 * - danh mục cấp 1 → nhóm cấp 2 (D-38), dưới mỗi nhóm 3 sản phẩm bán chạy kèm ảnh nhỏ (6 nếu chỉ có 1–2 nhóm);
 * - Combo (nhóm theo danh mục cấp 1); Kiến thức (bài viết); Thương hiệu (hãng có nhiều sản phẩm nhất); Khuyến mãi.
 */
export const getMenu = cache(async (): Promise<MenuItem[]> => {
  const [tree, bestSellers, combos, knowledge, brands] = await Promise.all([
    getCategoryTree().catch(() => [] as CategoryNode[]),
    getBestSellersByCategory(BEST_PER_CATEGORY).catch(() => []),
    listAllCombos().catch(() => [] as ComboSummary[]),
    knowledgeMenu(),
    getBrandList().catch(() => [] as ApiBrand[]),
  ]);
  const topByCategory = new Map(bestSellers.map((b) => [b.categoryId, b.items]));
  const categoryMenu: MenuItem[] = tree.map((root) => ({
    ...catLink(root),
    special: false,
    rightHtml: null,
    groups: root.children.map((g) => ({
      ...catLink(g),
      // Ít danh mục con (Xe đạp): mỗi nhóm rộng nửa menu nên hiện gấp đôi sản phẩm cho kín chỗ
      links: (topByCategory.get(g.id) ?? []).slice(0, root.children.length <= 2 ? BEST_PER_CATEGORY : 3).map((p) => ({ name: p.name, href: productHref(p.slug), img: p.primaryImageUrl ?? undefined })),
      more: [],
    })),
  }));
  const comboMenu: MenuItem[] = combos.length
    ? [
        {
          name: "Combo",
          href: "/combos",
          special: false,
          rightHtml: null,
          // Cùng kiểu với menu danh mục: 3 combo kèm ảnh mỗi nhóm; còn lại xem ở trang combo của nhóm (bấm tên nhóm)
          groups: comboGroups(combos, tree).map(({ category, items }) => ({
            ...comboCategoryLink(category),
            links: items.slice(0, 3).map((c) => ({ name: c.name, href: comboHref(c.slug), img: c.primaryImageUrl ?? undefined })),
            more: [],
          })),
        },
      ]
    : [];
  const topBrands = [...brands].sort((a, b) => b.productCount - a.productCount).slice(0, MENU_BRANDS);
  const brandMenu: MenuItem[] = topBrands.length
    ? [
        {
          name: "Thương hiệu",
          href: "/brands",
          special: false,
          rightHtml: null,
          groups: [
            ...topBrands.map((b) => ({ name: b.name, href: brandHref(brandKey(b.name)), links: [], more: [] })),
            { name: `Xem tất cả ${brands.length} thương hiệu »`, href: "/brands", links: [], more: [] },
          ],
        },
      ]
    : [];
  const promoMenu: MenuItem = { name: "Khuyến mãi", href: "/promotions", special: true, groups: [], rightHtml: null };
  return [...categoryMenu, ...comboMenu, ...knowledge, ...brandMenu, promoMenu];
});

/* ───────────── Combo (chỉ xem — FR-07) ───────────── */

type ComboCategory = ComboSummary["category"];

const comboCategoryLink = (c: ComboCategory): LinkItem => ({ name: c.name, href: `/combos?category=${c.slug}` });

/** Combo nhóm theo danh mục cấp 1, xếp theo thứ tự danh mục trên menu. */
function comboGroups(combos: ComboSummary[], tree: CategoryNode[]): { category: ComboCategory; items: ComboSummary[] }[] {
  const groups = new Map<number, { category: ComboCategory; items: ComboSummary[] }>();
  for (const c of combos) {
    const g = groups.get(c.category.id) ?? { category: c.category, items: [] };
    g.items.push(c);
    groups.set(c.category.id, g);
  }
  const order = new Map(tree.map((c, i) => [c.id, i]));
  return Array.from(groups.values()).sort((a, b) => (order.get(a.category.id) ?? tree.length) - (order.get(b.category.id) ?? tree.length));
}


/** Trang /combos: toàn bộ combo đang bán, lọc theo danh mục cấp 1 (`?category=`). Danh mục không có combo → null. */
export const getComboListing = cache(
  async (
    categorySlug?: string
  ): Promise<{ title: string; breadcrumbs: LinkItem[]; sideCats: LinkItem[]; products: ProductCard[] } | null> => {
    const [all, tree] = await Promise.all([listAllCombos(), getCategoryTree().catch(() => [] as CategoryNode[])]);
    const groups = comboGroups(all, tree);
    const current = categorySlug ? groups.find((g) => g.category.slug === categorySlug) : undefined;
    if (categorySlug && !current) return null;
    const breadcrumbs: LinkItem[] = [{ name: "Combo", href: "/combos" }];
    if (current) breadcrumbs.push(comboCategoryLink(current.category));
    return {
      title: current ? `Combo ${current.category.name}` : "Combo",
      breadcrumbs,
      sideCats: groups.length > 1 ? [{ name: "Tất cả combo", href: "/combos" }, ...groups.map((g) => comboCategoryLink(g.category))] : [],
      products: (current?.items ?? all).map(comboCard),
    };
  }
);

/** Ảnh đại diện của mỗi danh mục cấp 2 = ảnh sản phẩm bán chạy nhất của nó (DB không có cột ảnh danh mục). */
const categoryImages = cache(async (): Promise<Map<number, string>> => {
  const best = await getBestSellersByCategory(BEST_PER_CATEGORY).catch(() => []);
  const out = new Map<number, string>();
  best.forEach((b) => {
    const img = b.items.find((p) => p.primaryImageUrl)?.primaryImageUrl;
    if (img) out.set(b.categoryId, img);
  });
  return out;
});

/** Ảnh của một danh mục: chính nó (cấp 2) hoặc danh mục con đầu tiên có ảnh (cấp 1). */
function imageOf(node: CategoryNode, images: Map<number, string>): string | null {
  return images.get(node.id) ?? node.children.map((c) => images.get(c.id)).find(Boolean) ?? null;
}

/**
 * Trang danh mục (chỉ danh mục có trong DB, slug khác → 404): tên, đường dẫn, danh mục con (khối bên trái), sản phẩm; bộ lọc
 * thương hiệu theo hãng có trong danh mục.
 */
export const getCategoryPage = cache(
  async (
    slug: string
  ): Promise<{
    category: Listing;
    products: ProductCard[];
    /** Luôn true (giữ cho ListingView bật bộ lọc thống nhất của danh mục DB). */
    fromDb: true;
  } | null> => {
    const hit = findWithAncestors(await getCategoryTree(), slug);
    if (!hit) return null;
    const { node, ancestors } = hit;
    const items = await listAllProducts({ category: slug });
    const children = node.children.map(catLink);
    const parent = ancestors[ancestors.length - 1];
    const brands = Array.from(new Set(items.map((p) => p.brand).filter((b): b is string => Boolean(b)))).sort((a, b) =>
      a.localeCompare(b, "vi")
    );
    const category: Listing = {
      slug,
      kind: "listing",
      name: node.name,
      intro: null,
      breadcrumbs: [{ name: "Sản phẩm", href: "/products" }, ...ancestors.map(catLink)],
      // Nhóm cấp 1: các danh mục con. Danh mục con: đủ các danh mục cùng nhóm (gồm chính nó — tô đậm ở ListingView)
      sideCats: children.length ? children : (parent?.children ?? []).map(catLink),
      filters: brands.length ? [{ title: "Thương hiệu", options: brands }] : [],
      guide: null,
      products: [],
      bottomHtml: null,
      banner: null,
    };
    return { category, products: items.map(toCard), fromDb: true };
  }
);

/** Số sản phẩm mỗi dải ở trang /products và trang chủ. */
const STRIP_SIZE = 12;

/** Sản phẩm của một danh mục cấp 1 cho dải trượt: bán chạy của các danh mục con trước, đủ chỗ thì thêm hàng mới. */
async function stripFor(root: CategoryNode, best: Map<number, ItemSummary[]>): Promise<ProductCard[]> {
  const seen = new Set<number>();
  const picked: ItemSummary[] = [];
  const add = (p: ItemSummary) => {
    if (!seen.has(p.id) && picked.length < STRIP_SIZE) {
      seen.add(p.id);
      picked.push(p);
    }
  };
  // Xen kẽ từng danh mục con để dải có đủ loại hàng
  const lists = root.children.map((c) => best.get(c.id) ?? []);
  for (let k = 0; lists.some((l) => k < l.length); k++) lists.forEach((l) => l[k] && add(l[k]));
  if (picked.length < STRIP_SIZE) {
    (await listProducts({ category: root.slug, sortBy: "newest", limit: STRIP_SIZE }).catch(() => null))?.data.forEach(add);
  }
  return picked.map(toCard);
}

/** Trang /products: ô các danh mục cấp 1 (ảnh từ sản phẩm bán chạy) + một dải sản phẩm cho mỗi nhóm. */
export async function getProductsLanding() {
  const [tree, images, best] = await Promise.all([
    getCategoryTree(),
    categoryImages(),
    getBestSellersByCategory(BEST_PER_CATEGORY).catch(() => []),
  ]);
  const bestMap = new Map(best.map((b) => [b.categoryId, b.items]));
  const tiles = tree
    .map((r) => ({ ...catLink(r), img: imageOf(r, images) }))
    .filter((t): t is LinkItem & { img: string } => Boolean(t.img));
  const carousels = (
    await Promise.all(tree.map(async (r) => ({ title: r.name, href: categoryHref(r.slug), items: await stripFor(r, bestMap) })))
  ).filter((c) => c.items.length > 0);
  return { tiles, carousels };
}

/* ───────────── Thương hiệu (từ products.brand — D-16, không có bảng riêng) ───────────── */

const brandKey = (name: string) => toSlug(name);

/**
 * Trang thương hiệu: hãng có trong DB (slug = slug của tên hãng), slug khác → 404. Cột trái lọc theo danh mục cấp 2
 * của các sản phẩm hãng đó (`?category=`).
 */
export const getBrandPage = cache(
  async (
    slug: string,
    categorySlug?: string
  ): Promise<{ brand: Brand; products: ProductCard[]; total: number } | null> => {
    const db = (await getBrandList()).find((b) => brandKey(b.name) === slug);
    if (!db) return null;
    const [all, tree] = await Promise.all([listAllProducts({ brand: db.name }), getCategoryTree()]);
    // Danh mục cấp 2 có sản phẩm của hãng, theo thứ tự cây danh mục
    const leafs = tree.flatMap((r) => r.children);
    const used = new Set(all.map((p) => p.categoryId));
    const cats = leafs.filter((c) => used.has(c.id));
    const current = categorySlug ? cats.find((c) => c.slug === categorySlug) : undefined;
    const items = current ? all.filter((p) => p.categoryId === current.id) : all;
    const href = brandHref(slug);
    const brand: Brand = {
      slug,
      kind: "listing",
      name: current ? `${current.name} ${db.name}` : db.name,
      intro: null,
      breadcrumbs: [
        { name: "Thương hiệu", href: "/brands" },
        ...(current ? [{ name: db.name, href }] : []),
      ],
      sideCats: cats.length > 1 ? [{ name: `Tất cả sản phẩm ${db.name}`, href }, ...cats.map((c) => ({ name: c.name, href: `${href}?category=${c.slug}` }))] : [],
      filters: [],
      guide: null,
      products: [],
      bottomHtml: null,
      header: null,
      tabs: null,
    };
    return { brand, products: items.map(toCard), total: all.length };
  }
);

/** Trang /brands: mọi hãng có sản phẩm đang bán (nhiều sản phẩm trước) + dải sản phẩm của vài hãng lớn nhất. */
export async function getBrandIndex() {
  const brands = [...(await getBrandList())].sort((a, b) => b.productCount - a.productCount || a.name.localeCompare(b.name, "vi"));
  const top = brands.slice(0, 4);
  const carousels = (
    await Promise.all(
      top.map(async (b) => ({
        title: b.name,
        href: brandHref(brandKey(b.name)),
        items: (await listProducts({ brand: b.name, sortBy: "newest", limit: STRIP_SIZE }).catch(() => null))?.data.map(toCard) ?? [],
      }))
    )
  ).filter((c) => c.items.length > 0);
  return {
    items: brands.map((b) => ({ name: b.name, href: brandHref(brandKey(b.name)), productCount: b.productCount })),
    carousels,
  };
}

/* ───────────── Trang chủ & khuyến mãi ───────────── */

/** Số sản phẩm trong khối Flash sale trang chủ (giảm nhiều nhất trước). */
const FLASH_SALE_SIZE = 15;

/**
 * Dữ liệu trang chủ, toàn bộ từ DB:
 * - hero: banner các chiến dịch đang chạy có ảnh (FR-17); không có thì trang hiện khối giới thiệu dùng ảnh sản phẩm;
 * - Flash sale: sản phẩm đang giảm giá thật (giảm nhiều nhất trước), bộ đếm = chiến dịch kết thúc sớm nhất;
 * - dải sản phẩm: hàng mới về + mỗi nhóm danh mục cấp 1 (bán chạy trước);
 * - ô danh mục nổi bật (ảnh = sản phẩm bán chạy), tên các hãng.
 */
export async function getHomeData() {
  const [onSale, campaigns, newest, tree, images, best, brands] = await Promise.all([
    listProducts({ onSale: true, limit: 100 }).then((r) => r.data).catch(() => [] as ItemSummary[]),
    listCampaigns().catch(() => []),
    listProducts({ sortBy: "newest", limit: STRIP_SIZE }).then((r) => r.data).catch(() => [] as ItemSummary[]),
    getCategoryTree().catch(() => [] as CategoryNode[]),
    categoryImages(),
    getBestSellersByCategory(BEST_PER_CATEGORY).catch(() => []),
    getBrandList().catch(() => [] as ApiBrand[]),
  ]);
  const off = (p: ItemSummary) => (p.originalPrice > 0 ? 1 - p.price / p.originalPrice : 0);
  const flash = [...onSale].sort((a, b) => off(b) - off(a)).slice(0, FLASH_SALE_SIZE).map(toCard);
  // Bộ đếm: hạn của chiến dịch đang chạy (có sản phẩm đang bán) kết thúc sớm nhất — API đã sắp theo endDate tăng dần
  const endsAt = campaigns.find((c) => c.productCount > 0)?.endDate ?? null;
  const bestMap = new Map(best.map((b) => [b.categoryId, b.items]));
  const groups = [
    { title: "Hàng mới về", href: "/products", desc: "Sản phẩm vừa lên kệ tại Campvivo", items: newest.map(toCard) },
    ...(await Promise.all(
      tree.map(async (r) => ({
        title: r.name,
        href: categoryHref(r.slug),
        desc: r.children.slice(0, 4).map((c) => c.name).join(" · "),
        items: await stripFor(r, bestMap),
      }))
    )),
  ].filter((g) => g.items.length > 0);
  return {
    banners: campaigns
      .filter((c) => c.bannerUrl)
      .map((c) => ({ href: `/promotions/${c.slug}`, img: c.bannerUrl as string, title: c.name })),
    hero: {
      // Ảnh ghép cho khối giới thiệu khi chưa có banner chiến dịch: sản phẩm bán chạy của vài nhóm khác nhau
      images: tree.map((r) => imageOf(r, images)).filter((x): x is string => Boolean(x)).slice(0, 4),
    },
    flashSale: { title: "Đang giảm giá", href: "/promotions", items: flash, endsAt },
    groups,
    topCategories: tree
      .map((r) => ({ ...catLink(r), img: imageOf(r, images) }))
      .filter((t): t is LinkItem & { img: string } => Boolean(t.img)),
    brands: [...brands]
      .sort((a, b) => b.productCount - a.productCount)
      .slice(0, 24)
      .map((b) => ({ name: b.name, href: brandHref(brandKey(b.name)) })),
  };
}

/**
 * Trang /promotions: mọi sản phẩm đang giảm giá (gộp các chiến dịch; giá = mức giảm lớn nhất — BR-6), lọc thương hiệu;
 * cột trái là các chiến dịch đang chạy.
 */
export async function getPromotionsListing() {
  const [items, campaigns] = await Promise.all([listAllProducts({ onSale: true }), listCampaigns()]);
  const brands = Array.from(new Set(items.map((p) => p.brand).filter((b): b is string => Boolean(b)))).sort((a, b) =>
    a.localeCompare(b, "vi")
  );
  return {
    sideCats: campaigns.map((c) => ({ name: c.name, href: `/promotions/${c.slug}` })),
    filters: brands.length > 1 ? [{ title: "Thương hiệu", options: brands }] : [],
    products: items.map(toCard),
  };
}

/** Trang chiến dịch /promotions/[slug] (FR-17): chỉ chiến dịch đang hiệu lực, ngược lại null (404). */
export async function getPromo(slug: string) {
  const c = await getCampaign(slug);
  if (!c) return null;
  return {
    title: c.name,
    desc: c.description ?? "",
    bannerUrl: c.bannerUrl,
    endDate: c.endDate,
    items: c.products.map(toCard),
  };
}

/** Route slug as typed in the URL (may be percent-encoded). */
export function routeSlug(raw: string): string {
  return decodeURIComponent(raw);
}
