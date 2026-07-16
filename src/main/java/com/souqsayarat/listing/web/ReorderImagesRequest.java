package com.souqsayarat.listing.web;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record ReorderImagesRequest(
        @NotEmpty @Size(max = 10) List<@NotNull Long> imageIds
) {
}
