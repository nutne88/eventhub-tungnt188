package com.eventhub.dto.common;

import org.springframework.data.domain.Page;

import java.util.List;

/**
 * Stable, documented pagination envelope returned to clients instead of
 * Spring Data's Page (which would leak implementation details).
 */
public record PageResponse<T>(
        List<T> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean last
) {
    public static <T> PageResponse<T> of(Page<T> page) {
        return new PageResponse<>(
                page.getContent(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages(),
                page.isLast()
        );
    }
}
