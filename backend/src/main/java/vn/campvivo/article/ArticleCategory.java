package vn.campvivo.article;

/**
 * Phân loại bài viết (D-16): BLOG → /blog, JOURNAL → /journal, GUIDE → /guides; PAGE (D-50) → /pages/{slug} — trang thông
 * tin, chính sách. PAGE không nằm trong danh sách bài kiến thức (GET /articles không lọc loại chỉ trả 3 loại kia).
 */
public enum ArticleCategory {
    BLOG,
    JOURNAL,
    GUIDE,
    PAGE;

    /** Bài kiến thức (không phải trang thông tin). */
    public boolean isKnowledge() {
        return this != PAGE;
    }
}
