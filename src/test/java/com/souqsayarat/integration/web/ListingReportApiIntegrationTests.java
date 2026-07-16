package com.souqsayarat.integration.web;

import com.souqsayarat.dealer.Dealer;
import com.souqsayarat.dealer.DealerRepository;
import com.souqsayarat.dealer.DealerRole;
import com.souqsayarat.listing.Listing;
import com.souqsayarat.listing.ListingReport;
import com.souqsayarat.listing.ListingReportRepository;
import com.souqsayarat.listing.ListingRepository;
import com.souqsayarat.listing.ListingStatus;
import com.souqsayarat.listing.ReportReason;
import com.souqsayarat.listing.ReportStatus;
import com.souqsayarat.support.MvcIntegrationTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import static com.souqsayarat.support.TestFixtures.dealer;
import static com.souqsayarat.support.TestFixtures.listing;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ListingReportApiIntegrationTests extends MvcIntegrationTestSupport {

    @Autowired
    private DealerRepository dealerRepository;

    @Autowired
    private ListingRepository listingRepository;

    @Autowired
    private ListingReportRepository listingReportRepository;

    /**
     * Verifies an authenticated dealer files a report and it is stored open.
     *
     * @throws Exception when MockMvc cannot execute a request
     */
    @Test
    void dealerReportsAnotherDealersListing() throws Exception {
        Dealer owner = dealerRepository.save(dealer("report-owner@example.com"));
        Dealer reporter = dealerRepository.save(dealer("reporter@example.com"));
        Listing listing = listingRepository.saveAndFlush(listing(owner, "Reported Make"));

        mockMvc.perform(post("/api/listings/{id}/reports", listing.getId())
                        .header("Authorization", authorizationFor(reporter))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"SCAM\",\"comment\":\"Fake photos\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.listingId").value(listing.getId()))
                .andExpect(jsonPath("$.reason").value("SCAM"))
                .andExpect(jsonPath("$.status").value("OPEN"));

        assertThat(listingReportRepository.count()).isEqualTo(1);
    }

    /**
     * Verifies the same dealer cannot report the same listing twice.
     *
     * @throws Exception when MockMvc cannot execute a request
     */
    @Test
    void rejectsDuplicateReportWithConflict() throws Exception {
        Dealer owner = dealerRepository.save(dealer("dup-owner@example.com"));
        Dealer reporter = dealerRepository.save(dealer("dup-reporter@example.com"));
        Listing listing = listingRepository.saveAndFlush(listing(owner, "Twice Reported"));
        String body = "{\"reason\":\"SCAM\"}";

        mockMvc.perform(post("/api/listings/{id}/reports", listing.getId())
                        .header("Authorization", authorizationFor(reporter))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/listings/{id}/reports", listing.getId())
                        .header("Authorization", authorizationFor(reporter))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict());
    }

    /**
     * Verifies a dealer cannot report their own listing.
     *
     * @throws Exception when MockMvc cannot execute a request
     */
    @Test
    void rejectsReportingOwnListing() throws Exception {
        Dealer owner = dealerRepository.save(dealer("self-report@example.com"));
        Listing listing = listingRepository.saveAndFlush(listing(owner, "Own Make"));

        mockMvc.perform(post("/api/listings/{id}/reports", listing.getId())
                        .header("Authorization", authorizationFor(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"OTHER\"}"))
                .andExpect(status().isBadRequest());
    }

    /**
     * Verifies anonymous clients cannot file reports.
     *
     * @throws Exception when MockMvc cannot execute a request
     */
    @Test
    void rejectsAnonymousReport() throws Exception {
        mockMvc.perform(post("/api/listings/1/reports")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"SCAM\"}"))
                .andExpect(status().isUnauthorized());
    }

    /**
     * Verifies a missing reason fails request validation.
     *
     * @throws Exception when MockMvc cannot execute a request
     */
    @Test
    void rejectsReportWithoutReason() throws Exception {
        Dealer owner = dealerRepository.save(dealer("noreason-owner@example.com"));
        Dealer reporter = dealerRepository.save(dealer("noreason-reporter@example.com"));
        Listing listing = listingRepository.saveAndFlush(listing(owner, "No Reason"));

        mockMvc.perform(post("/api/listings/{id}/reports", listing.getId())
                        .header("Authorization", authorizationFor(reporter))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"comment\":\"missing reason\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    /**
     * Verifies an administrator pages open reports newest first.
     *
     * @throws Exception when MockMvc cannot execute a request
     */
    @Test
    void adminListsOpenReports() throws Exception {
        Dealer admin = admin("reports-admin@example.com");
        ListingReport report = persistedReport("list-owner@example.com", "list-reporter@example.com", "Listed Make");

        mockMvc.perform(get("/api/admin/reports")
                        .header("Authorization", authorizationFor(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(report.getId()))
                .andExpect(jsonPath("$.content[0].status").value("OPEN"))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    /**
     * Verifies resolving a report closes it and removes the reported listing.
     *
     * @throws Exception when MockMvc cannot execute a request
     */
    @Test
    void adminResolvesReportAndListingIsTakenDown() throws Exception {
        Dealer admin = admin("resolve-admin@example.com");
        ListingReport report = persistedReport("resolve-owner@example.com", "resolve-reporter@example.com",
                "Resolved Make");

        mockMvc.perform(post("/api/admin/reports/{id}/resolve", report.getId())
                        .header("Authorization", authorizationFor(admin)))
                .andExpect(status().isNoContent());

        assertThat(listingReportRepository.findById(report.getId()).orElseThrow().getStatus())
                .isEqualTo(ReportStatus.RESOLVED);
        assertThat(listingRepository.findById(report.getListing().getId()).orElseThrow().getStatus())
                .isEqualTo(ListingStatus.REMOVED);
    }

    /**
     * Verifies dismissing a report closes it while the listing stays active.
     *
     * @throws Exception when MockMvc cannot execute a request
     */
    @Test
    void adminDismissesReportWithoutTakedown() throws Exception {
        Dealer admin = admin("dismiss-admin@example.com");
        ListingReport report = persistedReport("dismiss-owner@example.com", "dismiss-reporter@example.com",
                "Dismissed Make");

        mockMvc.perform(post("/api/admin/reports/{id}/dismiss", report.getId())
                        .header("Authorization", authorizationFor(admin)))
                .andExpect(status().isNoContent());

        assertThat(listingReportRepository.findById(report.getId()).orElseThrow().getStatus())
                .isEqualTo(ReportStatus.DISMISSED);
        assertThat(listingRepository.findById(report.getListing().getId()).orElseThrow().getStatus())
                .isEqualTo(ListingStatus.ACTIVE);

        mockMvc.perform(post("/api/admin/reports/{id}/resolve", report.getId())
                        .header("Authorization", authorizationFor(admin)))
                .andExpect(status().isConflict());
    }

    /**
     * Verifies ordinary dealers cannot access the admin report queue.
     *
     * @throws Exception when MockMvc cannot execute a request
     */
    @Test
    void forbidsDealerFromReportQueue() throws Exception {
        Dealer dealer = dealerRepository.saveAndFlush(dealer("queue-dealer@example.com"));

        mockMvc.perform(get("/api/admin/reports")
                        .header("Authorization", authorizationFor(dealer)))
                .andExpect(status().isForbidden());
    }

    /**
     * Persists an administrator fixture for endpoint authorization.
     *
     * @param email unique administrator email
     * @return persisted administrator
     */
    private Dealer admin(String email) {
        Dealer admin = dealer(email);
        admin.setRole(DealerRole.ADMIN);
        return dealerRepository.saveAndFlush(admin);
    }

    /**
     * Persists an open report with fresh owner, reporter, and listing fixtures.
     *
     * @param ownerEmail unique listing-owner email
     * @param reporterEmail unique reporter email
     * @param make listing make used to distinguish fixtures
     * @return persisted open report
     */
    private ListingReport persistedReport(String ownerEmail, String reporterEmail, String make) {
        Dealer owner = dealerRepository.save(dealer(ownerEmail));
        Dealer reporter = dealerRepository.save(dealer(reporterEmail));
        Listing listing = listingRepository.save(listing(owner, make));
        ListingReport report = new ListingReport();
        report.setListing(listing);
        report.setReporter(reporter);
        report.setReason(ReportReason.SCAM);
        report.setComment("Integration test report");
        return listingReportRepository.saveAndFlush(report);
    }
}
