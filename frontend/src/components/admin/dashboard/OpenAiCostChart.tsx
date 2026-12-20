"use client";

import { Bar, BarChart, CartesianGrid, ResponsiveContainer, Tooltip, XAxis, YAxis } from "recharts";
import { formatCost } from "@/lib/format";

export interface CostPoint {
  label: string;
  amount: number;
}

/**
 * Biểu đồ cột chi phí OpenAI của dashboard (một chuỗi → không chú thích). Tách riêng để tải lười như RevenueChart.
 * `data[].label`: nhãn mốc đã định dạng (17/10, 10/2026, 2026).
 */
export default function OpenAiCostChart({ data, currency }: { data: CostPoint[]; currency: string }) {
  return (
    <ResponsiveContainer width="100%" height={280}>
      <BarChart data={data} margin={{ top: 8, right: 8, left: 0, bottom: 0 }}>
        <CartesianGrid strokeDasharray="3 3" vertical={false} />
        <XAxis dataKey="label" tick={{ fontSize: 12 }} minTickGap={12} />
        <YAxis tickFormatter={(v: number) => formatCost(v, currency)} tick={{ fontSize: 12 }} width={64} />
        <Tooltip
          cursor={{ fill: "rgba(0,0,0,0.04)" }}
          formatter={(v: number) => [formatCost(v, currency), "Chi phí"]}
          labelFormatter={(l: string) => l}
        />
        <Bar dataKey="amount" name="Chi phí" fill="#2f6a3f" radius={[4, 4, 0, 0]} maxBarSize={40} />
      </BarChart>
    </ResponsiveContainer>
  );
}
