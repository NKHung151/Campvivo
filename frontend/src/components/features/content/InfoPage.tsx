"use client";

import { useState } from "react";
import type { LinkItem } from "@/types/shop";
import type { ArticleDetail } from "@/types/api/article";
import { SmartLink } from "@/components/ui/SmartLink";
import { INFO_PAGES_LABEL, articleDate } from "@/lib/articles";
import { infoPageHref } from "@/lib/format";

/**
 * Trang thông tin / chính sách (/pages/[slug]) — nội dung là bài viết loại PAGE trong DB (D-50), admin sửa ở trang Bài viết.
 * Cột trái: mọi trang thông tin để chuyển qua lại; đường dẫn: Trang chủ › Hỗ trợ & chính sách › tên trang.
 */
export function InfoPageView({ page, nav }: { page: ArticleDetail; nav: LinkItem[] }) {
  const [size, setSize] = useState<number | null>(null);
  const current = infoPageHref(page.slug);
  return (
    <div className="pageContent">
      <div>
        <div id="Breadcrumb">
          <div className="road">
            <SmartLink className="lv1" href="/" title="Trang chủ">
              Trang chủ
            </SmartLink>{" "}
            <SmartLink className="lv1 arrow" href="/pages" title={INFO_PAGES_LABEL}>
              {INFO_PAGES_LABEL}
            </SmartLink>{" "}
            <span className="lv1 arrow">{page.title}</span>
          </div>
        </div>
        <div id="ctl00_ctl01_TNDIndex1_pnSingleItem">
          <div className="col1">
            <div className="tndCategories">
              {nav.map((n) => (
                <SmartLink key={n.href} href={n.href} title={n.name} className={n.href === current ? "current" : "nm"}>
                  {n.name}
                </SmartLink>
              ))}
            </div>
          </div>
          <div id="TNDDetail" className="col2">
            <h1 className="title">{page.title}</h1>
            <div className="tool">
              <div className="date">Cập nhật {articleDate(page.publishedAt)}</div>
              <div className="size">
                <a className="NormalSize" href="#" onClick={(e) => (e.preventDefault(), setSize(null))} title="Cỡ chữ mặc định">
                  Cỡ chữ
                </a>
                &nbsp;{" "}
                <a className="SmallSize" href="#" onClick={(e) => (e.preventDefault(), setSize((s) => Math.max(12, (s ?? 16) - 1)))} title="Giảm cỡ chữ">
                  &nbsp;
                </a>{" "}
                <a className="LargeSize" href="#" onClick={(e) => (e.preventDefault(), setSize((s) => Math.min(24, (s ?? 16) + 1)))} title="Tăng cỡ chữ">
                  &nbsp;
                </a>
              </div>
              <div className="cb" />
            </div>
            {page.summary && <p className="cv-info-summary">{page.summary}</p>}
            <div className="contentview TextSize" style={size ? { fontSize: size } : undefined} dangerouslySetInnerHTML={{ __html: page.content }} />
            <p className="cv-info-more">
              Chưa thấy câu trả lời? Xem <SmartLink href="/pages">tất cả chính sách</SmartLink> hoặc nhắn cho nhân viên qua chat hỗ trợ.
            </p>
          </div>
          <div className="cb h20" />
        </div>
      </div>
    </div>
  );
}
