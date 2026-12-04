import type { Metadata } from "next";
import { ArticleListPage, listMetadata } from "@/components/features/blog/articlePages";

export const metadata: Metadata = listMetadata("JOURNAL");

/** /journal — danh sách bài Hành trình (FR-21a). */
export default function Page() {
  return <ArticleListPage category="JOURNAL" page={1} />;
}
