package com.flx.porto.roastflow.common.pagination;

import org.springframework.data.domain.Page;

import java.util.List;
import java.util.function.Function;

// Own record instead of serializing Spring's Page, whose JSON shape is not a stable contract.
public record PageResponse<T>(
        List<T> content,
        int page,
        int size,
        long totalElements,
        int totalPages
) {

    public static <E, T> PageResponse<T> of(Page<E> page, Function<? super E, ? extends T> mapper) {
        return new PageResponse<>(
                page.getContent().stream().<T>map(mapper).toList(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages()
        );
    }
}
