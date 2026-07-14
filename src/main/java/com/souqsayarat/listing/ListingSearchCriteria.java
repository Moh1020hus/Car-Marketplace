package com.souqsayarat.listing;

public record ListingSearchCriteria(
        String make,
        String model,
        String city,
        Double minPrice,
        Double maxPrice,
        Integer minYear,
        Integer maxYear,
        Integer minMileage,
        Integer maxMileage,
        Condition condition,
        FuelType fuelType,
        Transmission transmission,
        BodyType bodyType
) {
}
