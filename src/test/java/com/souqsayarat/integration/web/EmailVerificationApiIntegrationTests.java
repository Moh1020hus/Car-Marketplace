package com.souqsayarat.integration.web;

import com.jayway.jsonpath.JsonPath;
import com.souqsayarat.auth.VerificationPurpose;
import com.souqsayarat.dealer.Dealer;
import com.souqsayarat.dealer.DealerRepository;
import com.souqsayarat.support.MvcIntegrationTestSupport;
import com.souqsayarat.support.RecordingCodeSender;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;

import static com.souqsayarat.support.ApiTestRequests.registration;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class EmailVerificationApiIntegrationTests extends MvcIntegrationTestSupport {

    @Autowired
    private DealerRepository dealerRepository;

    @Autowired
    private RecordingCodeSender recordingCodeSender;

    /**
     * Verifies registration blocks login until the delivered email code is confirmed.
     *
     * @throws Exception when MockMvc cannot execute a request
     */
    @Test
    void verifiesRegisteredEmailAndIssuesFirstToken() throws Exception {
        String email = "verify@example.com";
        mockMvc.perform(post("/api/dealers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registration("Verified Dealer", email)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.verificationRequired").value(true))
                .andExpect(jsonPath("$.dealer.emailVerified").value(false))
                .andExpect(jsonPath("$.token").doesNotExist());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginPayload(email)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("EMAIL_NOT_VERIFIED"));

        MvcResult confirmation = mockMvc.perform(post("/api/auth/email-verification/confirm")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(confirmPayload(email, lastEmailCode(email))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isString())
                .andReturn();

        String token = JsonPath.read(confirmation.getResponse().getContentAsString(), "$.token");
        mockMvc.perform(get("/api/dealers/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.emailVerified").value(true));

        Dealer dealer = dealerRepository.findByEmailIgnoreCase(email).orElseThrow();
        assertThat(dealer.isEmailVerified()).isTrue();
    }

    /**
     * Verifies resend delivers a fresh active code and unknown emails remain indistinguishable.
     *
     * @throws Exception when MockMvc cannot execute a request
     */
    @Test
    void resendsCodeWithoutRevealingUnknownAccounts() throws Exception {
        String email = "resend@example.com";
        mockMvc.perform(post("/api/dealers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registration("Resend Dealer", email)))
                .andExpect(status().isCreated());
        int deliveriesAfterRegistration = recordingCodeSender.sentCodes().size();

        mockMvc.perform(post("/api/auth/email-verification/request")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"resend@example.com\"}"))
                .andExpect(status().isNoContent());
        assertThat(recordingCodeSender.sentCodes()).hasSize(deliveriesAfterRegistration + 1);

        mockMvc.perform(post("/api/auth/email-verification/request")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"unknown@example.com\"}"))
                .andExpect(status().isNoContent());
        assertThat(recordingCodeSender.sentCodes()).hasSize(deliveriesAfterRegistration + 1);

        mockMvc.perform(post("/api/auth/email-verification/confirm")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(confirmPayload(email, lastEmailCode(email))))
                .andExpect(status().isOk());
    }

    /**
     * Returns the latest recorded email-verification code for one destination.
     *
     * @param email expected delivery destination
     * @return latest matching plaintext test code
     */
    private String lastEmailCode(String email) {
        List<RecordingCodeSender.SentCode> sentCodes = recordingCodeSender.sentCodes();
        return sentCodes.stream()
                .filter(sent -> sent.destination().equals(email))
                .filter(sent -> sent.purpose() == VerificationPurpose.EMAIL_VERIFICATION)
                .reduce((first, second) -> second)
                .orElseThrow()
                .code();
    }

    /**
     * Builds the local-login JSON payload using the shared registration password.
     *
     * @param email account email
     * @return serialized login request
     */
    private String loginPayload(String email) {
        return """
                {"email":"%s","password":"password123"}
                """.formatted(email);
    }

    /**
     * Builds an email-verification confirmation payload.
     *
     * @param email account email
     * @param code delivered one-time code
     * @return serialized confirmation request
     */
    private String confirmPayload(String email, String code) {
        return """
                {"email":"%s","code":"%s"}
                """.formatted(email, code);
    }

    @TestConfiguration
    static class RecordingSenderConfiguration {

        /**
         * Replaces external delivery with an in-memory recorder for integration assertions.
         *
         * @return primary recording code sender
         */
        @Bean
        @Primary
        RecordingCodeSender recordingCodeSender() {
            return new RecordingCodeSender();
        }
    }
}
