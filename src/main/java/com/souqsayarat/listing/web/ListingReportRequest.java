package com.souqsayarat.listing.web;

import com.souqsayarat.listing.ReportReason;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ListingReportRequest(
        @NotNull ReportReason reason,
        @Size(max = 500) String comment
) {
}
