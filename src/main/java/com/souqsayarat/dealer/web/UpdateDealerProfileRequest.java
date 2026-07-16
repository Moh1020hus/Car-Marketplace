package com.souqsayarat.dealer.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateDealerProfileRequest(
        @NotBlank @Size(max = 30) String phone,
        @NotBlank @Size(max = 100) String city
) {
}
