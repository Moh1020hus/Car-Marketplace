package com.souqsayarat.listing.application;

import com.souqsayarat.listing.BodyType;
import com.souqsayarat.listing.Condition;
import com.souqsayarat.listing.FuelType;
import com.souqsayarat.listing.Transmission;

import java.math.BigDecimal;

public record ListingCommand(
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
        BodyType bodyType
) {
}
