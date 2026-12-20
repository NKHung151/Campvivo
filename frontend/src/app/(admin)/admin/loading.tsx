"use client";

import { Card, Skeleton } from "antd";

/**
 * Khung chờ khi chuyển trang trong admin (Next.js tự hiện ngay lúc bấm menu, trong khi trang mới đang tải / biên dịch).
 * Không có file này thì trang cũ đứng yên tới khi trang mới xong — cảm giác như chưa bấm.
 */
export default function AdminLoading() {
  return (
    <div aria-busy="true" aria-label="Đang tải trang">
      <Skeleton.Input active size="large" style={{ width: 280, marginBottom: 20 }} />
      <Card>
        <Skeleton active paragraph={{ rows: 8 }} />
      </Card>
    </div>
  );
}
