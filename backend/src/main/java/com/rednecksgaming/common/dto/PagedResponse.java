// Written By: RachitSWE
// LICENSE: All rights reserved
// Year: 2026
package com.rednecksgaming.common.dto;

import org.springframework.data.domain.Page;

import java.util.List;

/**
 * Stable API DTO mirroring Spring Data {@link Page} metadata without triggering
 * Spring Data's {@code PageModule$WarningLoggingModifier} serialization warning.
 * Fields match the frontend {@code PageData<T>} TypeScript interface 1:1.
 *
 * @param content       Current page items
 * @param totalElements Total matching items across all pages
 * @param totalPages    Total page count
 * @param size          Requested page size
 * @param number        Zero-based page index
 * @param first         Whether this is the first page
 * @param last          Whether this is the last page
 * @param empty         Whether {@code content} is empty
 */
public record PagedResponse<T>(
        List<T> content,
        long totalElements,
        int totalPages,
        int size,
        int number,
        boolean first,
        boolean last,
        boolean empty
) {
    /**
     * Converts a Spring Data {@link Page} into an immutable {@link PagedResponse}.
     *
     * @param page Spring Data page instance
     * @param <T>  Element type
     * @return Stable DTO representation
     */
    public static <T> PagedResponse<T> from(Page<T> page) {
        return new PagedResponse<>(
                page.getContent(),
                page.getTotalElements(),
                page.getTotalPages(),
                page.getSize(),
                page.getNumber(),
                page.isFirst(),
                page.isLast(),
                page.isEmpty()
        );
    }
}
