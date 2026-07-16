package com.souqsayarat.integration.web;

import com.souqsayarat.dealer.AuthProvider;
import com.souqsayarat.dealer.Dealer;
import com.souqsayarat.dealer.DealerRepository;
import com.souqsayarat.support.MvcIntegrationTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import static com.souqsayarat.support.ApiTestRequests.registration;
import static com.souqsayarat.support.TestFixtures.dealer;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class DealerPasswordApiIntegrationTests extends MvcIntegrationTestSupport {

    @Autowired
    private DealerRepository dealerRepository;

    /**
     * Verifies that a local dealer can rotate their password and sign in with the new one.
     *
     * @throws Exception when MockMvc cannot execute a request
     */
    @Test
    void changesPasswordAndAllowsLoginWithNewPassword() throws Exception {
        Dealer dealer = registerDealer("change@example.com");

        mockMvc.perform(put("/api/dealers/me/password")
                        .header("Authorization", authorizationFor(dealer))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(changePayload("password123", "rotated-password-1")))
                .andExpect(status().isNoContent());

        login("change@example.com", "password123").andExpect(status().isUnauthorized());
        login("change@example.com", "rotated-password-1").andExpect(status().isOk());
    }

    /**
     * Verifies that a wrong current password is rejected and the old password keeps working.
     *
     * @throws Exception when MockMvc cannot execute a request
     */
    @Test
    void rejectsWrongCurrentPassword() throws Exception {
        Dealer dealer = registerDealer("wrongcurrent@example.com");

        mockMvc.perform(put("/api/dealers/me/password")
                        .header("Authorization", authorizationFor(dealer))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(changePayload("not-the-password", "rotated-password-2")))
                .andExpect(status().isUnauthorized());

        login("wrongcurrent@example.com", "password123").andExpect(status().isOk());
    }

    /**
     * Verifies that a Google-created account can set a first password and use local login.
     *
     * @throws Exception when MockMvc cannot execute a request
     */
    @Test
    void setsFirstPasswordForGoogleAccount() throws Exception {
        Dealer googleDealer = dealer("google-only@example.com");
        googleDealer.setPasswordHash(null);
        googleDealer.setAuthProvider(AuthProvider.GOOGLE);
        googleDealer.setGoogleSub("google-sub-123");
        Dealer saved = dealerRepository.saveAndFlush(googleDealer);

        mockMvc.perform(put("/api/dealers/me/password")
                        .header("Authorization", authorizationFor(saved))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newPassword\": \"first-local-password\"}"))
                .andExpect(status().isNoContent());

        login("google-only@example.com", "first-local-password").andExpect(status().isOk());
    }

    /**
     * Verifies that the endpoint requires authentication.
     *
     * @throws Exception when MockMvc cannot execute a request
     */
    @Test
    void rejectsAnonymousRequests() throws Exception {
        mockMvc.perform(put("/api/dealers/me/password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(changePayload("password123", "rotated-password-3")))
                .andExpect(status().isUnauthorized());
    }

    /**
     * Registers a local dealer through the public endpoint and returns the persisted entity.
     *
     * @param email unique dealer email
     * @return persisted dealer
     * @throws Exception when MockMvc cannot execute the request
     */
    private Dealer registerDealer(String email) throws Exception {
        mockMvc.perform(post("/api/dealers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registration("Password Dealer", email)))
                .andExpect(status().isCreated());
        Dealer dealer = dealerRepository.findByEmailIgnoreCase(email).orElseThrow();
        dealer.setEmailVerified(true);
        return dealerRepository.saveAndFlush(dealer);
    }

    /**
     * Builds the password-change JSON payload.
     *
     * @param currentPassword current password value
     * @param newPassword replacement password value
     * @return serialized change request
     */
    private String changePayload(String currentPassword, String newPassword) {
        return """
                {
                  "currentPassword": "%s",
                  "newPassword": "%s"
                }
                """.formatted(currentPassword, newPassword);
    }

    /**
     * Performs a login attempt with the supplied credentials.
     *
     * @param email account email
     * @param password password to try
     * @return in-flight MockMvc result actions
     * @throws Exception when MockMvc cannot execute the request
     */
    private ResultActions login(String email, String password) throws Exception {
        return mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email": "%s", "password": "%s"}
                        """.formatted(email, password)));
    }
}
