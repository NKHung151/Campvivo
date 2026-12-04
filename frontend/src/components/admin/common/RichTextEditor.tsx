"use client";

import dynamic from "next/dynamic";
import { Skeleton } from "antd";
import type { ComponentProps } from "react";
import type { RichTextEditor as Impl } from "@/components/admin/common/RichTextEditorImpl";

/**
 * Trình soạn thảo trực quan (TipTap) — TẢI LƯỜI: phần TipTap/ProseMirror khá nặng nên chỉ tải khi form thật sự hiện ô soạn,
 * không nằm trong gói JavaScript chung của trang admin. Dùng như cũ trong Form antd (value/onChange là chuỗi HTML);
 * bản đầy đủ ở RichTextEditorImpl.tsx. Không render phía server (editor chỉ chạy trên trình duyệt).
 */
export const RichTextEditor = dynamic<ComponentProps<typeof Impl>>(
  () => import("@/components/admin/common/RichTextEditorImpl").then((m) => m.RichTextEditor),
  {
    ssr: false,
    // Giữ đúng khung (thanh công cụ + vùng soạn) để trang không giật khi editor tải xong
    loading: () => (
      <div className="cv-rte cv-rte-loading" aria-busy="true" aria-label="Đang tải trình soạn thảo">
        <div className="cv-rte-toolbar" />
        <div className="cv-rte-content">
          <Skeleton active title={false} paragraph={{ rows: 6 }} />
        </div>
      </div>
    ),
  }
);
