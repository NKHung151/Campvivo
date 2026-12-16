"use client";

import { useCallback, useEffect, useState } from "react";
import dynamic from "next/dynamic";
import dayjs from "dayjs";
import { Alert, App, Button, Card, Empty, Space, Spin, Statistic, Switch, Tooltip, Typography } from "antd";
import { getChatbotSettings, getOpenAiCosts, updateChatbotSettings } from "@/services/admin/adminChatbotService";
import { getErrorMessage } from "@/lib/errorMessages";
import { formatCost } from "@/lib/format";
import type { AnalyticsGroupBy } from "@/types/api/analytics";
import type { OpenAiCostReport } from "@/types/api/chatbot";
import type { CostPoint } from "./OpenAiCostChart";

/** recharts tải lười, giữ khung cao 280px lúc tải (giống RevenueChart). */
const OpenAiCostChart = dynamic(() => import("@/components/admin/dashboard/OpenAiCostChart"), {
  ssr: false,
  loading: () => (
    <div className="cv-dash-center" style={{ height: 280 }}>
      <Spin />
    </div>
  ),
});

/** Ngày "2026-10-17" → khoá nhóm + nhãn theo cách xem của dashboard. */
function bucketOf(date: string, g: AnalyticsGroupBy): { key: string; label: string } {
  const d = dayjs(date);
  if (g === "year") return { key: d.format("YYYY"), label: d.format("YYYY") };
  if (g === "month") return { key: d.format("YYYY-MM"), label: d.format("MM/YYYY") };
  return { key: date, label: d.format("DD/MM") };
}

function groupCosts(report: OpenAiCostReport, g: AnalyticsGroupBy): CostPoint[] {
  const points = new Map<string, CostPoint>();
  for (const day of report.days) {
    const { key, label } = bucketOf(day.date, g);
    const p = points.get(key) ?? { label, amount: 0 };
    p.amount += day.amount;
    points.set(key, p);
  }
  return Array.from(points.values());
}

/**
 * Thẻ "Chi phí OpenAI" của dashboard (D-55): số tiền thật OpenAI tính (Costs API, ngày UTC) trong khoảng ngày đang xem,
 * cùng cách gom ngày / tháng / năm với biểu đồ doanh thu. Góc phải: công tắc bật/tắt chatbot cho khách.
 */
export function OpenAiCostCard({ from, to, groupBy }: { from: string; to: string; groupBy: AnalyticsGroupBy }) {
  const { message, modal } = App.useApp();
  const [enabled, setEnabled] = useState<boolean | null>(null);
  const [settingsError, setSettingsError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);
  const [report, setReport] = useState<OpenAiCostReport | null>(null);
  const [costError, setCostError] = useState<string | null>(null);
  const [reload, setReload] = useState(0);

  useEffect(() => {
    let alive = true;
    getChatbotSettings()
      .then((s) => alive && setEnabled(s.enabled))
      .catch((e) => alive && setSettingsError(getErrorMessage(e)));
    return () => {
      alive = false;
    };
  }, []);

  useEffect(() => {
    let alive = true;
    setReport(null);
    setCostError(null);
    getOpenAiCosts({ from, to })
      .then((r) => alive && setReport(r))
      .catch((e) => alive && setCostError(getErrorMessage(e)));
    return () => {
      alive = false;
    };
  }, [from, to, reload]);

  const save = useCallback(
    async (next: boolean) => {
      setSaving(true);
      try {
        const s = await updateChatbotSettings(next);
        setEnabled(s.enabled);
        message.success(s.enabled ? "Đã bật chatbot." : "Đã tắt chatbot. Khách không còn thấy nút chat.");
      } catch (e) {
        message.error(getErrorMessage(e));
      } finally {
        setSaving(false);
      }
    },
    [message],
  );

  const onToggle = (next: boolean) => {
    if (next) {
      void save(true);
      return;
    }
    modal.confirm({
      title: "Tắt chatbot?",
      content: "Khách hàng sẽ không thấy nút chat và không gửi được tin nhắn cho tới khi bạn bật lại.",
      okText: "Tắt chatbot",
      okButtonProps: { danger: true },
      cancelText: "Huỷ",
      onOk: () => save(false),
    });
  };

  const toggle = (
    <Space size={8}>
      <Typography.Text type="secondary">Chatbot</Typography.Text>
      <Tooltip title={settingsError ? `Không tải được trạng thái: ${settingsError}` : undefined}>
        <Switch
          checked={enabled === true}
          loading={(enabled === null && !settingsError) || saving}
          disabled={!!settingsError}
          checkedChildren="Bật"
          unCheckedChildren="Tắt"
          onChange={onToggle}
          aria-label="Bật/tắt chatbot"
        />
      </Tooltip>
    </Space>
  );

  const currency = report?.currency ?? "usd";
  const points = report?.configured ? groupCosts(report, groupBy) : [];

  return (
    <Card title="Chi phí OpenAI" extra={toggle} style={{ marginTop: 16 }}>
      {costError ? (
        <Alert
          type="error"
          showIcon
          message="Không tải được chi phí OpenAI"
          description={costError}
          action={
            <Button size="small" onClick={() => setReload((n) => n + 1)}>
              Thử lại
            </Button>
          }
        />
      ) : !report ? (
        <div className="cv-dash-center" style={{ height: 280 }}>
          <Spin />
        </div>
      ) : !report.configured ? (
        <Alert
          type="info"
          showIcon
          message="Chưa cấu hình xem chi phí"
          description={
            <>
              Điền <Typography.Text code>OPENAI_ADMIN_KEY</Typography.Text> (Admin key <Typography.Text code>sk-admin-…</Typography.Text>,
              chủ tổ chức OpenAI tạo) trong file <Typography.Text code>.env</Typography.Text> ở gốc dự án rồi khởi động lại
              chatbot-service.
            </>
          }
        />
      ) : (
        <>
          <Statistic title="Tổng trong khoảng" value={formatCost(report.total, currency)} />
          <div style={{ marginTop: 16 }}>
            {report.total === 0 ? (
              <Empty description="Không phát sinh chi phí trong khoảng này" />
            ) : (
              <OpenAiCostChart data={points} currency={currency} />
            )}
          </div>
        </>
      )}
    </Card>
  );
}
