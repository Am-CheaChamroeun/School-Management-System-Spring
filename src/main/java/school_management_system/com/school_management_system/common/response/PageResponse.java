package school_management_system.com.school_management_system.common.response;

import java.util.List;

import org.springframework.data.domain.Page;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class PageResponse<T> {
    private List<T> data;
    private PageMetadata metadata;

    public static <T> PageResponse<T> from(Page<T> page) {
        PageMetadata metadata = new PageMetadata(
                page.getNumber() + 1,
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages(),
                page.isFirst(),
                page.isLast(),
                page.hasNext(),
                page.hasPrevious());
        return new PageResponse<>(page.getContent(), metadata);
    }
}
