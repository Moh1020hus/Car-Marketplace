package com.souqsayarat.admin.web;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record GrantBoostCreditsRequest(
        @NotNull @Positive @Max(1000) Integer credits
) {
}
