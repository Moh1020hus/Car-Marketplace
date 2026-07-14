package com.souqsayarat.listing;

import java.math.BigDecimal;
import java.time.Instant;

public record ListingResponse(
        Long id,
        Long dealerId,
        String make,
        String model,
        Integer year,
        BigDecimal priceUsd,
        Integer mileageKm,
        String city,
        String description,
        Condition condition,
        FuelType fuelType,
        Transmission transmission,
        BodyType bodyType,
        ListingStatus status,
        boolean boosted,
        Instant createdAt,
        String coverImageUrl
) {
    public static ListingResponse from(Listing listing) {
        return from(listing, null);
    }

    public static ListingResponse from(Listing listing, String coverImageUrl) {
        return new ListingResponse(
                listing.getId(),
                listing.getDealer().getId(),
                listing.getMake(),
                listing.getModel(),
                listing.getYear(),
                listing.getPriceUsd(),
                listing.getMileageKm(),
                listing.getCity(),
                listing.getDescription(),
                listing.getCondition(),
                listing.getFuelType(),
                listing.getTransmission(),
                listing.getBodyType(),
                listing.getStatus(),
                listing.isBoosted(),
                listing.getCreatedAt(),
                coverImageUrl
        );
    }
}
