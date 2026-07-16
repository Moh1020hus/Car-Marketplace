package com.souqsayarat.system;

import com.jayway.jsonpath.JsonPath;
import com.souqsayarat.support.MvcIntegrationTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import static com.souqsayarat.support.ApiTestRequests.listing;
import static com.souqsayarat.support.ApiTestRequests.message;
import static com.souqsayarat.support.ApiTestRequests.registration;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class MarketplaceSystemTests extends MvcIntegrationTestSupport {

    /**
     * Exercises a complete marketplace journey through HTTP, security, services, and PostgreSQL.
     *
     * @throws Exception when MockMvc cannot execute a workflow request
     */
    @Test
    void completesSellerBuyerMessagingAndSaleJourney() throws Exception {
        TestSession seller = register("System Seller", "system-seller@example.com");
        TestSession buyer = register("System Buyer", "system-buyer@example.com");
        long listingId = createListing(seller.token());

        mockMvc.perform(post("/api/saved-listings/{listingId}", listingId)
                        .header("Authorization", bearer(buyer.token())))
                .andExpect(status().isNoContent());

        long conversationId = startConversation(listingId, buyer.token());

        mockMvc.perform(post("/api/conversations/{id}/messages", conversationId)
                        .header("Authorization", bearer(seller.token()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(message("Yes, the car is still available")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.mine").value(true))
                .andExpect(jsonPath("$.body").value("Yes, the car is still available"));

        mockMvc.perform(get("/api/conversations/{id}/messages", conversationId)
                        .header("Authorization", bearer(buyer.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].body").value("Is this car available?"))
                .andExpect(jsonPath("$.content[1].body").value("Yes, the car is still available"));

        mockMvc.perform(get("/api/saved-listings")
                        .header("Authorization", bearer(buyer.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].listing.id").value(listingId));

        mockMvc.perform(post("/api/listings/{id}/mark-sold", listingId)
                        .header("Authorization", bearer(seller.token())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SOLD"));

        mockMvc.perform(get("/api/dealers/{id}", seller.dealerId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("System Seller"));
    }

    /**
     * Registers a dealer through the public API and extracts its client session values.
     *
     * @param name dealer display name
     * @param email unique dealer email
     * @return token and dealer identifier returned by the API
     * @throws Exception when MockMvc cannot execute the request
     */
    private TestSession register(String name, String email) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/dealers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registration(name, email)))
                .andExpect(status().isCreated())
                .andReturn();
        String response = result.getResponse().getContentAsString();
        return new TestSession(JsonPath.read(response, "$.token"),
                ((Number) JsonPath.read(response, "$.dealer.id")).longValue());
    }

    /**
     * Creates a listing through the authenticated seller API.
     *
     * @param token seller application token
     * @return created listing identifier
     * @throws Exception when MockMvc cannot execute the request
     */
    private long createListing(String token) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/listings")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(listing("Toyota", "Corolla")))
                .andExpect(status().isCreated())
                .andReturn();
        return ((Number) JsonPath.read(result.getResponse().getContentAsString(), "$.id")).longValue();
    }

    /**
     * Starts a buyer conversation through the listing-scoped messaging endpoint.
     *
     * @param listingId listing being discussed
     * @param token buyer application token
     * @return conversation identifier
     * @throws Exception when MockMvc cannot execute the request
     */
    private long startConversation(long listingId, String token) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/listings/{listingId}/conversations", listingId)
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(message("Is this car available?")))
                .andExpect(status().isCreated())
                .andReturn();
        return ((Number) JsonPath.read(result.getResponse().getContentAsString(), "$.id")).longValue();
    }

    /**
     * Prefixes an application token for use in the HTTP Authorization header.
     *
     * @param token application token
     * @return bearer header value
     */
    private String bearer(String token) {
        return "Bearer " + token;
    }

    private record TestSession(String token, long dealerId) {
    }
}
