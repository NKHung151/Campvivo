package vn.campvivo.chatbot.catalog;

import org.junit.jupiter.api.Test;
import vn.campvivo.chatbot.catalog.CatalogModels.CategoryNode;
import vn.campvivo.chatbot.catalog.CategoryResolver.Resolution;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Đổi tên loại hàng khách nói → danh mục (D-51), trên một phần cây danh mục 2 cấp thật (D-38).
 */
class CategoryResolverTest {

    private static final List<CategoryNode> TREE = List.of(
            node(1, null, "Lều & Chỗ ngủ", "leu-cho-ngu"),
            node(2, 1L, "Lều", "leu"),
            node(3, 1L, "Phụ kiện lều", "phu-kien-leu"),
            node(4, 1L, "Túi ngủ", "tui-ngu"),
            node(10, null, "Đèn & Điện tử", "den-dien-tu"),
            node(11, 10L, "Đèn trại", "den-trai"),
            node(12, 10L, "Đèn pin", "den-pin"),
            node(13, 10L, "Đèn đội đầu", "den-doi-dau"),
            node(14, 10L, "Pin sạc", "pin-sac"),
            node(20, null, "Balo & Túi", "balo-tui"),
            node(21, 20L, "Balo", "balo"));

    private static CategoryNode node(long id, Long parent, String name, String slug) {
        String path = parent == null ? "/" + id + "/" : "/" + parent + "/" + id + "/";
        return new CategoryNode(id, parent, name, slug, path);
    }

    private static List<String> names(String input) {
        return CategoryResolver.resolve(input, TREE).names();
    }

    @Test
    void exactNameWinsOverCategoriesThatOnlyContainTheWord() {
        assertThat(names("lều")).containsExactly("Lều");            // không kèm "Phụ kiện lều"
        assertThat(names("LEU")).containsExactly("Lều");
        assertThat(names("tui ngu")).containsExactly("Túi ngủ");
        assertThat(names("ba lô")).containsExactly("Balo");         // bỏ khoảng trắng
    }

    @Test
    void generalWordMatchesAllSubcategoriesButNotTheGroup() {
        assertThat(names("đèn")).containsExactlyInAnyOrder("Đèn trại", "Đèn pin", "Đèn đội đầu");
        assertThat(names("túi ngủ mùa đông")).containsExactly("Túi ngủ");
        // Chỉ khớp danh mục cấp 1 → dùng cấp 1 (lọc theo path lấy cả danh mục con)
        assertThat(names("điện tử")).containsExactly("Đèn & Điện tử");
    }

    @Test
    void slugAndTyposAreAccepted() {
        assertThat(names("den-pin")).containsExactly("Đèn pin");
        assertThat(names("lềuu")).containsExactly("Lều");
    }

    @Test
    void unknownNameGivesSuggestions() {
        Resolution r = CategoryResolver.resolve("xe tăng", TREE);
        assertThat(r.found()).isFalse();
        assertThat(r.suggestions()).isNotEmpty().hasSizeLessThanOrEqualTo(5);
        assertThat(CategoryResolver.resolve("  ", TREE).found()).isFalse();
    }

    @Test
    void detectsQueryThatOnlyRepeatsTheCategory() {
        Resolution tents = CategoryResolver.resolve("lều", TREE);
        assertThat(CategoryResolver.onlyRepeatsCategory("Lều", tents)).isTrue();
        assertThat(CategoryResolver.onlyRepeatsCategory("lều chống mưa", tents)).isFalse();
        assertThat(CategoryResolver.onlyRepeatsCategory(null, tents)).isFalse();
    }
}
