package com.souqsayarat.integration.web;

import com.souqsayarat.auth.application.port.VerificationCodeSender;
import com.souqsayarat.support.MvcIntegrationTestSupport;
import com.souqsayarat.support.RecordingCodeSender;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;

import java.util.List;

import static com.souqsayarat.support.ApiTestRequests.registration;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PasswordResetApiIntegrationTests extends MvcIntegrationTestSupport {

    @Autowired
    private RecordingCodeSender recordingCodeSender;

    /**
     * Verifies the complete reset flow: request, delivered code, new password, working login.
     *
     * @throws Exception when MockMvc cannot execute a request
     */
    @Test
    void resetsPasswordAndAllowsLoginWithNewPassword() throws Exception {
        registerDealer("reset@example.com");

        mockMvc.perform(post("/api/auth/password/forgot")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"reset@example.com\"}"))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/auth/password/reset")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(resetPayload("reset@example.com", lastDeliveredCode(), "fresh-password-1")))
                .andExpect(status().isNoContent());

        login("reset@example.com", "password123").andExpect(status().isUnauthorized());
        login("reset@example.com", "fresh-password-1").andExpect(status().isOk());
    }

    /**
     * Verifies that a wrong code is rejected while the delivered code stays usable afterwards.
     *
     * @throws Exception when MockMvc cannot execute a request
     */
    @Test
    void rejectsWrongCodeWithoutInvalidatingDeliveredCode() throws Exception {
        registerDealer("retry@example.com");

        mockMvc.perform(post("/api/auth/password/forgot")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"retry@example.com\"}"))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/auth/password/reset")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(resetPayload("retry@example.com", "000000", "fresh-password-2")))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/auth/password/reset")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(resetPayload("retry@example.com", lastDeliveredCode(), "fresh-password-2")))
                .andExpect(status().isNoContent());

        login("retry@example.com", "fresh-password-2").andExpect(status().isOk());
    }

    /**
     * Verifies that a consumed code cannot reset the password a second time.
     *
     * @throws Exception when MockMvc cannot execute a request
     */
    @Test
    void rejectsReuseOfConsumedCode() throws Exception {
        registerDealer("reuse@example.com");

        mockMvc.perform(post("/api/auth/password/forgot")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"reuse@example.com\"}"))
                .andExpect(status().isNoContent());
        String code = lastDeliveredCode();

        mockMvc.perform(post("/api/auth/password/reset")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(resetPayload("reuse@example.com", code, "fresh-password-3")))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/auth/password/reset")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(resetPayload("reuse@example.com", code, "hijacked-password")))
                .andExpect(status().isUnauthorized());
    }

    /**
     * Verifies that unknown emails receive the identical response and no delivery occurs.
     *
     * @throws Exception when MockMvc cannot execute a request
     */
    @Test
    void respondsIdenticallyForUnknownEmail() throws Exception {
        int deliveriesBefore = recordingCodeSender.sentCodes().size();

        mockMvc.perform(post("/api/auth/password/forgot")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"nobody@example.com\"}"))
                .andExpect(status().isNoContent());

        assertThat(recordingCodeSender.sentCodes()).hasSize(deliveriesBefore);
    }

    /**
     * Registers a local dealer through the public registration endpoint.
     *
     * @param email unique dealer email
     * @throws Exception when MockMvc cannot execute the request
     */
    private void registerDealer(String email) throws Exception {
        mockMvc.perform(post("/api/dealers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registration("Reset Dealer", email)))
                .andExpect(status().isCreated());
    }

    /**
     * Returns the code from the most recent recorded delivery.
     *
     * @return last delivered verification code
     */
    private String lastDeliveredCode() {
        List<RecordingCodeSender.SentCode> sent = recordingCodeSender.sentCodes();
        assertThat(sent).isNotEmpty();
        return sent.get(sent.size() - 1).code();
    }

    /**
     * Builds the reset confirmation JSON payload.
     *
     * @param email account email
     * @param code delivered one-time code
     * @param newPassword replacement password
     * @return serialized reset request
     */
    private String resetPayload(String email, String code, String newPassword) {
        return """
                {
                  "email": "%s",
                  "code": "%s",
                  "newPassword": "%s"
                }
                """.formatted(email, code, newPassword);
    }

    /**
     * Performs a login attempt with the supplied credentials.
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

    @TestConfiguration
    static class RecordingSenderConfiguration {

        /**
         * Replaces the configured code sender with the recording fake for assertions.
         *
         * @return primary recording sender bean
         */
        @Bean
        @Primary
        RecordingCodeSender recordingCodeSender() {
            return new RecordingCodeSender();
        }
    }
}
