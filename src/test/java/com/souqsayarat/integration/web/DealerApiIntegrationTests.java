package com.souqsayarat.integration.web;

import com.souqsayarat.dealer.Dealer;
import com.souqsayarat.dealer.DealerRepository;
import com.souqsayarat.support.MvcIntegrationTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import static com.souqsayarat.support.ApiTestRequests.registration;
import static com.souqsayarat.support.TestFixtures.dealer;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class DealerApiIntegrationTests extends MvcIntegrationTestSupport {

    @Autowired
    private DealerRepository dealerRepository;

    /**
     * Verifies registration persists an unverified account without issuing an access token.
     *
     * @throws Exception when MockMvc cannot execute the request
     */
    @Test
    void registersDealerAndRequiresEmailVerification() throws Exception {
        mockMvc.perform(post("/api/dealers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registration("Maya Dealer", "maya@example.com")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.dealer.id").isNumber())
                .andExpect(jsonPath("$.dealer.name").value("Maya Dealer"))
                .andExpect(jsonPath("$.dealer.email").value("maya@example.com"))
                .andExpect(jsonPath("$.dealer.subscriptionTier").value("FREE"))
                .andExpect(jsonPath("$.dealer.emailVerified").value(false))
                .andExpect(jsonPath("$.verificationRequired").value(true))
                .andExpect(jsonPath("$.token").doesNotExist());

        Dealer persisted = dealerRepository.findByEmailIgnoreCase("MAYA@EXAMPLE.COM").orElseThrow();
        assertThat(persisted.getPasswordHash()).startsWith("$2");
        assertThat(persisted.getPasswordHash()).doesNotContain("password123");
        assertThat(persisted.isEmailVerified()).isFalse();
    }

    /**
     * Verifies that malformed registration input is rejected before reaching the application service.
     *
     * @throws Exception when MockMvc cannot execute the request
     */
    @Test
    void rejectsInvalidRegistrationPayload() throws Exception {
        long dealerCountBeforeRequest = dealerRepository.count();

        mockMvc.perform(post("/api/dealers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "",
                                  "email": "not-an-email",
                                  "password": "short",
                                  "phone": "",
                                  "city": ""
                                }
                                """))
                .andExpect(status().isBadRequest());

        assertThat(dealerRepository.count()).isEqualTo(dealerCountBeforeRequest);
    }

    /**
     * Verifies that public dealer lookup returns the safe profile representation.
     *
     * @throws Exception when MockMvc cannot execute the request
     */
    @Test
    void returnsPublicDealerProfileWithoutCredentials() throws Exception {
        Dealer saved = dealerRepository.saveAndFlush(dealer("public@example.com"));

        mockMvc.perform(get("/api/dealers/{id}", saved.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(saved.getId()))
                .andExpect(jsonPath("$.email").doesNotExist())
                .andExpect(jsonPath("$.phone").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.googleSub").doesNotExist());
    }

    /**
     * Verifies that an authenticated dealer can retrieve private contact details through the self endpoint.
     *
     * @throws Exception when MockMvc cannot execute the request
     */
    @Test
    void returnsPrivateProfileOnlyToAuthenticatedDealer() throws Exception {
        Dealer saved = dealerRepository.saveAndFlush(dealer("private@example.com"));

        mockMvc.perform(get("/api/dealers/me")
                        .header("Authorization", authorizationFor(saved)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("private@example.com"))
                .andExpect(jsonPath("$.phone").value(saved.getPhone()));
    }
}
