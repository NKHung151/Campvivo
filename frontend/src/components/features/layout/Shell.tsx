import { getMenu } from "@/services/catalogService";
import { serverGet } from "@/services/serverApi";
import { campaignPromoSlide, interleave, voucherPromoSlide } from "@/lib/promotion";
import { Footer } from "@/components/features/layout/Footer";
import { Header } from "@/components/features/layout/Header";
import { PromoBar } from "@/components/features/layout/PromoBar";
import type { CampaignSummary, PublicVoucher } from "@/types/api/promotion";

/**
 * PromoBar: xen kẽ chiến dịch đang chạy (FR-17) và mã công khai (D-29); cả hai rỗng/lỗi → slide mặc định.
 * Cache 60s để không gọi API mỗi lần render; một nguồn lỗi không làm mất nguồn còn lại.
 */
/** Khi không có chiến dịch / mã công khai nào: một dòng cố định về chính sách giao hàng (dẫn tới trang chính sách trong DB). */
const PROMO_FALLBACK = [
  { href: "/pages/giao-va-nhan-hang-campvivo-vn", html: "Miễn phí giao hàng cho đơn từ <b>1.000.000đ</b> · Đổi trả trong <b>7 ngày</b>" },
];

async function promoSlides(fallback: { href: string; html: string }[] = PROMO_FALLBACK) {
  const [campaigns, vouchers] = await Promise.all([
    serverGet<CampaignSummary[]>("/campaigns", { revalidate: 60 }).catch(() => []),
    serverGet<PublicVoucher[]>("/vouchers/public", { revalidate: 60 }).catch(() => []),
  ]);
  const slides = interleave(campaigns.map(campaignPromoSlide), vouchers.map(voucherPromoSlide));
  return slides.length ? slides : fallback;
}

/**
 * Page frame shared by every shop route. `page` selects which
 * page stylesheet applies (each is scoped to `.pg-<page>`).
 */
export async function Shell({
  page,
  query,
  children,
}: {
  page: "home" | "shop" | "info" | "news" | "brand" | "guides" | "search" | "journal";
  query?: string;
  children: React.ReactNode;
}) {
  return (
    <div className={`pg-${page}`}>
      <Header menu={await getMenu()} initialQuery={query} />
      <PromoBar slides={await promoSlides()} />
      {children}
      <Footer />
    </div>
  );
}
