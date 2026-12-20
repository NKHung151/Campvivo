"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import type { MenuItem } from "@/types/shop";
import { SmartLink } from "@/components/ui/SmartLink";
import { useShop } from "@/components/features/shop/ShopProvider";
import { useAuth } from "@/components/features/auth/AuthProvider";
import { landingFor } from "@/lib/auth/redirect";
import { CartIcon, ChatIcon, UserIcon } from "@/components/ui/icons";
import { SearchBox } from "@/components/features/layout/SearchBox";
import { NotificationBell } from "@/components/features/notification/NotificationBell";

/** Số cột menu theo số nhóm để hàng cuối không trống nhiều: 1–3 → bấy nhiêu cột; 5, 9, 10 → 5 cột; 6 → 3 cột; còn lại 4. */
function menuColumns(groups: number): number {
  if (groups <= 3) return groups;
  if (groups === 6) return 3;
  return [5, 9, 10].includes(groups) ? 5 : 4;
}

export function Header({ menu, initialQuery = "" }: { menu: MenuItem[]; initialQuery?: string }) {
  const { cartCount, user, ready, openLogin } = useShop();
  const auth = useAuth();
  // Nhân viên / quản trị viên không dùng khu vực tài khoản khách hàng: liên kết dẫn tới trang quản trị.
  const isStaff = auth.user?.role === "ADMIN" || auth.user?.role === "EMPLOYEE";
  const [popOpen, setPopOpen] = useState(false);
  const count = cartCount;

  // campvivo.vn opens the "ĐĂNG NHẬP để có trải nghiệm tốt nhất" popover on each visit until dismissed.
  useEffect(() => {
    if (!ready || user) return;
    try {
      if (!window.sessionStorage.getItem("cv-signin-pop")) setPopOpen(true);
    } catch {
      setPopOpen(true);
    }
  }, [ready, user]);

  const closePop = () => {
    setPopOpen(false);
    try {
      window.sessionStorage.setItem("cv-signin-pop", "1");
    } catch {
      /* ignore */
    }
  };

  return (
    <header>
      <section className="masthead">
        <div className="container">
          <Link className="logo" href="/">
            <span className="cv-logo">Campvivo</span>
          </Link>
          <SearchBox initialQuery={initialQuery} />
          <div className="actions">
            {/* Lối vào nhanh mọi chính sách (đổi trả, giao hàng, thanh toán…) — trang tổng hợp /pages (D-50) */}
            <Link className="action" href="/pages">
              <ChatIcon /> Hỗ trợ &amp; chính sách
            </Link>
            <div className="box-member-header">
              <div className="cv-signin-wrap">
                {user && isStaff ? (
                  // <a>: /admin thuộc root layout khác → tải lại trang để nạp đúng CSS
                  <a className="action" href={landingFor(auth.user!.role)}>
                    <UserIcon /> <span className="cv-user-name" title={user.name}>{user.name}</span>
                  </a>
                ) : user ? (
                  <Link className="action" href="/account">
                    <UserIcon /> <span className="cv-user-name" title={user.name}>{user.name}</span>
                  </Link>
                ) : (
                  <a
                    className="action"
                    href="#"
                    onClick={(e) => {
                      e.preventDefault();
                      closePop();
                      openLogin();
                    }}
                  >
                    <UserIcon /> Đăng nhập
                  </a>
                )}
                <div className={`cv-signin-pop${popOpen && !user ? " open" : ""}`} id="wtSigninPop" style={{ top: 83, right: "calc(50% - 466px)" }}>
                  <button type="button" className="cv-pop-x" onClick={closePop} aria-label="Đóng">
                    ×
                  </button>
                  <div className="cv-pop-title">
                    <b>ĐĂNG NHẬP</b> để có trải nghiệm tốt nhất
                  </div>
                  <ul className="cv-pop-list">
                    <li>Thanh toán nhanh hơn</li>
                    <li>Theo dõi đơn hàng dễ dàng</li>
                  </ul>
                  {(["Tạo tài khoản", "Đăng nhập"] as const).map((t, i) => (
                    <a
                      key={t}
                      className={`cv-pop-btn ${i === 0 ? "cv-pop-primary" : "cv-pop-second"}`}
                      href="#"
                      onClick={(e) => {
                        e.preventDefault();
                        closePop();
                        openLogin();
                      }}
                    >
                      {t}
                    </a>
                  ))}
                </div>
              </div>
            </div>
            {/* Chỉ hiện với khách đã đăng nhập (StoreNotifications bật Provider) */}
            <NotificationBell allHref="/account/notifications" className="action" />
            <Link className="action" href="/cart">
              <CartIcon /> Giỏ hàng (<span className="CountItemsInCart">{count}</span>)
            </Link>
          </div>
        </div>
      </section>
      <section className="menuMain">
        <ul className="container">
          {menu.map((m) => (
            <li key={m.name}>
              <SmartLink className={`item${m.special ? " special" : ""}`} title={m.name} href={m.href}>
                <span className="center">{m.name} </span>
              </SmartLink>
              {m.groups.length > 0 && (
                <div className="submenumain">
                  <div
                    className={
                      // Menu danh mục (D-38): không banner phải, sản phẩm bán chạy kèm ảnh → lưới chiếm hết chiều ngang, số cột theo số nhóm
                      m.groups.some((g) => g.links.some((l) => l.img))
                        ? `leftmenu leftmenu-grid${m.rightHtml ? "" : " leftmenu-full"}${m.groups.length <= 2 ? " leftmenu-wide" : ""}`
                        : `leftmenu${m.rightHtml ? "" : " leftmenu-full"}`
                    }
                    style={{ "--menu-cols": menuColumns(m.groups.length) } as React.CSSProperties}
                  >
                    {m.groups.map((g) => (
                      <div className="cate" key={g.href + g.name}>
                        {g.img && (
                          <div className="catePic">
                            {/* eslint-disable-next-line @next/next/no-img-element */}
                            <img loading="lazy" alt={g.name} width={70} src={g.img} />
                          </div>
                        )}
                        <div className="cateName">
                          <SmartLink className="subcate" title={g.name} href={g.href}>
                            {g.name}
                          </SmartLink>
                          {(g.links.length > 0 || g.more.length > 0) && (
                            <div className="head">
                              {g.links.map((l) =>
                                l.img ? (
                                  <SmartLink key={l.href + l.name} className="subcate2 withPic" title={l.name} href={l.href}>
                                    {/* eslint-disable-next-line @next/next/no-img-element */}
                                    <img loading="lazy" alt="" width={44} height={44} src={l.img} />
                                    <span>{l.name}</span>
                                  </SmartLink>
                                ) : (
                                  <SmartLink key={l.href + l.name} className="subcate2" title={l.name} href={l.href}>
                                    {l.name}
                                  </SmartLink>
                                ),
                              )}
                              {g.more.length > 0 && (
                                <div className="more">
                                  <span className="subcate2 moreBt">More...</span>
                                  <div className="moreHover">
                                    {g.more.map((l) => (
                                      <SmartLink key={l.href + l.name} className="subcate2" title={l.name} href={l.href}>
                                        {l.name}
                                      </SmartLink>
                                    ))}
                                  </div>
                                </div>
                              )}
                            </div>
                          )}
                        </div>
                        <div className="cb" />
                      </div>
                    ))}
                  </div>
                  {m.rightHtml && <div className="rightmenu" dangerouslySetInnerHTML={{ __html: m.rightHtml }} />}
                </div>
              )}
            </li>
          ))}
        </ul>
      </section>
    </header>
  );
}
