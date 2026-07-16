package com.souqsayarat.listing.application;

import com.souqsayarat.listing.BodyType;
import com.souqsayarat.listing.Condition;
import com.souqsayarat.listing.FuelType;
import com.souqsayarat.listing.Listing;
import com.souqsayarat.listing.ListingStatus;
import com.souqsayarat.listing.Transmission;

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
    /**
     * Maps a listing entity without a resolved cover image.
     *
     * @param listing listing entity
     * @return listing response
     */
    public static ListingResponse from(Listing listing) {
        return from(listing, null);
    }

    /**
     * Maps a listing entity and optional public cover URL to the application read model.
     *
     * @param listing listing entity
     * @param coverImageUrl public cover URL, or {@code null} when absent
     * @return listing response
     */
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
