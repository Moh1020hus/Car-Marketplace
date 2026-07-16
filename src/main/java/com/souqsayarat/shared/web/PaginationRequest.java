package com.souqsayarat.shared.web;

import com.souqsayarat.shared.error.ApplicationException;
import com.souqsayarat.shared.error.ErrorType;
import org.springframework.data.domain.PageRequest;

public record PaginationRequest(int page, int size) {

    private static final int MAX_PAGE_SIZE = 100;

    /**
     * Validates and caps client pagination values before Spring Data receives them.
     *
     * @param page zero-based page index
     * @param size requested page size
     * @return validated pagination request
     */
    public static PaginationRequest of(int page, int size) {
        if (page < 0) {
            throw new ApplicationException(ErrorType.BAD_REQUEST, "Page must be zero or greater");
        }
        if (size < 1) {
            throw new ApplicationException(ErrorType.BAD_REQUEST, "Page size must be at least one");
        }
        return new PaginationRequest(page, Math.min(size, MAX_PAGE_SIZE));
    }

    /**
     * Converts validated values into a Spring Data page request.
     *
     * @return Spring Data pagination request
     */
    public PageRequest toPageRequest() {
        return PageRequest.of(page, size);
    }
}
