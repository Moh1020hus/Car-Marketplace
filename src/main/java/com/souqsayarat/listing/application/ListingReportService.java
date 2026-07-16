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
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ListingReportService {

    private final ListingReportRepository listingReportRepository;
    private final ListingRepository listingRepository;
    private final DealerRepository dealerRepository;
    private final ListingCommandService listingCommandService;

    /**
     * Creates the listing-report service with persistence and takedown dependencies.
     *
     * @param listingReportRepository repository used to persist reports
     * @param listingRepository repository used to resolve reported listings
     * @param dealerRepository repository used to resolve reporters
     * @param listingCommandService listing write service used for resolution takedowns
     */
    public ListingReportService(ListingReportRepository listingReportRepository,
                                ListingRepository listingRepository,
                                DealerRepository dealerRepository,
                                ListingCommandService listingCommandService) {
        this.listingReportRepository = listingReportRepository;
        this.listingRepository = listingRepository;
        this.dealerRepository = dealerRepository;
        this.listingCommandService = listingCommandService;
    }

    /**
     * Files a report against another dealer's listing; each dealer may report a listing once.
     *
     * @param listingId reported listing identifier
     * @param reporterId authenticated reporting dealer identifier
     * @param reason structured report reason
     * @param comment optional free-text detail
     * @return created report response
     */
    @Transactional
    public ListingReportResponse submit(Long listingId, Long reporterId, ReportReason reason, String comment) {
        Listing listing = listingRepository.findById(listingId)
                .orElseThrow(() -> new ApplicationException(ErrorType.NOT_FOUND, "Listing not found"));
        if (listing.getDealer().getId().equals(reporterId)) {
            throw new ApplicationException(ErrorType.BAD_REQUEST, "You cannot report your own listing");
        }
        if (listingReportRepository.existsByReporterIdAndListingId(reporterId, listingId)) {
            throw new ApplicationException(ErrorType.CONFLICT, "You already reported this listing");
        }
        Dealer reporter = dealerRepository.findById(reporterId)
                .orElseThrow(() -> new ApplicationException(ErrorType.NOT_FOUND, "Dealer not found"));

        ListingReport report = new ListingReport();
        report.setListing(listing);
        report.setReporter(reporter);
        report.setReason(reason);
        report.setComment(comment);
        return ListingReportResponse.from(listingReportRepository.save(report));
    }

    /**
     * Pages reports in one moderation status for admin review, newest first.
     *
     * @param status moderation status filter
     * @param page zero-based page index
     * @param size validated page size
     * @return matching report page
     */
    @Transactional(readOnly = true)
    public Page<ListingReportResponse> reportsByStatus(ReportStatus status, int page, int size) {
        return listingReportRepository
                .findByStatus(status, PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt")))
                .map(ListingReportResponse::from);
    }

    /**
     * Resolves an open report as valid and removes the reported listing from the marketplace.
     *
     * @param reportId report identifier
     */
    @Transactional
    public void resolve(Long reportId) {
        ListingReport report = requireOpenReport(reportId);
        report.setStatus(ReportStatus.RESOLVED);
        listingCommandService.removeByAdmin(report.getListing().getId());
    }

    /**
     * Dismisses an open report as invalid without touching the reported listing.
     *
     * @param reportId report identifier
     */
    @Transactional
    public void dismiss(Long reportId) {
        ListingReport report = requireOpenReport(reportId);
        report.setStatus(ReportStatus.DISMISSED);
    }

    /**
     * Resolves a report and verifies it is still awaiting moderation.
     *
     * @param reportId report identifier
     * @return open report
     */
    private ListingReport requireOpenReport(Long reportId) {
        ListingReport report = listingReportRepository.findById(reportId)
                .orElseThrow(() -> new ApplicationException(ErrorType.NOT_FOUND, "Report not found"));
        if (report.getStatus() != ReportStatus.OPEN) {
            throw new ApplicationException(ErrorType.CONFLICT,
                    "Report has already been reviewed (%s)".formatted(report.getStatus()));
        }
        return report;
    }
}
