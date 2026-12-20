/** Số Zalo của cửa hàng (`NEXT_PUBLIC_ZALO_PHONE`, xem .env.example). Không cấu hình hoặc sai dạng → null, nơi dùng ẩn nút Zalo. */
const phone = (process.env.NEXT_PUBLIC_ZALO_PHONE ?? "").replace(/\D/g, "");

/** Link mở khung chat Zalo theo số điện thoại. */
export const ZALO_URL = /^(0|84)\d{9}$/.test(phone) ? `https://zalo.me/${phone}` : null;
