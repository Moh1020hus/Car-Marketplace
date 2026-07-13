package com.souqsayarat.saved;

import com.souqsayarat.listing.ListingResponse;

import java.time.Instant;

public record SavedListingResponse(ListingResponse listing, Instant savedAt) {

    static SavedListingResponse from(SavedListing savedListing) {
        return new SavedListingResponse(
                ListingResponse.from(savedListing.getListing()),
                savedListing.getCreatedAt());
    }
}
