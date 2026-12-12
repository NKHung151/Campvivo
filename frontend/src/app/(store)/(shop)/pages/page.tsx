import type { Metadata } from "next";
import { Shell } from "@/components/features/layout/Shell";
import { SmartLink } from "@/components/ui/SmartLink";
import { listInfoPages } from "@/services/articleApi";
import { groupInfoPages } from "@/lib/infoPages";
import { INFO_PAGES_LABEL } from "@/lib/articles";
import { infoPageHref } from "@/lib/format";

export const metadata: Metadata = {
  title: `${INFO_PAGES_LABEL} | Campvivo`,
  description: "Chính sách đổi trả, giao hàng, thanh toán, bảo mật và câu hỏi thường gặp tại Campvivo.",
};

/**
 * /pages — trang tổng hợp mọi chính sách, chia nhóm, mỗi mục kèm tóm tắt một dòng (D-50). Lối vào: link "Hỗ trợ & chính sách"
 * trên header, đường dẫn của từng trang chính sách, footer.
 */
export default async function InfoPagesIndex() {
  const groups = groupInfoPages(await listInfoPages());
  return (
    <Shell page="info">
      <div className="pageContent">
        <div id="Breadcrumb">
          <div className="road">
            <SmartLink className="lv1" href="/" title="Trang chủ">
              Trang chủ
            </SmartLink>{" "}
            <span className="lv1 arrow">{INFO_PAGES_LABEL}</span>
          </div>
        </div>
        <div className="container cv-info-hub">
          <h1>{INFO_PAGES_LABEL}</h1>
          <p className="cv-info-hub-desc">
            Mọi thông tin về đặt hàng, giao hàng, thanh toán và đổi trả ở một chỗ. Cần hỏi thêm? Nhắn cho nhân viên qua chat hỗ trợ.
          </p>
          {groups.length === 0 ? (
            <p className="cv-empty">Chưa có trang chính sách nào.</p>
          ) : (
            groups.map((g) => (
              <section className="cv-info-hub-group" key={g.title}>
                <h2>{g.title}</h2>
                <div className="cv-info-hub-list">
                  {g.pages.map((p) => (
                    <SmartLink className="cv-info-hub-item" href={infoPageHref(p.slug)} key={p.id} title={p.title}>
                      <span className="cv-info-hub-title">{p.title}</span>
                      {p.summary && <span className="cv-info-hub-summary">{p.summary}</span>}
                    </SmartLink>
                  ))}
                </div>
              </section>
            ))
          )}
        </div>
      </div>
    </Shell>
  );
}
