import type { Metadata } from "next";
import { ArticleListPage, listMetadata } from "@/components/features/blog/articlePages";

export const metadata: Metadata = listMetadata("BLOG");

/** /blog — danh sách bài Mẹo & kinh nghiệm (FR-21a). */
export default function Page() {
  return <ArticleListPage category="BLOG" page={1} />;
}
