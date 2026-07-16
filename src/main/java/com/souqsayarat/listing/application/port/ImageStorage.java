package com.souqsayarat.listing.application.port;

public interface ImageStorage {

    /**
     * Stores an uploaded image beneath a logical key prefix.
     *
     * @param prefix storage key prefix
     * @param image framework-neutral image upload
     * @return generated storage key
     */
    String upload(String prefix, ImageUpload image);

    /**
     * Deletes a stored image by key.
     *
     * @param key storage key to remove
     */
    void delete(String key);

    /**
     * Resolves the public client-facing URL for a storage key.
     *
     * @param key storage key
     * @return public image URL
     */
    String publicUrl(String key);
}
