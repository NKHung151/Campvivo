import type { Metadata } from "next";
import { Shell } from "@/components/features/layout/Shell";
import { SmartLink } from "@/components/ui/SmartLink";
import { BrandStrip } from "@/components/features/catalog/LandingView";
import { getBrandIndex } from "@/services/catalogService";

export const metadata: Metadata = { title: "Thương hiệu | Campvivo" };

/** /brands — mọi hãng có sản phẩm đang bán (nhiều sản phẩm trước) + dải sản phẩm của vài hãng lớn nhất. */
export default async function BrandIndexPage() {
  const idx = await getBrandIndex();
  return (
    <Shell page="brand">
      <div className="pageContent">
        <div id="BrandIndex" className="container">
          <div className="cv-brand-index-head">
            <h1>Thương hiệu</h1>
            <p>{idx.items.length} thương hiệu trang thiết bị dã ngoại đang bán tại Campvivo.</p>
          </div>
          <div className="cv-brand-index">
            {idx.items.map((b) => (
              <SmartLink className="cv-brand-index-item" href={b.href} key={b.href} title={`Sản phẩm ${b.name}`}>
                <span className="cv-brand-index-name">{b.name}</span>
                <span className="cv-brand-index-count">{b.productCount} sản phẩm</span>
              </SmartLink>
            ))}
          </div>
          <div id="SubBrandCateIndex">
            {idx.carousels.map((c) => (
              <BrandStrip key={c.title} title={c.title} href={c.href} items={c.items} />
            ))}
          </div>
        </div>
      </div>
    </Shell>
  );
}
