package com.flx.porto.roastflow.common.pagination;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

// Bound from ?page=&size=; out-of-range values are rejected with 400 rather than clamped silently.
public record PageQuery(

        @Min(value = 0, message = "Page must not be negative")
        Integer page,

        @Min(value = 1, message = "Size must be at least 1")
        @Max(value = 100, message = "Size must not exceed 100")
        Integer size
) {

    public static final int DEFAULT_SIZE = 20;

    public static PageQuery firstPage() {
        return new PageQuery(0, DEFAULT_SIZE);
    }

    // The sort is fixed per resource and ends with a unique column, so rows never repeat or vanish between pages.
    public Pageable toPageable(Sort sort) {
        return PageRequest.of(page == null ? 0 : page, size == null ? DEFAULT_SIZE : size, sort);
    }
}
