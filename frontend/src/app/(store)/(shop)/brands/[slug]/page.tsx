import type { Metadata } from "next";
import { notFound } from "next/navigation";
import { Shell } from "@/components/features/layout/Shell";
import { ListingView } from "@/components/features/catalog/ListingView";
import { getBrandPage, routeSlug } from "@/services/catalogService";

type Props = { params: { slug: string }; searchParams: { category?: string } };

const pageOf = (p: Props) => getBrandPage(routeSlug(p.params.slug), p.searchParams.category);

export async function generateMetadata(props: Props): Promise<Metadata> {
  const b = (await pageOf(props))?.brand;
  return b ? { title: `${b.name} | Campvivo` } : {};
}

/**
 * /brands/[slug] — sản phẩm của một hãng (tên hãng trong products.brand — D-16); `?category=<slug danh mục cấp 2>` lọc theo
 * danh mục. Hãng không có trong DB → 404.
 */
export default async function BrandPage(props: Props) {
  const page = await pageOf(props);
  if (!page) notFound();
  const b = page.brand;
  return (
    <Shell page="brand">
      <ListingView
        title={b.name}
        breadcrumbs={b.breadcrumbs}
        showTitleGroup={false}
        intro={b.intro}
        sideCats={b.sideCats}
        sideTitle="Danh mục"
        subCats={b.subCats}
        filters={b.filters}
        guide={b.guide}
        products={page.products}
        bottomHtml={b.bottomHtml}
        enableCompare={false}
        gridId="BrandCategory"
        priceFilter
        stockFilter
        titleInBreadcrumb
      />
    </Shell>
  );
}
