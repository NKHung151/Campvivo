import type { ProductCard } from "@/types/shop";

/*
 * Bộ lọc của các trang danh sách (danh mục / thương hiệu / combo / khuyến mãi). Khung nhóm giống nhau ở mọi trang; lựa chọn
 * không có sản phẩm nào thì không hiện. Chạy ở client trên danh sách đã tải.
 */

export type FilterGroupKey = "price" | "brand" | "sale" | "stock";
/** Giá trị đang chọn của từng nhóm. Trong một nhóm là HOẶC, giữa các nhóm là VÀ. */
export type Selected = Record<FilterGroupKey, string[]>;

export interface FilterOption {
  value: string;
  label: string;
  /** Số sản phẩm nếu chọn thêm mục này, đã tính các nhóm khác đang chọn. */
  count: number;
}

export interface FilterGroup {
  key: FilterGroupKey;
  title: string;
  options: FilterOption[];
}

const K = 1_000;
const M = 1_000_000;
/** Khoảng giá (giá đang bán); `max` không tính. Giá trị trên URL là `min`. */
const PRICE_RANGES = [
  { label: "Dưới 200.000đ", min: 0, max: 200 * K },
  { label: "200.000đ – 500.000đ", min: 200 * K, max: 500 * K },
  { label: "500.000đ – 1 triệu", min: 500 * K, max: M },
  { label: "1 – 3 triệu", min: M, max: 3 * M },
  { label: "3 – 5 triệu", min: 3 * M, max: 5 * M },
  { label: "5 – 10 triệu", min: 5 * M, max: 10 * M },
  { label: "Trên 10 triệu", min: 10 * M, max: Infinity },
];

/** Hãng "Khác" (hàng không rõ hãng) luôn xếp cuối. */
const OTHER_BRAND = "Khác";

export const discountPct = (p: ProductCard) => (p.oldPrice && p.price ? 1 - p.price / p.oldPrice : 0);

const TESTS: Record<FilterGroupKey, (p: ProductCard, value: string) => boolean> = {
  price: (p, v) => {
    const r = PRICE_RANGES.find((x) => `${x.min}` === v);
    return Boolean(r) && (p.price ?? 0) >= r!.min && (p.price ?? 0) < r!.max;
  },
  brand: (p, v) => p.brand === v,
  sale: (p) => discountPct(p) > 0,
  stock: (p) => p.inStock !== false,
};

const KEYS: FilterGroupKey[] = ["price", "brand", "sale", "stock"];

/** Lọc theo mọi nhóm, trừ nhóm `except` (dùng khi đếm số lượng cho chính nhóm đó). */
export function applyFilters(products: ProductCard[], selected: Selected, except?: FilterGroupKey): ProductCard[] {
  return products.filter((p) => KEYS.every((k) => k === except || !selected[k].length || selected[k].some((v) => TESTS[k](p, v))));
}

/** Đọc lựa chọn từ URL; giá trị không có trong danh sách hiện tại (gõ tay, link cũ) bị bỏ qua. */
export function readSelected(params: URLSearchParams, products: ProductCard[]): Selected {
  const pick = (k: FilterGroupKey) => Array.from(new Set(params.getAll(k))).filter((v) => v && products.some((p) => TESTS[k](p, v)));
  return { price: pick("price"), brand: pick("brand"), sale: pick("sale").slice(0, 1), stock: pick("stock").slice(0, 1) };
}

/** Các nhóm cần hiện. Nhóm không giúp thu hẹp danh sách (một lựa chọn, hoặc mọi sản phẩm đều thoả) thì ẩn. */
export function buildGroups(products: ProductCard[], selected: Selected, withBrand: boolean): FilterGroup[] {
  const option = (key: FilterGroupKey, value: string, label: string, pool: ProductCard[]): FilterOption => ({
    value,
    label,
    count: pool.filter((p) => TESTS[key](p, value)).length,
  });
  const pool = Object.fromEntries(KEYS.map((k) => [k, applyFilters(products, selected, k)])) as Record<FilterGroupKey, ProductCard[]>;

  const price = PRICE_RANGES.filter((r) => products.some((p) => TESTS.price(p, `${r.min}`))).map((r) => option("price", `${r.min}`, r.label, pool.price));

  const totals = new Map<string, number>();
  if (withBrand) products.forEach((p) => p.brand && totals.set(p.brand, (totals.get(p.brand) ?? 0) + 1));
  const brand = Array.from(totals)
    .sort(([a, x], [b, y]) => Number(a === OTHER_BRAND) - Number(b === OTHER_BRAND) || y - x || a.localeCompare(b, "vi"))
    .map(([name]) => option("brand", name, name, pool.brand));

  const toggle = (key: "sale" | "stock", label: string): FilterOption[] => {
    const n = products.filter((p) => TESTS[key](p, "1")).length;
    return n > 0 && n < products.length ? [option(key, "1", label, pool[key])] : [];
  };

  const groups: FilterGroup[] = [
    { key: "price", title: "Khoảng giá", options: price.length > 1 ? price : [] },
    { key: "brand", title: "Thương hiệu", options: brand.length > 1 ? brand : [] },
    { key: "sale", title: "Khuyến mãi", options: toggle("sale", "Đang giảm giá") },
    { key: "stock", title: "Tình trạng", options: toggle("stock", "Còn hàng") },
  ];
  return groups.filter((g) => g.options.length > 0);
}
