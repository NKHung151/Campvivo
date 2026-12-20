import type { Metadata } from "next";
import { ArticleListPage, listMetadata, parsePage } from "@/components/features/blog/articlePages";

type Props = { params: { n: string } };

export function generateMetadata({ params }: Props): Metadata {
  return listMetadata("GUIDE", Number(params.n) || 1);
}

/** /guides/page/[n] — trang n của danh sách bài Hướng dẫn chọn đồ (FR-21a). */
export default function Page({ params }: Props) {
  return <ArticleListPage category="GUIDE" page={parsePage(params.n)} />;
}
