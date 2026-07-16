package com.souqsayarat.listing.application;

import com.souqsayarat.listing.Listing;
import com.souqsayarat.listing.ListingStatus;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.util.Set;

final class ListingSpecifications {

    /**
     * Prevents instantiation of the specification factory.
     */
    private ListingSpecifications() {
    }

    /**
     * Builds recommendation ordering from boost state, preferred cities, prices, and recency.
     *
     * @param preferredCities normalized preferred city names
     * @param preferredMakes normalized preferred vehicle makes
     * @param minPrice lowest observed preferred price
     * @param maxPrice highest observed preferred price
     * @return active-listing recommendation specification
     */
    static Specification<Listing> recommended(
            Set<String> preferredCities, Set<String> preferredMakes, BigDecimal minPrice, BigDecimal maxPrice) {
        return (root, query, cb) -> {
            Predicate active = cb.equal(root.get("status"), ListingStatus.ACTIVE);

            Predicate cityMatch = preferredCities.isEmpty()
                    ? cb.disjunction()
                    : cb.lower(root.get("city")).in(preferredCities);
            Predicate priceMatch = (minPrice == null || maxPrice == null)
                    ? cb.disjunction()
                    : cb.between(root.get("priceUsd"), minPrice, maxPrice);
            Predicate makeMatch = preferredMakes.isEmpty()
                    ? cb.disjunction()
                    : cb.lower(root.get("make")).in(preferredMakes);

            Expression<Integer> cityScore = cb.selectCase().when(cityMatch, 1).otherwise(0).as(Integer.class);
            Expression<Integer> priceScore = cb.selectCase().when(priceMatch, 1).otherwise(0).as(Integer.class);
            Expression<Integer> makeScore = cb.selectCase().when(makeMatch, 1).otherwise(0).as(Integer.class);

            query.orderBy(
                    cb.desc(root.get("boosted")),
                    cb.desc(makeScore),
                    cb.desc(cityScore),
                    cb.desc(priceScore),
                    cb.desc(root.get("createdAt"))
            );

            return active;
        };
    }

    /**
     * Builds a dynamic active-listing specification from all populated search fields.
     *
     * @param criteria optional search filters
     * @return listing search specification
     */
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
            if (criteria.minMileage() != null) {
                predicates = cb.and(predicates, cb.ge(root.get("mileageKm"), criteria.minMileage()));
            }
            if (criteria.maxMileage() != null) {
                predicates = cb.and(predicates, cb.le(root.get("mileageKm"), criteria.maxMileage()));
            }
            if (criteria.condition() != null) {
                predicates = cb.and(predicates, cb.equal(root.get("condition"), criteria.condition()));
            }
            if (criteria.fuelType() != null) {
                predicates = cb.and(predicates, cb.equal(root.get("fuelType"), criteria.fuelType()));
            }
            if (criteria.transmission() != null) {
                predicates = cb.and(predicates, cb.equal(root.get("transmission"), criteria.transmission()));
            }
            if (criteria.bodyType() != null) {
                predicates = cb.and(predicates, cb.equal(root.get("bodyType"), criteria.bodyType()));
            }

            return predicates;
        };
    }
}
