package com.souqsayarat.listing;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public record ListingRequest(
        @NotNull Long dealerId,
        @NotBlank String make,
        @NotBlank String model,
        @NotNull @Min(1950) Integer year,
        @NotNull @Positive BigDecimal priceUsd,
        @NotNull @PositiveOrZero Integer mileageKm,
        @NotBlank String city,
        String description
) {
}
