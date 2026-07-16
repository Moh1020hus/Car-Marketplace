package com.souqsayarat.listing.infrastructure.image;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "images.optimization")
public record ImageOptimizationProperties(
        boolean enabled,
        int maxWidth,
        int maxHeight,
        float jpegQuality,
        long maxPixels
) {

    /**
     * Validates image-processing limits during application configuration binding.
     */
    public ImageOptimizationProperties {
        if (maxWidth <= 0 || maxHeight <= 0) {
            throw new IllegalArgumentException("Image dimensions must be positive");
        }
        if (jpegQuality <= 0 || jpegQuality > 1) {
            throw new IllegalArgumentException("JPEG quality must be greater than 0 and at most 1");
        }
        if (maxPixels <= 0) {
            throw new IllegalArgumentException("Maximum image pixels must be positive");
        }
    }
}
