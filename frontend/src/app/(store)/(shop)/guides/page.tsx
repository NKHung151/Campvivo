import type { Metadata } from "next";
import { ArticleListPage, listMetadata } from "@/components/features/blog/articlePages";

export const metadata: Metadata = listMetadata("GUIDE");

/** /guides — danh sách bài Hướng dẫn chọn đồ (FR-21a). */
export default function GuidesPage() {
  return <ArticleListPage category="GUIDE" page={1} />;
}
