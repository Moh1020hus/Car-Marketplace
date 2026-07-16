package com.souqsayarat.integration.web;

import com.souqsayarat.dealer.Dealer;
import com.souqsayarat.dealer.DealerRepository;
import com.souqsayarat.listing.Listing;
import com.souqsayarat.listing.ListingImage;
import com.souqsayarat.listing.ListingImageRepository;
import com.souqsayarat.listing.ListingRepository;
import com.souqsayarat.support.MvcIntegrationTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import java.util.List;

import static com.souqsayarat.support.TestFixtures.dealer;
import static com.souqsayarat.support.TestFixtures.listing;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ListingImageOrderApiIntegrationTests extends MvcIntegrationTestSupport {

    @Autowired
    private DealerRepository dealerRepository;

    @Autowired
    private ListingRepository listingRepository;

    @Autowired
    private ListingImageRepository listingImageRepository;

    /**
     * Verifies the owner reorders images and the new order is persisted and returned.
     *
     * @throws Exception when MockMvc cannot execute a request
     */
    @Test
    void ownerReordersImages() throws Exception {
        Dealer owner = dealerRepository.save(dealer("reorder-owner@example.com"));
        Listing listing = listingRepository.save(listing(owner, "Reorder Make"));
        ListingImage first = persistedImage(listing, 0);
        ListingImage second = persistedImage(listing, 1);
        ListingImage third = persistedImage(listing, 2);
        listingImageRepository.flush();

        mockMvc.perform(put("/api/listings/{id}/images/order", listing.getId())
                        .header("Authorization", authorizationFor(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"imageIds\":[%d,%d,%d]}"
                                .formatted(third.getId(), first.getId(), second.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(third.getId()))
                .andExpect(jsonPath("$[0].sortOrder").value(0))
                .andExpect(jsonPath("$[2].id").value(second.getId()));

        assertThat(listingImageRepository.findById(third.getId()).orElseThrow().getSortOrder()).isZero();
        assertThat(listingImageRepository.findById(first.getId()).orElseThrow().getSortOrder()).isEqualTo(1);
        assertThat(listingImageRepository.findById(second.getId()).orElseThrow().getSortOrder()).isEqualTo(2);
    }

    /**
     * Verifies an id list that omits one of the listing's images is rejected.
     *
     * @throws Exception when MockMvc cannot execute a request
     */
    @Test
    void rejectsIncompleteIdSet() throws Exception {
        Dealer owner = dealerRepository.save(dealer("reorder-partial@example.com"));
        Listing listing = listingRepository.save(listing(owner, "Partial Make"));
        ListingImage kept = persistedImage(listing, 0);
        persistedImage(listing, 1);
        listingImageRepository.flush();

        mockMvc.perform(put("/api/listings/{id}/images/order", listing.getId())
                        .header("Authorization", authorizationFor(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"imageIds\":[%d]}".formatted(kept.getId())))
                .andExpect(status().isBadRequest());
    }

    /**
     * Verifies image ids belonging to another listing are rejected.
     *
     * @throws Exception when MockMvc cannot execute a request
     */
    @Test
    void rejectsForeignImageId() throws Exception {
        Dealer owner = dealerRepository.save(dealer("reorder-foreign@example.com"));
        Listing listing = listingRepository.save(listing(owner, "Foreign Make"));
        Listing other = listingRepository.save(listing(owner, "Other Make"));
        ListingImage own = persistedImage(listing, 0);
        ListingImage foreign = persistedImage(other, 0);
        listingImageRepository.flush();

        mockMvc.perform(put("/api/listings/{id}/images/order", listing.getId())
                        .header("Authorization", authorizationFor(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"imageIds\":[%d,%d]}".formatted(own.getId(), foreign.getId())))
                .andExpect(status().isBadRequest());
    }

    /**
     * Verifies another dealer cannot reorder images they do not own.
     *
     * @throws Exception when MockMvc cannot execute a request
     */
    @Test
    void forbidsNonOwnerReorder() throws Exception {
        Dealer owner = dealerRepository.save(dealer("reorder-victim@example.com"));
        Dealer attacker = dealerRepository.save(dealer("reorder-attacker@example.com"));
        Listing listing = listingRepository.save(listing(owner, "Victim Make"));
        ListingImage image = persistedImage(listing, 0);
        listingImageRepository.flush();

        mockMvc.perform(put("/api/listings/{id}/images/order", listing.getId())
                        .header("Authorization", authorizationFor(attacker))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"imageIds\":[%d]}".formatted(image.getId())))
                .andExpect(status().isForbidden());
    }

    /**
     * Verifies anonymous clients cannot reorder images.
     *
     * @throws Exception when MockMvc cannot execute a request
     */
    @Test
    void rejectsAnonymousReorder() throws Exception {
        mockMvc.perform(put("/api/listings/1/images/order")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"imageIds\":[1]}"))
                .andExpect(status().isUnauthorized());
    }

    /**
     * Verifies an empty id list fails request validation.
     *
     * @throws Exception when MockMvc cannot execute a request
     */
    @Test
    void rejectsEmptyIdList() throws Exception {
        Dealer owner = dealerRepository.saveAndFlush(dealer("reorder-empty@example.com"));
        Listing listing = listingRepository.saveAndFlush(listing(owner, "Empty Make"));

        mockMvc.perform(put("/api/listings/{id}/images/order", listing.getId())
                        .header("Authorization", authorizationFor(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"imageIds\":[]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    /**
     * Persists an image row for a listing at a sort position.
     *
     * @param listing owning listing
     * @param sortOrder initial sort position
     * @return persisted image
     */
    private ListingImage persistedImage(Listing listing, int sortOrder) {
        ListingImage image = new ListingImage();
        image.setListing(listing);
        image.setStorageKey("listings/%d/img-%d.jpg".formatted(listing.getId(), sortOrder));
        image.setSortOrder(sortOrder);
        return listingImageRepository.save(image);
    }
}
