"use client";
/* eslint-disable @next/next/no-img-element -- catalogue imagery is served as-is */

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useCallback, useEffect, useState } from "react";
import type { HomeData, ProductCard } from "@/types/shop";
import { productHref } from "@/lib/format";
import { OwlCarousel } from "@/components/ui/OwlCarousel";
import { FlashCard, HomeCard } from "@/components/features/catalog/ProductCard";
import { SmartLink } from "@/components/ui/SmartLink";

/**
 * Đầu trang chủ. Có chiến dịch đang chạy kèm banner (admin tải ở trang Chiến dịch) → hiện banner đầu tiên, bấm tới trang
 * chiến dịch. Chưa có → khối giới thiệu Campvivo với ảnh ghép từ sản phẩm bán chạy và các nút vào nhanh.
 */
export function HomeHero({ banners, images }: { banners: { href: string; img: string; title: string }[]; images: string[] }) {
  if (banners.length) {
    const b = banners[0];
    return (
      <div className="cv-home-hero cv-home-hero--banner">
        <SmartLink href={b.href} title={b.title}>
          <img alt={b.title} src={b.img} />
        </SmartLink>
      </div>
    );
  }
  return (
    <div className="cv-home-hero">
      <div className="container cv-home-hero-in">
        <div className="cv-home-hero-text">
          <h2>Trang bị đúng cho mỗi chuyến đi</h2>
          <p>Lều, túi ngủ, balo, đồ nấu ăn và combo đóng gói sẵn cho cắm trại, leo núi, trekking — giao hàng toàn quốc.</p>
          <div className="cv-home-hero-actions">
            <Link className="cv-btn" href="/products">
              Xem sản phẩm
            </Link>
            <Link className="cv-btn ghost" href="/combos">
              Combo trọn bộ
            </Link>
            <Link className="cv-btn ghost" href="/promotions">
              Đang giảm giá
            </Link>
          </div>
        </div>
        {images.length > 0 && (
          <div className="cv-home-hero-pics" aria-hidden="true">
            {images.map((src) => (
              <img key={src} alt="" src={src} loading="eager" />
            ))}
          </div>
        )}
      </div>
    </div>
  );
}

/** Tên các hãng đang bán (nhiều sản phẩm trước) — DB không lưu logo hãng (D-16). */
export function BrandNames({ brands }: { brands: { name: string; href: string }[] }) {
  if (!brands.length) return null;
  return (
    <nav className="cv-home-brands" aria-label="Thương hiệu">
      {brands.map((b) => (
        <SmartLink key={b.href} href={b.href} title={`Sản phẩm ${b.name}`}>
          {b.name}
        </SmartLink>
      ))}
      <SmartLink className="cv-home-brands-all" href="/brands">
        Tất cả thương hiệu »
      </SmartLink>
    </nav>
  );
}

/**
 * Đếm ngược tới `iso` (hạn chiến dịch kết thúc sớm nhất): [ngày, giờ, phút, giây]. Hết giờ → tải lại dữ liệu trang
 * (sản phẩm của chiến dịch vừa hết trở về giá gốc, bộ đếm chuyển sang chiến dịch kế tiếp).
 */
function useCampaignCountdown(iso: string | null | undefined, onEnd: () => void) {
  const [left, setLeft] = useState<[number, string, string, string] | null>(null);
  useEffect(() => {
    if (!iso) return;
    const end = new Date(iso).getTime();
    let ended = false;
    const tick = () => {
      const s = Math.max(0, Math.floor((end - Date.now()) / 1000));
      const pad = (n: number) => String(n).padStart(2, "0");
      setLeft([Math.floor(s / 86_400), pad(Math.floor(s / 3600) % 24), pad(Math.floor((s % 3600) / 60)), pad(s % 60)]);
      if (s === 0 && !ended) {
        ended = true;
        onEnd();
      }
    };
    tick();
    const t = setInterval(tick, 1000);
    return () => clearInterval(t);
  }, [iso, onEnd]);
  return left;
}

export function FlashSale({ data }: { data: HomeData["flashSale"] }) {
  const router = useRouter();
  const refresh = useCallback(() => router.refresh(), [router]);
  const left = useCampaignCountdown(data.endsAt, refresh);
  const buy = (p: ProductCard) => router.push(productHref(p.slug));
  return (
    <div className="ChuongTrinhGiamGiaTrangChu">
      <h2 className="head">
        <SmartLink className="name" href={data.href}>
          {data.title}{" "}
        </SmartLink>
      </h2>
      <SmartLink className="cvFlashMore" href={data.href}>
        Xem tất cả »
      </SmartLink>
      {data.endsAt && (
        <div className="promotion-time">
          <div className="promotion-time-remain">
            Chỉ còn: {left && left[0] > 0 && <span className="remain-days">{left[0]} ngày</span>}
            <span className="remain-hours">{left?.[1] ?? "--"}</span>:<span className="remain-minutes">{left?.[2] ?? "--"}</span>:
            <span className="remain-seconds">{left?.[3] ?? "--"}</span>
          </div>
        </div>
      )}
      <OwlCarousel className="list" items={5} margin={15} nav dots responsive={{ 0: 2, 768: 3, 1024: 5 }}>
        {data.items.map((p) => (
          <FlashCard key={p.slug} p={p} onBuy={buy} />
        ))}
      </OwlCarousel>
    </div>
  );
}

export function ProductGroups({ groups }: { groups: HomeData["groups"] }) {
  return (
    <div id="SubProductGroupHomepageInBannerNew">
      {groups.map((g) => (
        <div className="owl-style-home" key={g.title}>
          <div className="headcate">
            <SmartLink className="name" href={g.href}>
              <h2 className="inherit">{g.title}</h2>
            </SmartLink>
            <p className="descCate">{g.desc}</p>
            <SmartLink className="more" href={g.href}>
              Xem tất cả »
            </SmartLink>
          </div>
          <OwlCarousel items={5} margin={15} autoplay={5000} responsive={{ 0: 2, 768: 3, 1024: 5 }}>
            {g.items.map((p) => (
              <HomeCard key={p.slug} p={p} />
            ))}
          </OwlCarousel>
        </div>
      ))}
    </div>
  );
}
