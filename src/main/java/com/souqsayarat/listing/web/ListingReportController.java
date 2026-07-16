package com.souqsayarat.listing.web;

import com.souqsayarat.auth.security.DealerPrincipal;
import com.souqsayarat.listing.application.ListingReportResponse;
import com.souqsayarat.listing.application.ListingReportService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/listings/{listingId}/reports")
public class ListingReportController {

    private final ListingReportService listingReportService;

    /**
     * Creates the listing-report HTTP adapter.
     *
     * @param listingReportService report application service
     */
    public ListingReportController(ListingReportService listingReportService) {
        this.listingReportService = listingReportService;
    }

    /**
     * Files a report against a listing on behalf of the authenticated dealer.
     *
     * @param listingId reported listing identifier
     * @param request validated report reason and optional comment
     * @param principal authenticated reporter
     * @return HTTP 201 response containing the created report
     */
    @PostMapping
    public ResponseEntity<ListingReportResponse> report(
            @PathVariable Long listingId,
            @Valid @RequestBody ListingReportRequest request,
            @AuthenticationPrincipal DealerPrincipal principal
    ) {
        ListingReportResponse response = listingReportService.submit(
                listingId, principal.dealerId(), request.reason(), request.comment());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}
