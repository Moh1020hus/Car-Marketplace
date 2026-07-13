package com.souqsayarat.listing;

public record ListingSearchCriteria(
        String make,
        String model,
        String city,
        Double minPrice,
        Double maxPrice,
        Integer minYear,
        Integer maxYear
) {
}
