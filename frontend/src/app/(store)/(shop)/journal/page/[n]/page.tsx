import type { Metadata } from "next";
import { ArticleListPage, listMetadata, parsePage } from "@/components/features/blog/articlePages";

type Props = { params: { n: string } };

export function generateMetadata({ params }: Props): Metadata {
  return listMetadata("JOURNAL", Number(params.n) || 1);
}

/** /journal/page/[n] — trang n của danh sách bài Hành trình (FR-21a). */
export default function Page({ params }: Props) {
  return <ArticleListPage category="JOURNAL" page={parsePage(params.n)} />;
}
