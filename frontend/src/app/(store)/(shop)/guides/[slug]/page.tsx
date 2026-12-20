import type { Metadata } from "next";
import { ArticleDetailPage, detailMetadata } from "@/components/features/blog/articlePages";

type Props = { params: { slug: string } };

export function generateMetadata({ params }: Props): Promise<Metadata> {
  return detailMetadata("GUIDE", params.slug);
}

/** /guides/[slug] — chi tiết bài Hướng dẫn chọn đồ đã xuất bản (FR-21a); không có / chưa đăng → 404. */
export default function Page({ params }: Props) {
  return <ArticleDetailPage category="GUIDE" slug={params.slug} />;
}
