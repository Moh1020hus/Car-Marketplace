package com.souqsayarat.performance;

import com.souqsayarat.dealer.Dealer;
import com.souqsayarat.dealer.DealerRepository;
import com.souqsayarat.listing.Listing;
import com.souqsayarat.listing.ListingRepository;
import com.souqsayarat.support.MvcIntegrationTestSupport;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static com.souqsayarat.support.TestFixtures.dealer;
import static com.souqsayarat.support.TestFixtures.listing;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Tag("performance")
class ListingSearchPerformanceTests extends MvcIntegrationTestSupport {

    private static final int REQUEST_COUNT = 30;
    private static final Duration P95_BUDGET = Duration.ofMillis(1500);

    @Autowired
    private DealerRepository dealerRepository;

    @Autowired
    private ListingRepository listingRepository;

    /**
     * Detects gross listing-search latency regressions with a warm application and realistic result set.
     *
     * @throws Exception when MockMvc cannot execute a measured request
     */
    @Test
    void keepsWarmListingSearchWithinLatencyBudget() throws Exception {
        Dealer owner = dealerRepository.save(dealer("performance-owner@example.com"));
        List<Listing> listings = new ArrayList<>();
        for (int index = 0; index < 100; index++) {
            listings.add(listing(owner, "Performance Make"));
        }
        listingRepository.saveAllAndFlush(listings);

        executeSearch();
        List<Duration> durations = new ArrayList<>();
        for (int request = 0; request < REQUEST_COUNT; request++) {
            Instant startedAt = Instant.now();
            executeSearch();
            durations.add(Duration.between(startedAt, Instant.now()));
        }

        durations.sort(Duration::compareTo);
        Duration p95 = durations.get((int) Math.ceil(REQUEST_COUNT * 0.95) - 1);
        assertThat(p95)
                .as("warm listing-search p95 latency")
                .isLessThan(P95_BUDGET);
    }

    /**
     * Executes the public listing search used by the performance regression sample.
     *
     * @throws Exception when MockMvc cannot execute the request
     */
    private void executeSearch() throws Exception {
        mockMvc.perform(get("/api/listings")
                        .queryParam("make", "Performance")
                        .queryParam("page", "0")
                        .queryParam("size", "20"))
                .andExpect(status().isOk());
    }
}
