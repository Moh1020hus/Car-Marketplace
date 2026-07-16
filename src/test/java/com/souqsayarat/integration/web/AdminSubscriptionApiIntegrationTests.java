package com.souqsayarat.integration.web;

import com.souqsayarat.dealer.Dealer;
import com.souqsayarat.dealer.DealerRepository;
import com.souqsayarat.dealer.DealerRole;
import com.souqsayarat.dealer.SubscriptionTier;
import com.souqsayarat.listing.ListingRepository;
import com.souqsayarat.support.MvcIntegrationTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static com.souqsayarat.support.TestFixtures.dealer;
import static com.souqsayarat.support.TestFixtures.listing;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AdminSubscriptionApiIntegrationTests extends MvcIntegrationTestSupport {

    @Autowired
    private DealerRepository dealerRepository;

    @Autowired
    private ListingRepository listingRepository;

    /**
     * Verifies an administrator grants a paid tier with an expiry after a manual payment.
     *
     * @throws Exception when MockMvc cannot execute a request
     */
    @Test
    void adminGrantsPaidSubscription() throws Exception {
        Dealer admin = admin("sub-admin@example.com");
        Dealer target = dealerRepository.saveAndFlush(dealer("sub-target@example.com"));
        Instant expiry = Instant.now().plus(Duration.ofDays(30)).truncatedTo(ChronoUnit.MICROS);

        mockMvc.perform(put("/api/admin/dealers/{id}/subscription", target.getId())
                        .header("Authorization", authorizationFor(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tier\":\"BASIC\",\"expiresAt\":\"" + expiry + "\"}"))
                .andExpect(status().isNoContent());

        Dealer updated = dealerRepository.findById(target.getId()).orElseThrow();
        assertThat(updated.getSubscriptionTier()).isEqualTo(SubscriptionTier.BASIC);
        assertThat(updated.getSubscriptionExpiresAt()).isEqualTo(expiry);
    }

    /**
     * Verifies FREE grants with an expiry are rejected.
     *
     * @throws Exception when MockMvc cannot execute a request
     */
    @Test
    void rejectsFreeGrantWithExpiry() throws Exception {
        Dealer admin = admin("sub-free-admin@example.com");
        Dealer target = dealerRepository.saveAndFlush(dealer("sub-free-target@example.com"));

        mockMvc.perform(put("/api/admin/dealers/{id}/subscription", target.getId())
                        .header("Authorization", authorizationFor(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tier\":\"FREE\",\"expiresAt\":\""
                                + Instant.now().plus(Duration.ofDays(1)) + "\"}"))
                .andExpect(status().isBadRequest());
    }

    /**
     * Verifies a missing tier fails request validation.
     *
     * @throws Exception when MockMvc cannot execute a request
     */
    @Test
    void rejectsGrantWithoutTier() throws Exception {
        Dealer admin = admin("sub-validation-admin@example.com");
        Dealer target = dealerRepository.saveAndFlush(dealer("sub-validation-target@example.com"));

        mockMvc.perform(put("/api/admin/dealers/{id}/subscription", target.getId())
                        .header("Authorization", authorizationFor(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    /**
     * Verifies ordinary dealers cannot change subscriptions.
     *
     * @throws Exception when MockMvc cannot execute a request
     */
    @Test
    void forbidsDealerFromSubscriptionEndpoint() throws Exception {
        Dealer dealer = dealerRepository.saveAndFlush(dealer("sub-dealer@example.com"));

        mockMvc.perform(put("/api/admin/dealers/{id}/subscription", dealer.getId())
                        .header("Authorization", authorizationFor(dealer))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tier\":\"BASIC\"}"))
                .andExpect(status().isForbidden());
    }

    /**
     * Verifies an expired paid tier is enforced as FREE for the listing quota
     * even before the scheduler downgrades the row.
     *
     * @throws Exception when MockMvc cannot execute a request
     */
    @Test
    void expiredPaidTierFallsBackToFreeQuota() throws Exception {
        Dealer dealer = dealer("sub-expired@example.com");
        dealer.setSubscriptionTier(SubscriptionTier.PREMIUM);
        dealer.setSubscriptionExpiresAt(Instant.now().minus(Duration.ofDays(1)));
        dealer = dealerRepository.saveAndFlush(dealer);
        for (int i = 0; i < SubscriptionTier.FREE.maxActiveListings(); i++) {
            listingRepository.save(listing(dealer, "Expired Quota " + i));
        }
        listingRepository.flush();

        mockMvc.perform(post("/api/listings")
                        .header("Authorization", authorizationFor(dealer))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"make":"Overflow","model":"Model","year":2022,"priceUsd":9000,
                                 "mileageKm":10000,"city":"Damascus","condition":"USED",
                                 "fuelType":"PETROL","transmission":"AUTOMATIC","bodyType":"SEDAN"}
                                """))
                .andExpect(status().isPaymentRequired());
    }

    /**
     * Verifies the bulk downgrade resets expired paid rows and leaves valid ones intact.
     */
    @Test
    void bulkDowngradeResetsOnlyExpiredRows() {
        Dealer expired = dealer("sub-bulk-expired@example.com");
        expired.setSubscriptionTier(SubscriptionTier.BASIC);
        expired.setSubscriptionExpiresAt(Instant.now().minus(Duration.ofHours(1)));
        Dealer active = dealer("sub-bulk-active@example.com");
        active.setSubscriptionTier(SubscriptionTier.PREMIUM);
        active.setSubscriptionExpiresAt(Instant.now().plus(Duration.ofDays(10)));
        dealerRepository.saveAndFlush(expired);
        dealerRepository.saveAndFlush(active);

        int downgraded = dealerRepository.downgradeExpiredSubscriptions(SubscriptionTier.FREE);
        dealerRepository.flush();

        assertThat(downgraded).isEqualTo(1);
        Dealer reloadedExpired = dealerRepository.findById(expired.getId()).orElseThrow();
        Dealer reloadedActive = dealerRepository.findById(active.getId()).orElseThrow();
        assertThat(reloadedExpired.getSubscriptionTier()).isEqualTo(SubscriptionTier.FREE);
        assertThat(reloadedExpired.getSubscriptionExpiresAt()).isNull();
        assertThat(reloadedActive.getSubscriptionTier()).isEqualTo(SubscriptionTier.PREMIUM);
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
