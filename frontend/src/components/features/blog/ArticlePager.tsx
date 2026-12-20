"use client";

import type { Pagination as PaginationInfo } from "@/types/api/common";
import { Pagination } from "@/components/ui/Pagination";

/** Phân trang bài viết: mỗi trang một địa chỉ (`/blog/page/2`), chuyển trang bình thường. */
export function ArticlePager({ pagination, basePath }: { pagination: PaginationInfo; basePath: string }) {
  return (
    <Pagination
      page={pagination.currentPage}
      pages={pagination.totalPages}
      href={(n) => (n === 1 ? basePath : `${basePath}/page/${n}`)}
      total={pagination.totalItems}
      pageSize={pagination.limit}
      unit="bài viết"
    />
  );
}
