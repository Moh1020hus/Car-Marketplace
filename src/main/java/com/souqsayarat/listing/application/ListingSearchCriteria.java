package com.souqsayarat.listing.application;

import com.souqsayarat.listing.BodyType;
import com.souqsayarat.listing.Condition;
import com.souqsayarat.listing.FuelType;
import com.souqsayarat.listing.Transmission;
import com.souqsayarat.shared.error.ApplicationException;
import com.souqsayarat.shared.error.ErrorType;

import java.time.Year;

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

    /**
     * Validates numeric search bounds before they reach database query construction.
     */
    public ListingSearchCriteria {
        if ((minPrice != null && (!Double.isFinite(minPrice) || minPrice < 0))
                || (maxPrice != null && (!Double.isFinite(maxPrice) || maxPrice < 0))) {
            throw new ApplicationException(ErrorType.BAD_REQUEST, "Price filters must be finite and non-negative");
        }
        if (minPrice != null && maxPrice != null && minPrice > maxPrice) {
            throw new ApplicationException(ErrorType.BAD_REQUEST, "Minimum price cannot exceed maximum price");
        }
        int latestYear = Year.now().getValue() + 1;
        if ((minYear != null && (minYear < 1950 || minYear > latestYear))
                || (maxYear != null && (maxYear < 1950 || maxYear > latestYear))) {
            throw new ApplicationException(
                    ErrorType.BAD_REQUEST, "Year filters must be between 1950 and " + latestYear);
        }
        if (minYear != null && maxYear != null && minYear > maxYear) {
            throw new ApplicationException(ErrorType.BAD_REQUEST, "Minimum year cannot exceed maximum year");
        }
        if ((minMileage != null && minMileage < 0) || (maxMileage != null && maxMileage < 0)) {
            throw new ApplicationException(ErrorType.BAD_REQUEST, "Mileage filters must be non-negative");
        }
        if (minMileage != null && maxMileage != null && minMileage > maxMileage) {
            throw new ApplicationException(ErrorType.BAD_REQUEST, "Minimum mileage cannot exceed maximum mileage");
        }
    }
}
