import type { Metadata } from "next";
import { notFound } from "next/navigation";
import { Shell } from "@/components/features/layout/Shell";
import { ListingView } from "@/components/features/catalog/ListingView";
import { getCategoryPage, routeSlug } from "@/services/catalogService";

type Props = { params: { slug: string } };

const pageOf = (raw: string) => getCategoryPage(routeSlug(raw));

export async function generateMetadata({ params }: Props): Promise<Metadata> {
  const c = (await pageOf(params.slug))?.category;
  return c ? { title: `${c.name} | Campvivo` } : {};
}

/** /categories/[slug] — danh mục trong DB (slug không có → 404): danh mục con, sản phẩm, bộ lọc giá / còn hàng / hãng. */
export default async function CategoryPage({ params }: Props) {
  const page = await pageOf(params.slug);
  if (!page) notFound();
  const c = page.category;
  return (
    <Shell page="shop">
      <ListingView
        title={c.name}
        breadcrumbs={c.breadcrumbs}
        intro={c.intro}
        sideCats={c.sideCats}
        subCats={c.subCats}
        filters={c.filters}
        guide={c.guide}
        products={page.products}
        bottomHtml={c.bottomHtml}
        priceFilter
        stockFilter
        titleInBreadcrumb
      />
    </Shell>
  );
}
