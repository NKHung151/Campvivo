import type { Metadata } from "next";
import { notFound } from "next/navigation";
import { Shell } from "@/components/features/layout/Shell";
import { InfoPageView } from "@/components/features/content/InfoPage";
import { getArticleDetail, listInfoPages } from "@/services/articleApi";
import { infoPageHref } from "@/lib/format";
import { routeSlug } from "@/services/catalogService";

type Props = { params: { slug: string } };

/** Chỉ bài loại PAGE (D-50); bài kiến thức trùng slug hoặc không có → 404. Lỗi API → coi như không có (không lộ lỗi). */
async function pageOf(raw: string) {
  const a = await getArticleDetail(routeSlug(raw)).catch(() => null);
  return a && a.category === "PAGE" ? a : null;
}

export async function generateMetadata({ params }: Props): Promise<Metadata> {
  const p = await pageOf(params.slug);
  return p ? { title: `${p.title} | Campvivo`, description: p.summary ?? undefined } : {};
}

/** /pages/[slug] — trang thông tin / chính sách từ DB (bài viết loại PAGE, admin sửa ở trang Bài viết). */
export default async function InfoPageRoute({ params }: Props) {
  const [p, all] = await Promise.all([pageOf(params.slug), listInfoPages()]);
  if (!p) notFound();
  return (
    <Shell page="info">
      <InfoPageView page={p} nav={all.map((a) => ({ name: a.title, href: infoPageHref(a.slug) }))} />
    </Shell>
  );
}
