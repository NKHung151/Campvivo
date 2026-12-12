import type { Metadata } from "next";
import { Shell } from "@/components/features/layout/Shell";
import { LandingView } from "@/components/features/catalog/LandingView";
import { getProductsLanding } from "@/services/catalogService";

export const metadata: Metadata = { title: "Sản phẩm | Campvivo" };

/** /products — ô các nhóm danh mục + một dải sản phẩm cho mỗi nhóm, toàn bộ từ DB. */
export default async function ProductsPage() {
  const c = await getProductsLanding();
  return (
    <Shell page="shop">
      <LandingView tiles={c.tiles} carousels={c.carousels} />
    </Shell>
  );
}
