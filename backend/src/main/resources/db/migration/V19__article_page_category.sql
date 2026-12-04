-- V19 (D-50): thêm loại bài PAGE (trang thông tin: giới thiệu, chính sách đổi trả / giao hàng / thanh toán…) cho bảng
-- articles — admin sửa ở trang Bài viết, cửa hàng hiện ở /pages/<slug>. Không thêm bảng, không thêm cột.
-- Ràng buộc cũ khai báo ngay trong cột ở V12 nên PostgreSQL đặt tên tự động articles_category_check.

ALTER TABLE articles DROP CONSTRAINT articles_category_check;
ALTER TABLE articles
    ADD CONSTRAINT chk_articles_category CHECK (category IN ('BLOG', 'JOURNAL', 'GUIDE', 'PAGE'));
