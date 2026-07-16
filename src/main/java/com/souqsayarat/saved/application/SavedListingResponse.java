package com.souqsayarat.saved.application;

import com.souqsayarat.listing.application.ListingResponse;
import com.souqsayarat.saved.SavedListing;

import java.time.Instant;

public record SavedListingResponse(ListingResponse listing, Instant savedAt) {

    /**
     * Maps a saved-listing relationship and nested listing to the application read model.
     *
     * @param savedListing saved-listing entity
     * @return saved listing response
     */
    static SavedListingResponse from(SavedListing savedListing) {
        return new SavedListingResponse(
                ListingResponse.from(savedListing.getListing()),
                savedListing.getCreatedAt());
    }
}
