package com.souqsayarat.security;

import com.souqsayarat.dealer.Dealer;
import com.souqsayarat.dealer.DealerRepository;
import com.souqsayarat.listing.Listing;
import com.souqsayarat.listing.ListingRepository;
import com.souqsayarat.support.MvcIntegrationTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Instant;

import static com.souqsayarat.support.TestFixtures.dealer;
import static com.souqsayarat.support.TestFixtures.listing;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ApiSecurityIntegrationTests extends MvcIntegrationTestSupport {

    @Autowired
    private DealerRepository dealerRepository;

    @Autowired
    private ListingRepository listingRepository;

    /**
     * Verifies that anonymous clients can browse public marketplace listings.
     *
     * @throws Exception when MockMvc cannot execute the request
     */
    @Test
    void permitsAnonymousListingSearch() throws Exception {
        mockMvc.perform(get("/api/listings"))
                .andExpect(status().isOk());
    }

    /**
     * Verifies that anonymous clients cannot access dealer-owned saved resources.
     *
     * @throws Exception when MockMvc cannot execute the request
     */
    @Test
    void rejectsAnonymousAccessToSavedListings() throws Exception {
        mockMvc.perform(get("/api/saved-listings"))
                .andExpect(status().isUnauthorized());
    }

    /**
     * Verifies that a valid application JWT creates the expected authenticated principal.
     *
     * @throws Exception when MockMvc cannot execute the request
     */
    @Test
    void acceptsValidDealerToken() throws Exception {
        Dealer dealer = dealerRepository.saveAndFlush(dealer("jwt@example.com"));

        mockMvc.perform(get("/api/listings/mine")
                        .header("Authorization", authorizationFor(dealer)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray());
    }

    /**
     * Verifies that malformed bearer tokens never authenticate a protected request.
     *
     * @throws Exception when MockMvc cannot execute the request
     */
    @Test
    void rejectsMalformedBearerToken() throws Exception {
        mockMvc.perform(get("/api/listings/mine")
                        .header("Authorization", "Bearer malformed-token"))
                .andExpect(status().isUnauthorized());
    }

    /**
     * Verifies object-level authorization prevents one dealer from changing another dealer's listing.
     *
     * @throws Exception when MockMvc cannot execute the request
     */
    @Test
    void forbidsCrossDealerListingMutation() throws Exception {
        Dealer owner = dealerRepository.save(dealer("security-owner@example.com"));
        Dealer attacker = dealerRepository.save(dealer("security-attacker@example.com"));
        Listing target = listingRepository.saveAndFlush(listing(owner, "Protected Make"));

        mockMvc.perform(post("/api/listings/{id}/mark-sold", target.getId())
                        .header("Authorization", authorizationFor(attacker)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Not your listing"));
    }

    /**
     * Verifies an ordinary dealer role cannot invoke administrator endpoints.
     *
     * @throws Exception when MockMvc cannot execute the request
     */
    @Test
    void forbidsDealerFromAdminRoutes() throws Exception {
        Dealer dealer = dealerRepository.saveAndFlush(dealer("not-admin@example.com"));

        mockMvc.perform(post("/api/admin/listings/1/remove")
                        .header("Authorization", authorizationFor(dealer)))
                .andExpect(status().isForbidden());
    }

    /**
     * Verifies generated API documentation is publicly readable outside the prod profile.
     *
     * @throws Exception when MockMvc cannot execute the request
     */
    @Test
    void permitsAnonymousApiDocsOutsideProd() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openapi").isString());
    }

    /**
     * Verifies a ban invalidates an already-issued access token immediately.
     *
     * @throws Exception when MockMvc cannot execute the request
     */
    @Test
    void rejectsBannedDealerToken() throws Exception {
        Dealer dealer = dealerRepository.saveAndFlush(dealer("banned-token@example.com"));
        String authorization = authorizationFor(dealer);
        dealer.setBannedAt(Instant.now());
        dealerRepository.saveAndFlush(dealer);

        mockMvc.perform(get("/api/listings/mine")
                        .header("Authorization", authorization))
                .andExpect(status().isUnauthorized());
    }
}
