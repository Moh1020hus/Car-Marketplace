package com.souqsayarat.admin.web;

import com.souqsayarat.admin.application.ModerationService;
import com.souqsayarat.listing.ReportStatus;
import com.souqsayarat.listing.application.ListingReportResponse;
import com.souqsayarat.shared.web.PageResponse;
import com.souqsayarat.shared.web.PaginationRequest;
import jakarta.validation.constraints.Positive;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
@RequestMapping("/api/admin/reports")
public class AdminReportController {

    private final ModerationService moderationService;

    /**
     * Creates the admin report-review controller with its moderation use case.
     *
     * @param moderationService moderation orchestration service
     */
    public AdminReportController(ModerationService moderationService) {
        this.moderationService = moderationService;
    }

    /**
     * Pages listing reports awaiting or completing moderation review.
     *
     * @param status moderation status filter, open reports by default
     * @param page zero-based page index
     * @param size requested page size, capped at 100
     * @return matching report page
     */
    @GetMapping
    public PageResponse<ListingReportResponse> reports(
            @RequestParam(defaultValue = "OPEN") ReportStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        PaginationRequest pagination = PaginationRequest.of(page, size);
        return PageResponse.from(moderationService.reports(status, pagination.page(), pagination.size()));
    }

    /**
     * Resolves an open report as valid, removing the reported listing from the marketplace.
     *
     * @param reportId positive report identifier
     * @return empty HTTP 204 response
     */
    @PostMapping("/{reportId}/resolve")
    public ResponseEntity<Void> resolve(@PathVariable @Positive Long reportId) {
        moderationService.resolveReport(reportId);
        return ResponseEntity.noContent().build();
    }

    /**
     * Dismisses an open report as invalid without touching the reported listing.
     *
     * @param reportId positive report identifier
     * @return empty HTTP 204 response
     */
    @PostMapping("/{reportId}/dismiss")
    public ResponseEntity<Void> dismiss(@PathVariable @Positive Long reportId) {
        moderationService.dismissReport(reportId);
        return ResponseEntity.noContent().build();
    }
}
