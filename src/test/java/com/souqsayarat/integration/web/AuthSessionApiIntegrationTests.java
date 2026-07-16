package com.souqsayarat.integration.web;

import com.jayway.jsonpath.JsonPath;
import com.souqsayarat.dealer.Dealer;
import com.souqsayarat.dealer.DealerRepository;
import com.souqsayarat.support.MvcIntegrationTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import static com.souqsayarat.support.ApiTestRequests.registration;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthSessionApiIntegrationTests extends MvcIntegrationTestSupport {

    @Autowired
    private DealerRepository dealerRepository;

    /**
     * Verifies that login returns both tokens and a refresh rotates them into a working pair.
     *
     * @throws Exception when MockMvc cannot execute a request
     */
    @Test
    void loginReturnsPairAndRefreshRotatesIt() throws Exception {
        registerVerifiedDealer("session@example.com");
        MvcResult login = login("session@example.com", "password123")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.refreshToken").isNotEmpty())
                .andReturn();
        String firstRefreshToken = refreshTokenOf(login);

        MvcResult rotated = mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(refreshPayload(firstRefreshToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andReturn();
        String secondRefreshToken = refreshTokenOf(rotated);
        assertThat(secondRefreshToken).isNotEqualTo(firstRefreshToken);

        mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(refreshPayload(secondRefreshToken)))
                .andExpect(status().isOk());
    }

    /**
     * Verifies that reusing a rotated token is rejected and kills the whole session family.
     *
     * @throws Exception when MockMvc cannot execute a request
     */
    @Test
    void reusedRefreshTokenRevokesItsFamily() throws Exception {
        registerVerifiedDealer("reuse-detect@example.com");
        String firstRefreshToken = refreshTokenOf(
                login("reuse-detect@example.com", "password123").andReturn());

        MvcResult rotated = mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(refreshPayload(firstRefreshToken)))
                .andExpect(status().isOk())
                .andReturn();
        String successorToken = refreshTokenOf(rotated);

        mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(refreshPayload(firstRefreshToken)))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(refreshPayload(successorToken)))
                .andExpect(status().isUnauthorized());
    }

    /**
     * Verifies that logout revokes the presented session so it can no longer refresh.
     *
     * @throws Exception when MockMvc cannot execute a request
     */
    @Test
    void logoutRevokesSession() throws Exception {
        Dealer dealer = registerVerifiedDealer("logout@example.com");
        String refreshToken = refreshTokenOf(
                login("logout@example.com", "password123").andReturn());

        mockMvc.perform(post("/api/auth/logout")
                        .header("Authorization", authorizationFor(dealer))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(refreshPayload(refreshToken)))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(refreshPayload(refreshToken)))
                .andExpect(status().isUnauthorized());
    }

    /**
     * Verifies that changing the password terminates previously issued sessions.
     *
     * @throws Exception when MockMvc cannot execute a request
     */
    @Test
    void passwordChangeRevokesExistingSessions() throws Exception {
        Dealer dealer = registerVerifiedDealer("rotate-pass@example.com");
        String refreshToken = refreshTokenOf(
                login("rotate-pass@example.com", "password123").andReturn());

        mockMvc.perform(put("/api/dealers/me/password")
                        .header("Authorization", authorizationFor(dealer))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"currentPassword": "password123", "newPassword": "rotated-password-9"}
                                """))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(refreshPayload(refreshToken)))
                .andExpect(status().isUnauthorized());
    }

    /**
     * Verifies that garbage refresh tokens are rejected with the uniform error.
     *
     * @throws Exception when MockMvc cannot execute a request
     */
    @Test
    void rejectsUnknownRefreshToken() throws Exception {
        mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(refreshPayload("not-a-real-refresh-token")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid refresh token"));
    }

    /**
     * Registers a dealer through the public endpoint and marks it verified for login tests.
     *
     * @param email unique dealer email
     * @return persisted verified dealer
     * @throws Exception when MockMvc cannot execute the request
     */
    private Dealer registerVerifiedDealer(String email) throws Exception {
        mockMvc.perform(post("/api/dealers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registration("Session Dealer", email)))
                .andExpect(status().isCreated());
        Dealer dealer = dealerRepository.findByEmailIgnoreCase(email).orElseThrow();
        dealer.setEmailVerified(true);
        return dealerRepository.saveAndFlush(dealer);
    }

    /**
     * Performs a login request with the supplied credentials.
     *
     * @param email account email
     * @param password password to try
     * @return in-flight MockMvc result actions
     * @throws Exception when MockMvc cannot execute the request
     */
    private org.springframework.test.web.servlet.ResultActions login(String email, String password) throws Exception {
        return mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email": "%s", "password": "%s"}
                        """.formatted(email, password)));
    }

    /**
     * Extracts the refresh token from a token-pair JSON response.
     *
     * @param result completed MockMvc exchange
     * @return refresh token value
     * @throws Exception when the response body cannot be read
     */
    private String refreshTokenOf(MvcResult result) throws Exception {
        return JsonPath.read(result.getResponse().getContentAsString(), "$.refreshToken");
    }

    /**
     * Builds the refresh or logout JSON payload.
     *
     * @param refreshToken raw refresh token
     * @return serialized request body
     */
    private String refreshPayload(String refreshToken) {
        return """
                {"refreshToken": "%s"}
                """.formatted(refreshToken);
    }
}
