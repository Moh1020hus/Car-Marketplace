package com.souqsayarat.integration.web;

import com.souqsayarat.dealer.Dealer;
import com.souqsayarat.dealer.DealerRepository;
import com.souqsayarat.listing.Listing;
import com.souqsayarat.listing.ListingRepository;
import com.souqsayarat.listing.SearchHistoryRepository;
import com.souqsayarat.support.MvcIntegrationTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import java.time.Instant;

import static com.souqsayarat.support.ApiTestRequests.listing;
import static com.souqsayarat.support.TestFixtures.dealer;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ListingApiIntegrationTests extends MvcIntegrationTestSupport {

    @Autowired
    private DealerRepository dealerRepository;

    @Autowired
    private ListingRepository listingRepository;

    @Autowired
    private SearchHistoryRepository searchHistoryRepository;

    /**
     * Verifies authenticated listing creation through security, validation, use-case, and persistence layers.
     *
     * @throws Exception when MockMvc cannot execute the request
     */
    @Test
    void createsListingForAuthenticatedDealer() throws Exception {
        Dealer owner = dealerRepository.saveAndFlush(dealer("create-listing@example.com"));

        mockMvc.perform(post("/api/listings")
                        .header("Authorization", authorizationFor(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(listing("Toyota", "Corolla")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.dealerId").value(owner.getId()))
                .andExpect(jsonPath("$.make").value("Toyota"))
                .andExpect(jsonPath("$.model").value("Corolla"))
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        assertThat(listingRepository.countByDealerIdAndStatus(
                owner.getId(), com.souqsayarat.listing.ListingStatus.ACTIVE)).isEqualTo(1);
    }

    /**
     * Verifies that request validation rejects invalid vehicle data without creating a listing.
     *
     * @throws Exception when MockMvc cannot execute the request
     */
    @Test
    void rejectsInvalidListingPayload() throws Exception {
        Dealer owner = dealerRepository.saveAndFlush(dealer("invalid-listing@example.com"));
        long listingCountBeforeRequest = listingRepository.count();

        mockMvc.perform(post("/api/listings")
                        .header("Authorization", authorizationFor(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "make": "",
                                  "model": "",
                                  "year": 1900,
                                  "priceUsd": -1,
                                  "mileageKm": -5,
                                  "city": ""
                                }
                                """))
                .andExpect(status().isBadRequest());

        assertThat(listingRepository.count()).isEqualTo(listingCountBeforeRequest);
    }

    /**
     * Verifies public search filtering and page serialization against persisted listing data.
     *
     * @throws Exception when MockMvc cannot execute the request
     */
    @Test
    void searchesPublicListingsByMakeAndCity() throws Exception {
        Dealer owner = dealerRepository.save(dealer("search-owner@example.com"));
        Listing toyota = com.souqsayarat.support.TestFixtures.listing(owner, "ApiSearchUniqueMake");
        toyota.setCity("ApiSearchUniqueCity");
        Listing honda = com.souqsayarat.support.TestFixtures.listing(owner, "Honda");
        honda.setCity("Aleppo");
        listingRepository.save(toyota);
        listingRepository.saveAndFlush(honda);

        mockMvc.perform(get("/api/listings")
                        .queryParam("make", "ApiSearchUniqueMake")
                        .queryParam("city", "ApiSearchUniqueCity"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].make").value("ApiSearchUniqueMake"))
                .andExpect(jsonPath("$.content[0].city").value("ApiSearchUniqueCity"));
    }

    /**
     * Verifies that authenticated make searches are persisted and influence recommendation ordering.
     *
     * @throws Exception when MockMvc cannot execute the request
     */
    @Test
    void recordsMakeSearchAndPrioritizesItInRecommendations() throws Exception {
        Dealer viewer = dealerRepository.save(dealer("recommendation-viewer@example.com"));
        Dealer seller = dealerRepository.save(dealer("recommendation-seller@example.com"));
        Listing unrelated = com.souqsayarat.support.TestFixtures.listing(seller, "UnrelatedMake");
        Listing preferred = com.souqsayarat.support.TestFixtures.listing(seller, "PreferredMake");
        preferred.setBoosted(true);
        preferred.setBoostedUntil(Instant.now().plusSeconds(3600));
        listingRepository.save(unrelated);
        listingRepository.saveAndFlush(preferred);

        mockMvc.perform(get("/api/listings")
                        .header("Authorization", authorizationFor(viewer))
                        .queryParam("make", "PreferredMake"))
                .andExpect(status().isOk());

        assertThat(searchHistoryRepository.findTop20ByDealerIdOrderByCreatedAtDesc(viewer.getId()))
                .first()
                .extracting(com.souqsayarat.listing.SearchHistory::getMake)
                .isEqualTo("PreferredMake");

        mockMvc.perform(get("/api/listings/recommended")
                        .header("Authorization", authorizationFor(viewer)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].make").value("PreferredMake"));
    }

    /**
     * Verifies that inverted numeric search bounds produce a client-safe bad request.
     *
     * @throws Exception when MockMvc cannot execute the request
     */
    @Test
    void rejectsInvalidSearchRanges() throws Exception {
        mockMvc.perform(get("/api/listings")
                        .queryParam("minPrice", "20000")
                        .queryParam("maxPrice", "10000"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.message").value("Minimum price cannot exceed maximum price"));
    }
}
