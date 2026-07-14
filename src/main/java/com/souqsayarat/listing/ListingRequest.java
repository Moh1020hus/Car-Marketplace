package com.souqsayarat.listing;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public record ListingRequest(
        @NotBlank String make,
        @NotBlank String model,
        @NotNull @Min(1950) Integer year,
        @NotNull @Positive BigDecimal priceUsd,
        @NotNull @PositiveOrZero Integer mileageKm,
        @NotBlank String city,
        String description,
        Condition condition,
        FuelType fuelType,
        Transmission transmission,
        BodyType bodyType
) {
}
