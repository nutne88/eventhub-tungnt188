package com.eventhub.controller.support;

import com.eventhub.config.PaginationProperties;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;

/**
 * Builds a bounded, deterministically-sorted Pageable from raw query parameters.
 * Kept in the controller layer (HTTP concern) so services stay Pageable-agnostic
 * beyond consuming what they're given.
 */
@Component
public class PageRequestFactory {

    private final PaginationProperties properties;

    public PageRequestFactory(PaginationProperties properties) {
        this.properties = properties;
    }

    public Pageable build(Integer page, Integer size, String sortProperty, Sort.Direction direction) {
        int safePage = (page == null || page < 0) ? 0 : page;
        int requestedSize = (size == null || size <= 0) ? properties.getDefaultPageSize() : size;
        int safeSize = Math.min(requestedSize, properties.getMaxPageSize());

        Sort sort = Sort.by(direction, sortProperty).and(Sort.by(Sort.Direction.ASC, "id"));
        return PageRequest.of(safePage, safeSize, sort);
    }
}
