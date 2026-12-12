package vn.campvivo.chatbot.advisor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import vn.campvivo.chatbot.catalog.CatalogModels.CategoryNode;
import vn.campvivo.chatbot.catalog.CatalogReadPort;

import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Lúc khởi động: cảnh báo slug danh mục trong `chatbot/trip-templates.yml` không còn trong DB. Slug sai không làm app
 * lỗi ({@link ResolvedSlot} bỏ qua) nhưng slot đó thành "hết hàng" — đổi cây danh mục (vd. D-38) phải sửa file mẫu.
 */
@Component
public class TripTemplateCheck {

    private static final Logger log = LoggerFactory.getLogger(TripTemplateCheck.class);

    private final TripTemplateProperties templates;
    private final CatalogReadPort catalog;

    public TripTemplateCheck(TripTemplateProperties templates, CatalogReadPort catalog) {
        this.templates = templates;
        this.catalog = catalog;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void warnUnknownSlugs() {
        try {
            List<String> unknown = unknownSlugs();
            if (!unknown.isEmpty()) {
                log.warn("chatbot/trip-templates.yml có slug danh mục không còn trong DB (slot sẽ coi như hết hàng): {}",
                        unknown);
            }
        } catch (RuntimeException e) {
            log.warn("Không kiểm tra được trip-templates.yml: {}", e.getMessage());
        }
    }

    /** Các mục `<loại chuyến>.<slot>: <slug>` có slug không tồn tại, sắp theo chữ cái. */
    public List<String> unknownSlugs() {
        Set<String> existing = catalog.categories().stream().map(CategoryNode::slug).collect(Collectors.toSet());
        Set<String> unknown = new TreeSet<>();
        templates.templates().forEach((type, template) -> template.slots().forEach(slot ->
                Stream.concat(slot.categories().stream(), slot.exclude().stream())
                        .filter(slug -> !existing.contains(slug))
                        .forEach(slug -> unknown.add(type + "." + slot.key() + ": " + slug))));
        return List.copyOf(unknown);
    }
}
