"use client";

import { useState } from "react";
import type { FilterGroup } from "@/lib/listingFilters";

/** Số lựa chọn hiện sẵn; nhiều hơn thì gập sau nút "Xem thêm". */
const VISIBLE = 8;

/** Một nhóm lọc ở cột trái: tiêu đề bấm để gập / mở, các ô chọn kèm số sản phẩm. */
export function FilterGroupBox({ group, selected, onToggle }: { group: FilterGroup; selected: string[]; onToggle: (value: string) => void }) {
  const [open, setOpen] = useState(true);
  const [all, setAll] = useState(false);
  // Chỉ gập khi thật sự giấu được từ 2 mục; mục đang chọn luôn hiện
  const foldable = group.options.length > VISIBLE + 1;
  const shown = !foldable || all ? group.options : group.options.filter((o, i) => i < VISIBLE || selected.includes(o.value));
  return (
    <section className="cv-fgroup">
      <button type="button" className={`cv-fgroup-title${open ? " open" : ""}`} aria-expanded={open} onClick={() => setOpen((v) => !v)}>
        {group.title}
      </button>
      {open && (
        <div role="group" aria-label={group.title}>
          {shown.map((o) => {
            const on = selected.includes(o.value);
            return (
              <button
                key={o.value}
                type="button"
                role="checkbox"
                aria-checked={on}
                className="cv-fopt"
                disabled={!on && o.count === 0}
                onClick={() => onToggle(o.value)}
              >
                <span className="box" aria-hidden="true" />
                <span className="name">{o.label}</span>
                <span className="count">{o.count}</span>
              </button>
            );
          })}
          {foldable && (
            <button type="button" className="cv-fmore" onClick={() => setAll((v) => !v)}>
              {all ? "Thu gọn" : `Xem thêm ${group.options.length - shown.length} thương hiệu`}
            </button>
          )}
        </div>
      )}
    </section>
  );
}
