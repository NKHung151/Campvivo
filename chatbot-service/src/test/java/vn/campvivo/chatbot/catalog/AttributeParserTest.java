package vn.campvivo.chatbot.catalog;

import org.junit.jupiter.api.Test;
import vn.campvivo.chatbot.catalog.AttributeParser.Attributes;
import vn.campvivo.chatbot.catalog.CatalogModels.Spec;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** D-54: đọc thông số từ giá trị THẬT trong seed V3 (ghi lẫn lộn đơn vị, khoảng, nhiều biến thể, giá trị rác). */
class AttributeParserTest {

    private static List<Spec> spec(String name, String value) {
        return List.of(new Spec(name, value));
    }

    @Test
    void weightInGramsFromMessySeedValues() {
        assertThat(AttributeParser.weightGrams(spec("Trọng lượng", "280g"))).isEqualTo(280);
        assertThat(AttributeParser.weightGrams(spec("Trọng lượng", "~ 600g"))).isEqualTo(600);
        assertThat(AttributeParser.weightGrams(spec("Trọng lượng", "1,5 kg"))).isEqualTo(1500);
        assertThat(AttributeParser.weightGrams(spec("Trọng lượng", "5.8kg (đã bao gồm túi đựng)"))).isEqualTo(5800);
        assertThat(AttributeParser.weightGrams(spec("Trọng Lượng", "900g/bộ"))).isEqualTo(900);
        assertThat(AttributeParser.weightGrams(spec("Khối lượng tịnh", "142g"))).isEqualTo(142);
        // Khoảng / nhiều biến thể → nhỏ nhất (có ít nhất một loại đạt)
        assertThat(AttributeParser.weightGrams(spec("Trọng lượng", "32-36g"))).isEqualTo(32);
        assertThat(AttributeParser.weightGrams(spec("Trọng lượng", "0.195 kg 0.411 kg 0.854 kg"))).isEqualTo(195);
        // Rác → không đoán
        assertThat(AttributeParser.weightGrams(spec("Trọng lượng", "n/a"))).isNull();
        assertThat(AttributeParser.weightGrams(spec("Trọng lượng", "Áo mưa balo 30 - 50L Raincover - 7692"))).isNull();
        // Không phải trọng lượng cả sản phẩm
        assertThat(AttributeParser.weightGrams(spec("Trọng lượng lông", "400g"))).isNull();
        assertThat(AttributeParser.weightGrams(spec("Tải trọng", "120kg"))).isNull();
        assertThat(AttributeParser.weightGrams(spec("Cân nặng", "14kg"))).isNull();
    }

    @Test
    void volumeInLitersFromSpecsThenName() {
        assertThat(AttributeParser.volumeLiters("x", spec("Dung tích", "350ml"))).isEqualTo(0.35);
        assertThat(AttributeParser.volumeLiters("x", spec("Dung tích", "800 (ml)"))).isEqualTo(0.8);
        assertThat(AttributeParser.volumeLiters("x", spec("Dung tích", "32 Oz (946ml)"))).isEqualTo(0.946);
        assertThat(AttributeParser.volumeLiters("x", spec("Dung tích", "05 lít"))).isEqualTo(5.0);
        assertThat(AttributeParser.volumeLiters("x", spec("Dung tích", "28 Lít (Chứa khoảng 41 lon)"))).isEqualTo(28.0);
        assertThat(AttributeParser.volumeLiters("x", spec("Dung tích", "10L 20L"))).isEqualTo(20.0);
        assertThat(AttributeParser.volumeLiters("x", spec("Thể tích", "30 - 50L"))).isEqualTo(50.0);
        assertThat(AttributeParser.volumeLiters("x", spec("Thể tích", "2.5 pint (1700 ml)"))).isEqualTo(1.7);
        assertThat(AttributeParser.volumeLiters("x", spec("Kích thước + Dung tích", "220 x 60 x 120 cm / 2L")))
                .isEqualTo(2.0);
        // Không có spec → đọc tên
        assertThat(AttributeParser.volumeLiters("Ba lô 30L Coleman CBB0031BK - Đen", List.of())).isEqualTo(30.0);
        assertThat(AttributeParser.volumeLiters("Ấm nước dã ngoại 2.8L Petromax Perkomax LE28", List.of()))
                .isEqualTo(2.8);
        // "Thể tích ba lô phù hợp" của áo mưa không phải dung tích của chính nó
        assertThat(AttributeParser.volumeLiters("Áo trùm", spec("Thể tích ba lô phù hợp", "30-50L"))).isNull();
        assertThat(AttributeParser.volumeLiters("Lều 1 người Coleman", List.of())).isNull();
        assertThat(AttributeParser.volumeLiters("Áo mưa balo 30-50L Ryder Rucksack Raincover M F1002 - 6699",
                spec("Thể tích", "30-50L"))).isNull();
    }

    @Test
    void comfortTemperatureIgnoresColorTemperatureAndStoveHeat() {
        assertThat(AttributeParser.comfortTempC("Túi ngủ", spec("Nhiệt độ thoải mái", "10° C"))).isEqualTo(10);
        assertThat(AttributeParser.comfortTempC("Túi ngủ", spec("Nhiệt độ thoải mái", "25 độ C"))).isEqualTo(25);
        assertThat(AttributeParser.comfortTempC("Túi ngủ", spec("Nhiệt độ giới hạn", "0°C"))).isEqualTo(0);
        // Khoảng → số cao hơn (an toàn cho khách)
        assertThat(AttributeParser.comfortTempC("Túi ngủ", spec("Nhiệt độ (ºC)", "-20ºC đến -5ºC"))).isEqualTo(-5);
        assertThat(AttributeParser.comfortTempC("Túi ngủ", spec("Nhiệt độ", "12~25 độ C"))).isEqualTo(25);
        // Thoải mái ưu tiên hơn giới hạn
        assertThat(AttributeParser.comfortTempC("Túi ngủ", List.of(new Spec("Nhiệt độ giới hạn", "0°C"),
                new Spec("Nhiệt độ thoải mái", "5°C")))).isEqualTo(5);
        // Tên: "ấm áp tới 0°C"; mã sản phẩm C25 không phải nhiệt độ
        assertThat(AttributeParser.comfortTempC("Túi ngủ lông ngỗng Naturehike NH18C400-D siêu nhẹ, ấm áp tới 0°C",
                List.of())).isEqualTo(0);
        assertThat(AttributeParser.comfortTempC("Túi ngủ Coleman C25 - 24090A", List.of())).isNull();
        // Không phải nhiệt độ túi ngủ
        assertThat(AttributeParser.comfortTempC("Đèn", spec("Nhiệt độ màu", "3000K"))).isNull();
        assertThat(AttributeParser.comfortTempC("Bếp khò", spec("Nhiệt độ", "lên tới 1300˚ C"))).isNull();
        assertThat(AttributeParser.comfortTempC("Đèn", spec("Nhiệt độ hoạt động", "-10°C đến 40°C"))).isNull();
    }

    @Test
    void parseCombinesNameAndSpecs() {
        Attributes a = AttributeParser.parse("Lều 1 người Coleman Instant up Dome S",
                List.of(new Spec("Trọng lượng", "4000g"), new Spec("Chất liệu", "Polyester")));
        assertThat(a.people()).isEqualTo(1);
        assertThat(a.weightGrams()).isEqualTo(4000);
        assertThat(a.volumeLiters()).isNull();
        assertThat(a.comfortTempC()).isNull();
        assertThat(AttributeParser.parse("Thuyền Kayak 2 người Pelican", null).people()).isEqualTo(2);
    }
}
