/** Số Zalo của cửa hàng (`NEXT_PUBLIC_ZALO_PHONE`, xem .env.example). Không cấu hình hoặc sai dạng → null, nơi dùng ẩn nút Zalo. */
const phone = (process.env.NEXT_PUBLIC_ZALO_PHONE ?? "").replace(/\D/g, "");

/** Link mở khung chat Zalo theo số điện thoại. */
export const ZALO_URL = /^(0|84)\d{9}$/.test(phone) ? `https://zalo.me/${phone}` : null;

/** Tên hoặc id Facebook / Trang nhận tin (`NEXT_PUBLIC_MESSENGER_ID`, phần sau facebook.com/). Không cấu hình → null, ẩn link Messenger. */
const messengerId = (process.env.NEXT_PUBLIC_MESSENGER_ID ?? "").trim();

/** Link mở khung chat Messenger. */
export const MESSENGER_URL = /^[A-Za-z0-9.]{3,}$/.test(messengerId) ? `https://m.me/${messengerId}` : null;
