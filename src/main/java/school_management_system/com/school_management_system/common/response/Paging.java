package school_management_system.com.school_management_system.common.response;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import school_management_system.com.school_management_system.common.exception.ApiException;

/** Turns the API's 1-based page and size parameters into a bounded Pageable. */
public final class Paging {

    public static final int MAX_SIZE = 100;

    private Paging() {
    }

    public static Pageable of(int page, int size) {
        validate(page, size);
        return PageRequest.of(page - 1, size);
    }

    public static Pageable of(int page, int size, Sort sort) {
        validate(page, size);
        return PageRequest.of(page - 1, size, sort);
    }

    private static void validate(int page, int size) {
        if (page < 1) {
            throw ApiException.badRequest("page must be 1 or greater");
        }
        if (size < 1 || size > MAX_SIZE) {
            throw ApiException.badRequest("size must be between 1 and " + MAX_SIZE);
        }
    }
}
