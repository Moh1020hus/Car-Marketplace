package com.souqsayarat.listing.application;

import com.souqsayarat.dealer.Dealer;
import com.souqsayarat.dealer.DealerRepository;
import com.souqsayarat.listing.Listing;
import com.souqsayarat.listing.ListingReport;
import com.souqsayarat.listing.ListingReportRepository;
import com.souqsayarat.listing.ListingRepository;
import com.souqsayarat.listing.ReportReason;
import com.souqsayarat.listing.ReportStatus;
import com.souqsayarat.shared.error.ApplicationException;
import com.souqsayarat.shared.error.ErrorType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ListingReportServiceTests {

    private ListingReportRepository listingReportRepository;
    private ListingRepository listingRepository;
    private DealerRepository dealerRepository;
    private ListingCommandService listingCommandService;
    private ListingReportService service;

    /**
     * Creates the service under test with mocked persistence and takedown collaborators.
     */
    @BeforeEach
    void setUp() {
        listingReportRepository = mock(ListingReportRepository.class);
        listingRepository = mock(ListingRepository.class);
        dealerRepository = mock(DealerRepository.class);
        listingCommandService = mock(ListingCommandService.class);
        service = new ListingReportService(
                listingReportRepository, listingRepository, dealerRepository, listingCommandService);
    }

    /**
     * Verifies a valid report is persisted as open with the submitted reason and comment.
     */
    @Test
    void submitPersistsOpenReport() {
        Listing listing = listing(10L, owner(1L));
        Dealer reporter = dealer(2L);
        when(listingRepository.findById(10L)).thenReturn(Optional.of(listing));
        when(listingReportRepository.existsByReporterIdAndListingId(2L, 10L)).thenReturn(false);
        when(dealerRepository.findById(2L)).thenReturn(Optional.of(reporter));
        when(listingReportRepository.save(any(ListingReport.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ListingReportResponse response = service.submit(10L, 2L, ReportReason.SCAM, "Fake photos");

        assertThat(response.listingId()).isEqualTo(10L);
        assertThat(response.reporterId()).isEqualTo(2L);
        assertThat(response.reason()).isEqualTo(ReportReason.SCAM);
        assertThat(response.comment()).isEqualTo("Fake photos");
        assertThat(response.status()).isEqualTo(ReportStatus.OPEN);
    }

    /**
     * Verifies reporting an unknown listing fails with a not-found error.
     */
    @Test
    void submitRejectsUnknownListing() {
        when(listingRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.submit(99L, 2L, ReportReason.OTHER, null))
                .isInstanceOfSatisfying(ApplicationException.class,
                        ex -> assertThat(ex.type()).isEqualTo(ErrorType.NOT_FOUND));
    }

    /**
     * Verifies a dealer cannot report their own listing.
     */
    @Test
    void submitRejectsOwnListing() {
        when(listingRepository.findById(10L)).thenReturn(Optional.of(listing(10L, owner(2L))));

        assertThatThrownBy(() -> service.submit(10L, 2L, ReportReason.WRONG_INFO, null))
                .isInstanceOfSatisfying(ApplicationException.class,
                        ex -> assertThat(ex.type()).isEqualTo(ErrorType.BAD_REQUEST));
    }

    /**
     * Verifies a second report by the same dealer for the same listing conflicts.
     */
    @Test
    void submitRejectsDuplicateReport() {
        when(listingRepository.findById(10L)).thenReturn(Optional.of(listing(10L, owner(1L))));
        when(listingReportRepository.existsByReporterIdAndListingId(2L, 10L)).thenReturn(true);

        assertThatThrownBy(() -> service.submit(10L, 2L, ReportReason.SCAM, null))
                .isInstanceOfSatisfying(ApplicationException.class,
                        ex -> assertThat(ex.type()).isEqualTo(ErrorType.CONFLICT));
    }

    /**
     * Verifies resolving an open report marks it resolved and takes the listing down.
     */
    @Test
    void resolveMarksResolvedAndRemovesListing() {
        ListingReport report = openReport(5L, listing(10L, owner(1L)), dealer(2L));
        when(listingReportRepository.findById(5L)).thenReturn(Optional.of(report));

        service.resolve(5L);

        assertThat(report.getStatus()).isEqualTo(ReportStatus.RESOLVED);
        verify(listingCommandService).removeByAdmin(10L);
    }

    /**
     * Verifies dismissing an open report closes it without touching the listing.
     */
    @Test
    void dismissClosesReportWithoutTakedown() {
        ListingReport report = openReport(5L, listing(10L, owner(1L)), dealer(2L));
        when(listingReportRepository.findById(5L)).thenReturn(Optional.of(report));

        service.dismiss(5L);

        assertThat(report.getStatus()).isEqualTo(ReportStatus.DISMISSED);
        verify(listingCommandService, never()).removeByAdmin(any());
    }

    /**
     * Verifies an already-reviewed report cannot be reviewed again.
     */
    @Test
    void rejectsReviewOfAlreadyReviewedReport() {
        ListingReport report = openReport(5L, listing(10L, owner(1L)), dealer(2L));
        report.setStatus(ReportStatus.DISMISSED);
        when(listingReportRepository.findById(5L)).thenReturn(Optional.of(report));

        assertThatThrownBy(() -> service.resolve(5L))
                .isInstanceOfSatisfying(ApplicationException.class,
                        ex -> assertThat(ex.type()).isEqualTo(ErrorType.CONFLICT));
        verify(listingCommandService, never()).removeByAdmin(any());
    }

    /**
     * Creates a dealer stub with an identifier.
     *
     * @param id dealer identifier
     * @return dealer stub
     */
    private Dealer dealer(Long id) {
        Dealer dealer = new Dealer();
        dealer.setId(id);
        return dealer;
    }

    /**
     * Creates a listing owner stub with an identifier.
     *
     * @param id owner identifier
     * @return owner stub
     */
    private Dealer owner(Long id) {
        return dealer(id);
    }

    /**
     * Creates a listing stub owned by the supplied dealer.
     *
     * @param id listing identifier
     * @param owner owning dealer stub
     * @return listing stub
     */
    private Listing listing(Long id, Dealer owner) {
        Listing listing = new Listing();
        listing.setId(id);
        listing.setDealer(owner);
        return listing;
    }

    /**
     * Creates an open report stub for review scenarios.
     *
     * @param id report identifier
     * @param listing reported listing stub
     * @param reporter reporting dealer stub
     * @return open report stub
     */
    private ListingReport openReport(Long id, Listing listing, Dealer reporter) {
        ListingReport report = new ListingReport();
        report.setId(id);
        report.setListing(listing);
        report.setReporter(reporter);
        report.setReason(ReportReason.SCAM);
        return report;
    }
}
