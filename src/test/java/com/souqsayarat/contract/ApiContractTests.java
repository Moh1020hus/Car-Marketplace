package com.souqsayarat.contract;

import com.souqsayarat.dealer.Dealer;
import com.souqsayarat.dealer.DealerRepository;
import com.souqsayarat.listing.Listing;
import com.souqsayarat.listing.ListingRepository;
import com.souqsayarat.support.MvcIntegrationTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import static com.souqsayarat.support.ApiTestRequests.registration;
import static com.souqsayarat.support.TestFixtures.dealer;
import static com.souqsayarat.support.TestFixtures.listing;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ApiContractTests extends MvcIntegrationTestSupport {

    @Autowired
    private DealerRepository dealerRepository;

    @Autowired
    private ListingRepository listingRepository;

    /**
     * Locks the registration response field names expected by mobile and web clients.
     *
     * @throws Exception when MockMvc cannot execute the request
     */
    @Test
    void registrationResponsePreservesPublicContract() throws Exception {
        mockMvc.perform(post("/api/dealers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registration("Contract Dealer", "contract@example.com")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").doesNotExist())
                .andExpect(jsonPath("$.verificationRequired").value(true))
                .andExpect(jsonPath("$.dealer.id").isNumber())
                .andExpect(jsonPath("$.dealer.name").isString())
                .andExpect(jsonPath("$.dealer.email").isString())
                .andExpect(jsonPath("$.dealer.phone").isString())
                .andExpect(jsonPath("$.dealer.city").isString())
                .andExpect(jsonPath("$.dealer.subscriptionTier").isString())
                .andExpect(jsonPath("$.dealer.role").value("DEALER"))
                .andExpect(jsonPath("$.dealer.emailVerified").value(false))
                .andExpect(jsonPath("$.dealer.createdAt").isString())
                .andExpect(jsonPath("$.dealer.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.dealer.googleSub").doesNotExist());
    }

    /**
     * Locks the listing response and Spring page fields consumed by listing screens.
     *
     * @throws Exception when MockMvc cannot execute the request
     */
    @Test
    void listingSearchResponsePreservesPageContract() throws Exception {
        Dealer owner = dealerRepository.save(dealer("contract-owner@example.com"));
        Listing saved = listingRepository.saveAndFlush(listing(owner, "Contract Make"));

        mockMvc.perform(get("/api/listings").queryParam("make", "Contract Make"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.number").isNumber())
                .andExpect(jsonPath("$.size").isNumber())
                .andExpect(jsonPath("$.totalElements").isNumber())
                .andExpect(jsonPath("$.totalPages").isNumber())
                .andExpect(jsonPath("$.first").isBoolean())
                .andExpect(jsonPath("$.last").isBoolean())
                .andExpect(jsonPath("$.empty").isBoolean())
                .andExpect(jsonPath("$.content[0].id").value(saved.getId()))
                .andExpect(jsonPath("$.content[0].dealerId").value(owner.getId()))
                .andExpect(jsonPath("$.content[0].make").isString())
                .andExpect(jsonPath("$.content[0].model").isString())
                .andExpect(jsonPath("$.content[0].year").isNumber())
                .andExpect(jsonPath("$.content[0].priceUsd").isNumber())
                .andExpect(jsonPath("$.content[0].mileageKm").isNumber())
                .andExpect(jsonPath("$.content[0].city").isString())
                .andExpect(jsonPath("$.content[0].status").isString())
                .andExpect(jsonPath("$.content[0].boosted").isBoolean())
                .andExpect(jsonPath("$.content[0].createdAt").isString());
    }

    /**
     * Locks the safe application-error payload returned across HTTP adapters.
     *
     * @throws Exception when MockMvc cannot execute the request
     */
    @Test
    void applicationErrorsPreserveMessageContract() throws Exception {
        mockMvc.perform(get("/api/listings/{id}", Long.MAX_VALUE))
                .andExpect(status().isNotFound())
                .andExpect(header().exists("X-Request-Id"))
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Listing not found"))
                .andExpect(jsonPath("$.fieldErrors").isMap())
                .andExpect(jsonPath("$.timestamp").isString())
                .andExpect(jsonPath("$.path").value("/api/listings/" + Long.MAX_VALUE))
                .andExpect(jsonPath("$.requestId").isNotEmpty());
    }

    /**
     * Locks field-level validation errors and client-supplied request correlation identifiers.
     *
     * @throws Exception when MockMvc cannot execute the request
     */
    @Test
    void validationErrorsPreserveStandardEnvelope() throws Exception {
        mockMvc.perform(post("/api/dealers")
                        .header("X-Request-Id", "contract-request-123")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(header().string("X-Request-Id", "contract-request-123"))
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fieldErrors.email").exists())
                .andExpect(jsonPath("$.requestId").value("contract-request-123"));
    }

    /**
     * Verifies that invalid pagination values return a stable client error instead of an internal failure.
     *
     * @throws Exception when MockMvc cannot execute the request
     */
    @Test
    void invalidPaginationReturnsBadRequestEnvelope() throws Exception {
        mockMvc.perform(get("/api/listings").queryParam("page", "-1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"))
                .andExpect(jsonPath("$.message").value("Page must be zero or greater"));
    }
}
