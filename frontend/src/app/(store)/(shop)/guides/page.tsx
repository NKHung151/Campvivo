import type { Metadata } from "next";
import { ArticleListPage, listMetadata } from "@/components/features/blog/articlePages";

export const metadata: Metadata = listMetadata("GUIDE");

/**
 * /guides — Campvivology: lời giới thiệu riêng + danh sách bài "Hướng dẫn chọn đồ" (GUIDE) từ DB (FR-21a).
 * Khối HTML mẫu cũ (campvivology.json) không còn dùng.
 */
export default function GuidesPage() {
  return (
    <ArticleListPage
      category="GUIDE"
      page={1}
      intro={
        <div className="container cv-knowledge-hero">
          <h2 className="cv-knowledge-hero-title">CAMPVIVOLOGY</h2>
          <p className="cv-knowledge-hero-desc">
            Campvivology là góc kiến thức outdoor của Campvivo: hướng dẫn chọn và dùng trang bị cắm trại, leo núi, chèo thuyền… theo
            từng điều kiện thực tế, giúp bạn chuẩn bị đủ và đúng cho mỗi chuyến đi.
          </p>
        </div>
      }
    />
  );
}
