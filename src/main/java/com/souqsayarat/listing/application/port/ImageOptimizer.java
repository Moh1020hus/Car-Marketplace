package com.souqsayarat.listing.application.port;

public interface ImageOptimizer {

    /**
     * Validates, resizes, and compresses an uploaded image before object storage receives it.
     *
     * @param image original framework-neutral image upload
     * @return optimized framework-neutral image upload
     */
    ImageUpload optimize(ImageUpload image);
}
