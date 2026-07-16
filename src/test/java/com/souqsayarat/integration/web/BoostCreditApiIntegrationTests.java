package com.souqsayarat.integration.web;

import com.souqsayarat.dealer.Dealer;
import com.souqsayarat.dealer.DealerRepository;
import com.souqsayarat.dealer.DealerRole;
import com.souqsayarat.dealer.SubscriptionTier;
import com.souqsayarat.listing.Listing;
import com.souqsayarat.listing.ListingRepository;
import com.souqsayarat.support.MvcIntegrationTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import java.time.Duration;
import java.time.Instant;

import static com.souqsayarat.support.TestFixtures.dealer;
import static com.souqsayarat.support.TestFixtures.listing;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class BoostCreditApiIntegrationTests extends MvcIntegrationTestSupport {

    @Autowired
    private DealerRepository dealerRepository;

    @Autowired
    private ListingRepository listingRepository;

    /**
     * Verifies boosting consumes exactly one credit and flags the listing.
     *
     * @throws Exception when MockMvc cannot execute a request
     */
    @Test
    void boostConsumesOneCredit() throws Exception {
        Dealer owner = dealerWithCredits("boost-credit-owner@example.com", 2);
        Listing listing = listingRepository.saveAndFlush(listing(owner, "Boost Credit Make"));

        mockMvc.perform(post("/api/listings/{id}/boost", listing.getId())
                        .header("Authorization", authorizationFor(owner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.boosted").value(true));

        assertThat(dealerRepository.findById(owner.getId()).orElseThrow().getBoostCredits()).isEqualTo(1);
    }

    /**
     * Verifies boosting without credits is rejected with the payment-required error.
     *
     * @throws Exception when MockMvc cannot execute a request
     */
    @Test
    void rejectsBoostWithoutCredits() throws Exception {
        Dealer owner = dealerWithCredits("boost-broke-owner@example.com", 0);
        Listing listing = listingRepository.saveAndFlush(listing(owner, "Broke Make"));

        mockMvc.perform(post("/api/listings/{id}/boost", listing.getId())
                        .header("Authorization", authorizationFor(owner)))
                .andExpect(status().isPaymentRequired());

        assertThat(listingRepository.findById(listing.getId()).orElseThrow().isBoosted()).isFalse();
    }

    /**
     * Verifies a credit cannot be spent twice on an already-boosted listing.
     *
     * @throws Exception when MockMvc cannot execute a request
     */
    @Test
    void rejectsReboostOfBoostedListing() throws Exception {
        Dealer owner = dealerWithCredits("boost-double-owner@example.com", 2);
        Listing listing = listingRepository.saveAndFlush(listing(owner, "Double Boost Make"));

        mockMvc.perform(post("/api/listings/{id}/boost", listing.getId())
                        .header("Authorization", authorizationFor(owner)))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/listings/{id}/boost", listing.getId())
                        .header("Authorization", authorizationFor(owner)))
                .andExpect(status().isConflict());

        assertThat(dealerRepository.findById(owner.getId()).orElseThrow().getBoostCredits()).isEqualTo(1);
    }

    /**
     * Verifies the last credit is spent once across sequential boosts of different listings.
     *
     * @throws Exception when MockMvc cannot execute a request
     */
    @Test
    void lastCreditCannotBeSpentTwice() throws Exception {
        Dealer owner = dealerWithCredits("boost-last-owner@example.com", 1);
        Listing first = listingRepository.save(listing(owner, "Last Credit One"));
        Listing second = listingRepository.saveAndFlush(listing(owner, "Last Credit Two"));

        mockMvc.perform(post("/api/listings/{id}/boost", first.getId())
                        .header("Authorization", authorizationFor(owner)))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/listings/{id}/boost", second.getId())
                        .header("Authorization", authorizationFor(owner)))
                .andExpect(status().isPaymentRequired());

        assertThat(dealerRepository.findById(owner.getId()).orElseThrow().getBoostCredits()).isZero();
        assertThat(listingRepository.findById(second.getId()).orElseThrow().isBoosted()).isFalse();
    }

    /**
     * Verifies an administrator can add credits and the dealer sees the balance.
     *
     * @throws Exception when MockMvc cannot execute a request
     */
    @Test
    void adminGrantsCreditsAndBalanceIsVisible() throws Exception {
        Dealer admin = admin("boost-grant-admin@example.com");
        Dealer target = dealerRepository.saveAndFlush(dealer("boost-grant-target@example.com"));

        mockMvc.perform(post("/api/admin/dealers/{id}/boost-credits", target.getId())
                        .header("Authorization", authorizationFor(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"credits\":5}"))
                .andExpect(status().isNoContent());

        assertThat(dealerRepository.findById(target.getId()).orElseThrow().getBoostCredits()).isEqualTo(5);
        mockMvc.perform(get("/api/dealers/me")
                        .header("Authorization", authorizationFor(target)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.boostCredits").value(5));
    }

    /**
     * Verifies non-positive credit grants fail request validation.
     *
     * @throws Exception when MockMvc cannot execute a request
     */
    @Test
    void rejectsNonPositiveCreditGrant() throws Exception {
        Dealer admin = admin("boost-grant-validation@example.com");
        Dealer target = dealerRepository.saveAndFlush(dealer("boost-grant-zero@example.com"));

        mockMvc.perform(post("/api/admin/dealers/{id}/boost-credits", target.getId())
                        .header("Authorization", authorizationFor(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"credits\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    /**
     * Verifies ordinary dealers cannot grant themselves credits.
     *
     * @throws Exception when MockMvc cannot execute a request
     */
    @Test
    void forbidsDealerFromGrantingCredits() throws Exception {
        Dealer dealer = dealerRepository.saveAndFlush(dealer("boost-grant-dealer@example.com"));

        mockMvc.perform(post("/api/admin/dealers/{id}/boost-credits", dealer.getId())
                        .header("Authorization", authorizationFor(dealer))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"credits\":5}"))
                .andExpect(status().isForbidden());
    }

    /**
     * Verifies the monthly bulk grant credits eligible paid dealers exactly once per window.
     */
    @Test
    void monthlyGrantCreditsPaidTiersOncePerWindow() {
        Dealer due = paidDealer("boost-monthly-due@example.com", null);
        Dealer recent = paidDealer("boost-monthly-recent@example.com", Instant.now().minus(Duration.ofDays(1)));
        Dealer expired = paidDealer("boost-monthly-expired@example.com", null);
        expired.setSubscriptionExpiresAt(Instant.now().minus(Duration.ofDays(1)));
        Dealer free = dealer("boost-monthly-free@example.com");
        dealerRepository.saveAndFlush(expired);
        dealerRepository.saveAndFlush(free);

        Instant cutoff = Instant.now().minus(Duration.ofDays(30));
        int granted = dealerRepository.grantMonthlyBoostCredits(
                SubscriptionTier.BASIC, SubscriptionTier.BASIC.monthlyBoostCredits(), cutoff);

        assertThat(granted).isEqualTo(1);
        Dealer reloadedDue = dealerRepository.findById(due.getId()).orElseThrow();
        assertThat(reloadedDue.getBoostCredits()).isEqualTo(SubscriptionTier.BASIC.monthlyBoostCredits());
        assertThat(reloadedDue.getBoostCreditsGrantedAt()).isNotNull();
        assertThat(dealerRepository.findById(recent.getId()).orElseThrow().getBoostCredits()).isZero();
        assertThat(dealerRepository.findById(expired.getId()).orElseThrow().getBoostCredits()).isZero();
        assertThat(dealerRepository.findById(free.getId()).orElseThrow().getBoostCredits()).isZero();
    }

    /**
     * Persists a dealer holding a boost-credit balance.
     *
     * @param email unique dealer email
     * @param credits starting boost credits
     * @return persisted dealer
     */
    private Dealer dealerWithCredits(String email, int credits) {
        Dealer dealer = dealer(email);
        dealer.setBoostCredits(credits);
        return dealerRepository.saveAndFlush(dealer);
    }

    /**
     * Persists an unexpired BASIC dealer with an optional previous grant timestamp.
     *
     * @param email unique dealer email
     * @param grantedAt previous monthly grant timestamp, or {@code null} for never granted
     * @return persisted dealer
     */
    private Dealer paidDealer(String email, Instant grantedAt) {
        Dealer dealer = dealer(email);
        dealer.setSubscriptionTier(SubscriptionTier.BASIC);
        dealer.setSubscriptionExpiresAt(Instant.now().plus(Duration.ofDays(30)));
        dealer.setBoostCreditsGrantedAt(grantedAt);
        return dealerRepository.saveAndFlush(dealer);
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
