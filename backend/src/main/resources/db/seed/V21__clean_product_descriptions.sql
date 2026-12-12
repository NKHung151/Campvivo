-- V21 (seed, chỉ profile dev): dọn mô tả sản phẩm chép từ dữ liệu mẫu ở V3 để cửa hàng chỉ còn dữ liệu của Campvivo.
-- 1. Bỏ ảnh lấy thẳng từ wetrek.vn (máy chủ đó chặn tải ảnh từ trang khác; ảnh sản phẩm thật đã nằm ở bảng images / Cloudinary).
-- 2. Bỏ link (giữ chữ) trỏ tới cấu trúc trang cũ không còn: /categories/…, /brands/…, /blog/…, /journal/…, /san-pham…,
--    link ra trang ngoài, và /products/<slug> hay /pages/<slug> không còn tồn tại. Link tới sản phẩm đang bán, trang thông tin
--    đang có thì giữ.
-- Chạy lại an toàn: dữ liệu đã sạch thì không đổi gì.

-- Phần trong thẻ <a> không vắt qua </a> (PostgreSQL ARE: cả biểu thức theo độ tham lam của lượng từ đầu tiên, nên dùng
-- lookahead thay cho .*? để không gộp nhiều link)
CREATE OR REPLACE FUNCTION pg_temp.unwrap_links(html TEXT, href_re TEXT) RETURNS TEXT AS $$
    SELECT regexp_replace(html, '<a[^>]*href="' || href_re || '"[^>]*>((?:(?!</a>)[\s\S])*)</a>', '\1', 'gi')
$$ LANGUAGE sql IMMUTABLE;

-- 1 + 2a. Ảnh wetrek, link cấu trúc cũ, link ra ngoài
UPDATE products
SET description = pg_temp.unwrap_links(
        pg_temp.unwrap_links(
            regexp_replace(description, '<img[^>]*src="https?://(www\.)?wetrek\.vn[^"]*"[^>]*>', '', 'gi'),
            '/(?:categories|brands|blog|journal|guides)/[^"]*'),
        '(?:/san-pham[^"]*|https?://[^"]*)')
WHERE description ~* 'wetrek\.vn|href="(/(categories|brands|blog|journal|guides)/|/san-pham|https?://)';

-- 2b. Link tới sản phẩm / trang thông tin không còn: kiểm tra từng slug
DO $$
DECLARE
    r RECORD;
    s TEXT;
    html TEXT;
BEGIN
    FOR r IN SELECT id, description FROM products WHERE description ~ 'href="/(products|pages)/' LOOP
        html := r.description;
        FOR s IN SELECT DISTINCT (regexp_matches(r.description, 'href="/products/([a-z0-9-]+)"', 'g'))[1] LOOP
            IF NOT EXISTS (SELECT 1 FROM products p WHERE p.slug = s AND p.is_active) THEN
                html := pg_temp.unwrap_links(html, '/products/' || s);
            END IF;
        END LOOP;
        FOR s IN SELECT DISTINCT (regexp_matches(r.description, 'href="/pages/([a-z0-9-]+)"', 'g'))[1] LOOP
            IF NOT EXISTS (SELECT 1 FROM articles a WHERE a.slug = s AND a.category = 'PAGE' AND a.is_published) THEN
                html := pg_temp.unwrap_links(html, '/pages/' || s);
            END IF;
        END LOOP;
        IF html IS DISTINCT FROM r.description THEN
            UPDATE products SET description = html WHERE id = r.id;
        END IF;
    END LOOP;
END $$;
