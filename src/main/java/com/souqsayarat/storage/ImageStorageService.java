package com.souqsayarat.storage;

import com.souqsayarat.listing.application.port.ImageStorage;
import com.souqsayarat.listing.application.port.ImageUpload;
import com.souqsayarat.shared.error.ApplicationException;
import com.souqsayarat.shared.error.ErrorType;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Set;
import java.util.UUID;

@Service
public class ImageStorageService implements ImageStorage {

    private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of("image/jpeg", "image/png", "image/webp");

    private final S3Client s3Client;
    private final StorageProperties properties;

    /**
     * Creates the S3-compatible image storage adapter.
     *
     * @param s3Client configured synchronous S3 client
     * @param properties storage bucket and public URL settings
     */
    public ImageStorageService(S3Client s3Client, StorageProperties properties) {
        this.s3Client = s3Client;
        this.properties = properties;
    }

    /**
     * Validates and uploads a supported image type under a generated storage key.
     *
     * @param keyPrefix logical storage prefix
     * @param image framework-neutral upload source
     * @return generated object key
     */
    @Override
    public String upload(String keyPrefix, ImageUpload image) {
        if (image.isEmpty()) {
            throw new ApplicationException(ErrorType.BAD_REQUEST, "File is empty");
        }
        String contentType = image.contentType();
        if (contentType == null || !ALLOWED_CONTENT_TYPES.contains(contentType)) {
            throw new ApplicationException(ErrorType.BAD_REQUEST,
                    "Unsupported image type; allowed: " + ALLOWED_CONTENT_TYPES);
        }

        String extension = switch (contentType) {
            case "image/jpeg" -> ".jpg";
            case "image/png" -> ".png";
            default -> ".webp";
        };
        String key = "%s/%s%s".formatted(keyPrefix, UUID.randomUUID(), extension);

        try (InputStream inputStream = image.openStream()) {
            s3Client.putObject(
                    PutObjectRequest.builder()
                            .bucket(properties.bucket())
                            .key(key)
                            .contentType(contentType)
                            .build(),
                    RequestBody.fromInputStream(inputStream, image.size()));
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to read uploaded file", e);
        }

        return key;
    }

    /**
     * Deletes an image object from the configured bucket.
     *
     * @param key object key to delete
     */
    @Override
    public void delete(String key) {
        s3Client.deleteObject(DeleteObjectRequest.builder().bucket(properties.bucket()).key(key).build());
    }

    /**
     * Builds the client-facing public URL for an object key.
     *
     * @param key object key
     * @return public image URL
     */
    @Override
    public String publicUrl(String key) {
        return properties.publicBaseUrl() + "/" + key;
    }
}
