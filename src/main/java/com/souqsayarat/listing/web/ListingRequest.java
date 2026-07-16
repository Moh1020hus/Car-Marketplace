package com.souqsayarat.listing.web;

import com.souqsayarat.listing.BodyType;
import com.souqsayarat.listing.Condition;
import com.souqsayarat.listing.FuelType;
import com.souqsayarat.listing.Transmission;
import com.souqsayarat.listing.application.ListingCommand;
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
    /**
     * Converts the validated HTTP request into a transport-neutral listing command.
     *
     * @return listing command consumed by the write service
     */
    ListingCommand toCommand() {
        return new ListingCommand(
                make, model, year, priceUsd, mileageKm, city, description,
                condition, fuelType, transmission, bodyType);
    }
}
