/* eslint-disable @next/next/no-img-element */
import { Shell } from "@/components/features/layout/Shell";
import { SmartLink } from "@/components/ui/SmartLink";
import { BrandNames, FlashSale, HomeHero, ProductGroups } from "@/components/features/home/HomeSections";
import { HomeKnowledge } from "@/components/features/blog/News";
import { getHomeData } from "@/services/catalogService";
import { latestArticles } from "@/services/articleApi";

/**
 * Trang chủ — toàn bộ từ DB: banner chiến dịch (hoặc khối giới thiệu), tên hãng, Flash sale (sản phẩm đang giảm giá),
 * dải sản phẩm (hàng mới + từng nhóm danh mục), ô danh mục nổi bật, bài viết mới.
 */
export default async function HomePage() {
  const [home, articles] = await Promise.all([getHomeData(), latestArticles(4)]);
  return (
    <Shell page="home">
      <HomeHero banners={home.banners} images={home.hero.images} />
      <h1 id="homepage-slogan">
        Sẵn sàng cho <em>mọi hành trình</em>
      </h1>
      <div className="pageContent">
        <div id="page">
          <BrandNames brands={home.brands} />
          {home.flashSale.items.length > 0 && <FlashSale data={home.flashSale} />}
          <ProductGroups groups={home.groups} />
          {home.topCategories.length > 0 && (
            <div className="TopCategory">
              <h2 className="heading">Danh mục nổi bật</h2>
              <div className="group_items">
                {home.topCategories.map((c) => (
                  <SmartLink href={c.href} className="item" key={c.href}>
                    <img loading="lazy" alt={`${c.name} - Campvivo`} width={250} src={c.img} />
                    <h3 className="proName">{c.name}</h3>
                  </SmartLink>
                ))}
              </div>
              <div className="showMore">
                Xem toàn bộ sản phẩm theo danh mục{" "}
                <SmartLink href="/products" className="btShowMore">
                  Xem thêm
                </SmartLink>
              </div>
            </div>
          )}
          {home.banners.length > 1 && (
            <div id="AboveBannerSlide">
              {home.banners.slice(1).map((b) => (
                <div className="itemAdv col-2" key={b.href}>
                  <SmartLink className="imgAdv" href={b.href} title={b.title}>
                    <img loading="lazy" alt={b.title} width={600} src={b.img} />
                  </SmartLink>
                </div>
              ))}
            </div>
          )}
          <HomeKnowledge articles={articles} />
        </div>
      </div>
    </Shell>
  );
}
