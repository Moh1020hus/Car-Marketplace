package com.souqsayarat.integration.web;

import com.jayway.jsonpath.JsonPath;
import com.souqsayarat.auth.application.GoogleIdentity;
import com.souqsayarat.auth.application.port.GoogleIdentityVerifier;
import com.souqsayarat.dealer.AuthProvider;
import com.souqsayarat.dealer.Dealer;
import com.souqsayarat.dealer.DealerRepository;
import com.souqsayarat.listing.ListingRepository;
import com.souqsayarat.messaging.ConversationRepository;
import com.souqsayarat.saved.SavedListingRepository;
import com.souqsayarat.support.MvcIntegrationTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MvcResult;

import static com.souqsayarat.support.ApiTestRequests.listing;
import static com.souqsayarat.support.ApiTestRequests.message;
import static com.souqsayarat.support.ApiTestRequests.registration;
import static com.souqsayarat.support.TestFixtures.dealer;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AccountDeletionApiIntegrationTests extends MvcIntegrationTestSupport {

    @Autowired
    private DealerRepository dealerRepository;

    @Autowired
    private ListingRepository listingRepository;

    @Autowired
    private ConversationRepository conversationRepository;

    @Autowired
    private SavedListingRepository savedListingRepository;

    @MockitoBean
    private GoogleIdentityVerifier googleIdentityVerifier;

    /**
     * Verifies that deletion removes the account, its listings, conversations, bookmarks,
     * and sessions while leaving the other participant untouched.
     *
     * @throws Exception when MockMvc cannot execute a request
     */
    @Test
    void deletesAccountWithAllOwnedAndParticipatingData() throws Exception {
        Dealer alice = registerVerifiedDealer("alice-delete@example.com");
        Dealer bob = registerVerifiedDealer("bob-survives@example.com");
        long aliceListingId = createListing(alice, "Toyota");
        long bobListingId = createListing(bob, "Kia");

        // Bob engages with Alice's data: bookmark plus a conversation on her listing.
        mockMvc.perform(post("/api/saved-listings/{id}", aliceListingId)
                        .header("Authorization", authorizationFor(bob)))
                .andExpect(status().is2xxSuccessful());
        mockMvc.perform(post("/api/listings/{id}/conversations", aliceListingId)
                        .header("Authorization", authorizationFor(bob))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(message("Is the Toyota available?")))
                .andExpect(status().isCreated());
        // Alice is also a buyer on Bob's listing.
        mockMvc.perform(post("/api/listings/{id}/conversations", bobListingId)
                        .header("Authorization", authorizationFor(alice))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(message("Is the Kia available?")))
                .andExpect(status().isCreated());
        String aliceRefreshToken = loginRefreshToken("alice-delete@example.com");

        mockMvc.perform(delete("/api/dealers/me")
                        .header("Authorization", authorizationFor(alice))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"password\": \"password123\"}"))
                .andExpect(status().isNoContent());

        assertThat(dealerRepository.findByEmailIgnoreCase("alice-delete@example.com")).isEmpty();
        assertThat(listingRepository.findAllByDealerId(alice.getId())).isEmpty();
        assertThat(conversationRepository.findAllForDealer(alice.getId(), Pageable.unpaged())).isEmpty();
        assertThat(conversationRepository.findAllForDealer(bob.getId(), Pageable.unpaged())).isEmpty();
        assertThat(listingRepository.findById(bobListingId)).isPresent();
        assertThat(savedListingRepository.findByDealerIdAndListingId(bob.getId(), aliceListingId)).isEmpty();
        mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\": \"%s\"}".formatted(aliceRefreshToken)))
                .andExpect(status().isUnauthorized());
    }

    /**
     * Verifies that a wrong password leaves the account and its data untouched.
     *
     * @throws Exception when MockMvc cannot execute a request
     */
    @Test
    void rejectsDeletionWithWrongPassword() throws Exception {
        Dealer dealer = registerVerifiedDealer("keep-me@example.com");
        createListing(dealer, "Honda");

        mockMvc.perform(delete("/api/dealers/me")
                        .header("Authorization", authorizationFor(dealer))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"password\": \"not-the-password\"}"))
                .andExpect(status().isUnauthorized());

        assertThat(dealerRepository.findByEmailIgnoreCase("keep-me@example.com")).isPresent();
        assertThat(listingRepository.findAllByDealerId(dealer.getId())).hasSize(1);
    }

    /**
     * Verifies that a Google-only account deletes with a fresh matching Google ID token.
     *
     * @throws Exception when MockMvc cannot execute a request
     */
    @Test
    void deletesGoogleAccountWithFreshIdToken() throws Exception {
        Dealer googleDealer = dealer("google-delete@example.com");
        googleDealer.setPasswordHash(null);
        googleDealer.setAuthProvider(AuthProvider.GOOGLE);
        googleDealer.setGoogleSub("google-sub-delete");
        Dealer saved = dealerRepository.saveAndFlush(googleDealer);
        when(googleIdentityVerifier.verify("fresh-google-token")).thenReturn(
                new GoogleIdentity("google-sub-delete", "google-delete@example.com", "Google Dealer"));

        mockMvc.perform(delete("/api/dealers/me")
                        .header("Authorization", authorizationFor(saved))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"googleIdToken\": \"fresh-google-token\"}"))
                .andExpect(status().isNoContent());

        assertThat(dealerRepository.findByEmailIgnoreCase("google-delete@example.com")).isEmpty();
    }

    /**
     * Registers a dealer through the public endpoint and marks it verified.
     *
     * @param email unique dealer email
     * @return persisted verified dealer
     * @throws Exception when MockMvc cannot execute the request
     */
    private Dealer registerVerifiedDealer(String email) throws Exception {
        mockMvc.perform(post("/api/dealers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registration("Deletion Dealer", email)))
                .andExpect(status().isCreated());
        Dealer dealer = dealerRepository.findByEmailIgnoreCase(email).orElseThrow();
        dealer.setEmailVerified(true);
        return dealerRepository.saveAndFlush(dealer);
    }

    /**
     * Creates a listing owned by the supplied dealer and returns its identifier.
     *
     * @param owner authenticated listing owner
     * @param make vehicle make distinguishing the fixture
     * @return created listing identifier
     * @throws Exception when MockMvc cannot execute the request
     */
    private long createListing(Dealer owner, String make) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/listings")
                        .header("Authorization", authorizationFor(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(listing(make, "Model")))
                .andExpect(status().isCreated())
                .andReturn();
        return ((Number) JsonPath.read(result.getResponse().getContentAsString(), "$.id")).longValue();
    }

    /**
     * Logs a dealer in and returns the issued refresh token.
     *
     * @param email account email
     * @return raw refresh token from the login response
     * @throws Exception when MockMvc cannot execute the request
     */
    private String loginRefreshToken(String email) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "%s", "password": "password123"}
                                """.formatted(email)))
                .andExpect(status().isOk())
                .andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.refreshToken");
    }
}
