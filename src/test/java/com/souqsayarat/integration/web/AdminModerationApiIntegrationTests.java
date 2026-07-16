package com.souqsayarat.integration.web;

import com.souqsayarat.dealer.Dealer;
import com.souqsayarat.dealer.DealerRepository;
import com.souqsayarat.dealer.DealerRole;
import com.souqsayarat.listing.Listing;
import com.souqsayarat.listing.ListingRepository;
import com.souqsayarat.listing.ListingStatus;
import com.souqsayarat.support.MvcIntegrationTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static com.souqsayarat.support.TestFixtures.dealer;
import static com.souqsayarat.support.TestFixtures.listing;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AdminModerationApiIntegrationTests extends MvcIntegrationTestSupport {

    @Autowired
    private DealerRepository dealerRepository;

    @Autowired
    private ListingRepository listingRepository;

    /**
     * Verifies an administrator soft-removes a listing and public detail no longer exposes it.
     *
     * @throws Exception when MockMvc cannot execute a request
     */
    @Test
    void adminRemovesListingFromMarketplace() throws Exception {
        Dealer admin = admin("remove-admin@example.com");
        Dealer owner = dealerRepository.save(dealer("removed-owner@example.com"));
        Listing listing = listingRepository.saveAndFlush(listing(owner, "Moderated Make"));

        mockMvc.perform(post("/api/admin/listings/{id}/remove", listing.getId())
                        .header("Authorization", authorizationFor(admin)))
                .andExpect(status().isNoContent());

        assertThat(listingRepository.findById(listing.getId()).orElseThrow().getStatus())
                .isEqualTo(ListingStatus.REMOVED);
        mockMvc.perform(get("/api/listings/{id}", listing.getId()))
                .andExpect(status().isNotFound());
    }

    /**
     * Verifies ban takes effect for an existing access token and unban restores that token.
     *
     * @throws Exception when MockMvc cannot execute a request
     */
    @Test
    void adminBanAndUnbanApplyImmediately() throws Exception {
        Dealer admin = admin("ban-admin@example.com");
        Dealer target = dealerRepository.saveAndFlush(dealer("ban-target@example.com"));
        String targetAuthorization = authorizationFor(target);

        mockMvc.perform(post("/api/admin/dealers/{id}/ban", target.getId())
                        .header("Authorization", authorizationFor(admin)))
                .andExpect(status().isNoContent());

        assertThat(dealerRepository.findById(target.getId()).orElseThrow().getBannedAt()).isNotNull();
        mockMvc.perform(get("/api/listings/mine")
                        .header("Authorization", targetAuthorization))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/admin/dealers/{id}/unban", target.getId())
                        .header("Authorization", authorizationFor(admin)))
                .andExpect(status().isNoContent());

        assertThat(dealerRepository.findById(target.getId()).orElseThrow().getBannedAt()).isNull();
        mockMvc.perform(get("/api/listings/mine")
                        .header("Authorization", targetAuthorization))
                .andExpect(status().isOk());
    }

    /**
     * Verifies admin path identifiers are validated before moderation is attempted.
     *
     * @throws Exception when MockMvc cannot execute a request
     */
    @Test
    void rejectsNonPositiveModerationIdentifier() throws Exception {
        Dealer admin = admin("validation-admin@example.com");

        mockMvc.perform(post("/api/admin/dealers/0/ban")
                        .header("Authorization", authorizationFor(admin)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    /**
     * Persists an administrator fixture for endpoint authorization.
     *
     * @param email unique administrator email
     * @return persisted administrator
     */
    private Dealer admin(String email) {
        Dealer admin = dealer(email);
        admin.setRole(DealerRole.ADMIN);
        return dealerRepository.saveAndFlush(admin);
    }
}
