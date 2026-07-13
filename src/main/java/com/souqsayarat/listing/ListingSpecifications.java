package com.souqsayarat.listing;

import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;

final class ListingSpecifications {

    private ListingSpecifications() {
    }

    static Specification<Listing> matches(ListingSearchCriteria criteria) {
        return (root, query, cb) -> {
            var predicates = cb.conjunction();

            predicates = cb.and(predicates, cb.equal(root.get("status"), ListingStatus.ACTIVE));

            if (criteria.make() != null && !criteria.make().isBlank()) {
                predicates = cb.and(predicates, cb.equal(cb.lower(root.get("make")), criteria.make().toLowerCase()));
            }
            if (criteria.model() != null && !criteria.model().isBlank()) {
                predicates = cb.and(predicates, cb.equal(cb.lower(root.get("model")), criteria.model().toLowerCase()));
            }
            if (criteria.city() != null && !criteria.city().isBlank()) {
                predicates = cb.and(predicates, cb.equal(cb.lower(root.get("city")), criteria.city().toLowerCase()));
            }
            if (criteria.minPrice() != null) {
                predicates = cb.and(predicates, cb.ge(root.get("priceUsd"), BigDecimal.valueOf(criteria.minPrice())));
            }
            if (criteria.maxPrice() != null) {
                predicates = cb.and(predicates, cb.le(root.get("priceUsd"), BigDecimal.valueOf(criteria.maxPrice())));
            }
            if (criteria.minYear() != null) {
                predicates = cb.and(predicates, cb.ge(root.get("year"), criteria.minYear()));
            }
            if (criteria.maxYear() != null) {
                predicates = cb.and(predicates, cb.le(root.get("year"), criteria.maxYear()));
            }

            return predicates;
        };
    }
}
