package com.souqsayarat.integration.web;

import com.souqsayarat.dealer.Dealer;
import com.souqsayarat.dealer.DealerRepository;
import com.souqsayarat.support.MvcIntegrationTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import static com.souqsayarat.support.ApiTestRequests.registration;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class LoginThrottlingApiIntegrationTests extends MvcIntegrationTestSupport {

    @Autowired
    private DealerRepository dealerRepository;

    /**
     * Verifies mixed-case failures throttle the account while preserving the uniform login error.
     *
     * @throws Exception when MockMvc cannot execute a request
     */
    @Test
    void throttlesAccountWithoutExposingLockoutState() throws Exception {
        String email = "account-brake@example.com";
        mockMvc.perform(post("/api/dealers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registration("Throttled Dealer", email)))
                .andExpect(status().isCreated());
        Dealer dealer = dealerRepository.findByEmailIgnoreCase(email).orElseThrow();
        dealer.setEmailVerified(true);
        dealerRepository.saveAndFlush(dealer);

        for (int attempt = 1; attempt <= 5; attempt++) {
            login(attempt % 2 == 0 ? email.toUpperCase() : email, "wrong-password")
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                    .andExpect(jsonPath("$.message").value("Invalid credentials"));
        }

        login(email, "password123")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.message").value("Invalid credentials"));
    }

    /**
     * Performs a password login request with the supplied credentials.
     *
     * @param email email value to send
     * @param password password value to send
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
