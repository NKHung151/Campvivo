"use client";

import { Bar, CartesianGrid, ComposedChart, Legend, Line, ResponsiveContainer, Tooltip, XAxis, YAxis } from "recharts";
import { vnd } from "@/lib/format";
import type { RevenuePoint } from "@/types/api/analytics";

/** 1.250.000 → "1,25tr"; 12.000 → "12k" (trục biểu đồ). */
const shortMoney = (v: number) =>
  v >= 1e9 ? `${+(v / 1e9).toFixed(2)}tỷ` : v >= 1e6 ? `${+(v / 1e6).toFixed(2)}tr` : v >= 1e3 ? `${Math.round(v / 1e3)}k` : `${v}`;

/**
 * Biểu đồ doanh thu (cột) + số đơn hoàn tất (đường) của dashboard. Tách riêng để DashboardView tải lười (recharts khá nặng).
 * `data[].label`: nhãn mốc đã định dạng (17/10, 10/2026, 2026).
 */
export default function RevenueChart({ data }: { data: (RevenuePoint & { label: string })[] }) {
  return (
    <ResponsiveContainer width="100%" height={320}>
      <ComposedChart data={data} margin={{ top: 8, right: 8, left: 0, bottom: 0 }}>
        <CartesianGrid strokeDasharray="3 3" vertical={false} />
        <XAxis dataKey="label" tick={{ fontSize: 12 }} minTickGap={12} />
        <YAxis yAxisId="money" tickFormatter={shortMoney} tick={{ fontSize: 12 }} width={60} />
        <YAxis yAxisId="count" orientation="right" allowDecimals={false} tick={{ fontSize: 12 }} width={36} />
        <Tooltip formatter={(v: number, name: string) => (name === "Doanh thu" ? vnd(v, " ₫") : v)} labelFormatter={(l: string) => l} />
        <Legend />
        <Bar yAxisId="money" dataKey="revenue" name="Doanh thu" fill="#2f6a3f" radius={[3, 3, 0, 0]} maxBarSize={40} />
        <Line yAxisId="count" dataKey="orderCount" name="Số đơn" stroke="#d48806" strokeWidth={2} dot={data.length <= 31} />
      </ComposedChart>
    </ResponsiveContainer>
  );
}
