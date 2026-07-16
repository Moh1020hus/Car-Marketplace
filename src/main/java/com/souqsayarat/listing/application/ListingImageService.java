package com.souqsayarat.listing.application;

import com.souqsayarat.listing.Listing;
import com.souqsayarat.listing.ListingImage;
import com.souqsayarat.listing.ListingImageRepository;
import com.souqsayarat.listing.ListingRepository;
import com.souqsayarat.listing.application.port.ImageOptimizer;
import com.souqsayarat.listing.application.port.ImageStorage;
import com.souqsayarat.listing.application.port.ImageUpload;
import com.souqsayarat.shared.error.ApplicationException;
import com.souqsayarat.shared.error.ErrorType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class ListingImageService {

    private static final Logger LOGGER = LoggerFactory.getLogger(ListingImageService.class);
    private static final int MAX_IMAGES_PER_LISTING = 10;

    private final ListingImageRepository listingImageRepository;
    private final ListingRepository listingRepository;
    private final ImageOptimizer imageOptimizer;
    private final ImageStorage imageStorage;

    /**
     * Creates the listing image service with metadata persistence and storage ports.
     *
     * @param listingImageRepository repository for image metadata
     * @param listingRepository repository used to validate listing ownership
     * @param imageOptimizer outbound image resizing and compression abstraction
     * @param imageStorage outbound storage abstraction
     */
    public ListingImageService(ListingImageRepository listingImageRepository,
                                ListingRepository listingRepository,
                               ImageOptimizer imageOptimizer,
                               ImageStorage imageStorage) {
        this.listingImageRepository = listingImageRepository;
        this.listingRepository = listingRepository;
        this.imageOptimizer = imageOptimizer;
        this.imageStorage = imageStorage;
    }

    /**
     * Lists image metadata for an existing listing in display order.
     *
     * @param listingId listing identifier
     * @return ordered image responses
     */
    public List<ListingImageResponse> list(Long listingId) {
        requireListing(listingId);
        return listingImageRepository.findAllByListingIdOrderBySortOrderAsc(listingId).stream()
                .map(this::toResponse)
                .toList();
    }

    /**
     * Uploads an image for an owned listing and persists its storage key and sort order.
     *
     * @param listingId listing identifier
     * @param dealerId authenticated owner identifier
     * @param upload framework-neutral image content
     * @return persisted image response
     */
    @Transactional
    public ListingImageResponse upload(Long listingId, Long dealerId, ImageUpload upload) {
        Listing listing = requireOwnedListingForUpdate(listingId, dealerId);

        long existingCount = listingImageRepository.countByListingId(listingId);
        if (existingCount >= MAX_IMAGES_PER_LISTING) {
            throw new ApplicationException(ErrorType.BAD_REQUEST,
                    "Maximum of %d images per listing reached".formatted(MAX_IMAGES_PER_LISTING));
        }

        ImageUpload optimizedUpload = imageOptimizer.optimize(upload);
        String key = imageStorage.upload("listings/%d".formatted(listingId), optimizedUpload);
        deleteFromStorageAfterRollback(key);

        ListingImage image = new ListingImage();
        image.setListing(listing);
        image.setStorageKey(key);
        image.setSortOrder((int) existingCount);
        listingImageRepository.save(image);

        return toResponse(image);
    }

    /**
     * Removes an owned listing image and deletes the stored object after transaction commit.
     *
     * @param listingId listing identifier
     * @param imageId image metadata identifier
     * @param dealerId authenticated owner identifier
     */
    @Transactional
    public void delete(Long listingId, Long imageId, Long dealerId) {
        requireOwnedListing(listingId, dealerId);

        ListingImage image = listingImageRepository.findByIdAndListingId(imageId, listingId)
                .orElseThrow(() -> new ApplicationException(ErrorType.NOT_FOUND, "Image not found"));

        listingImageRepository.delete(image);
        deleteFromStorageAfterCommit(List.of(image.getStorageKey()));
    }

    /**
     * Rewrites the display order of an owned listing's images to the supplied id sequence.
     *
     * <p>The id list must contain every image of the listing exactly once; the listing row
     * is locked so reordering serializes with concurrent uploads and deletions.</p>
     *
     * @param listingId listing identifier
     * @param dealerId authenticated owner identifier
     * @param orderedImageIds image identifiers in the desired display order
     * @return image responses in the new order
     */
    @Transactional
    public List<ListingImageResponse> reorder(Long listingId, Long dealerId, List<Long> orderedImageIds) {
        requireOwnedListingForUpdate(listingId, dealerId);

        Map<Long, ListingImage> imagesById = listingImageRepository
                .findAllByListingIdOrderBySortOrderAsc(listingId).stream()
                .collect(Collectors.toMap(ListingImage::getId, Function.identity()));
        Set<Long> requestedIds = new HashSet<>(orderedImageIds);
        if (requestedIds.size() != orderedImageIds.size() || !requestedIds.equals(imagesById.keySet())) {
            throw new ApplicationException(ErrorType.BAD_REQUEST,
                    "Image ids must contain each image of the listing exactly once");
        }

        for (int position = 0; position < orderedImageIds.size(); position++) {
            imagesById.get(orderedImageIds.get(position)).setSortOrder(position);
        }
        return orderedImageIds.stream()
                .map(imagesById::get)
                .map(this::toResponse)
                .toList();
    }

    /**
     * Deletes all image metadata for a listing and returns storage keys for deferred cleanup.
     *
     * @param listingId listing identifier
     * @return storage keys that must be deleted
     */
    List<String> removeImageRecords(Long listingId) {
        List<ListingImage> images = listingImageRepository.findAllByListingIdOrderBySortOrderAsc(listingId);
        List<String> keys = images.stream().map(ListingImage::getStorageKey).toList();
        listingImageRepository.deleteAll(images);
        return keys;
    }

    /**
     * Deletes stored objects immediately when no transaction exists or after a successful commit otherwise.
     *
     * @param keys storage keys to delete
     */
    void deleteFromStorageAfterCommit(List<String> keys) {
        if (keys.isEmpty()) {
            return;
        }
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            keys.forEach(this::safeDelete);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            /**
             * Deletes deferred storage objects only after database changes commit successfully.
             */
            @Override
            public void afterCommit() {
                keys.forEach(ListingImageService.this::safeDelete);
            }
        });
    }

    /**
     * Registers compensating object deletion when image metadata cannot commit.
     *
     * @param key newly uploaded storage object key
     */
    private void deleteFromStorageAfterRollback(String key) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            /**
             * Removes the uploaded object unless its metadata transaction committed successfully.
             *
             * @param status transaction completion status
             */
            @Override
            public void afterCompletion(int status) {
                if (status != TransactionSynchronization.STATUS_COMMITTED) {
                    safeDelete(key);
                }
            }
        });
    }

    /**
     * Deletes an object without allowing cleanup failures to corrupt an already completed transaction.
     *
     * @param key storage object key
     */
    private void safeDelete(String key) {
        try {
            imageStorage.delete(key);
        } catch (RuntimeException exception) {
            LOGGER.warn("Could not delete image object '{}'; manual cleanup may be required", key, exception);
        }
    }

    /**
     * Resolves the first ordered image URL for each supplied listing.
     *
     * @param listings listings requiring cover images
     * @return listing identifier to public cover URL mapping
     */
    Map<Long, String> coverImageUrls(List<Listing> listings) {
        List<Long> ids = listings.stream().map(Listing::getId).toList();
        if (ids.isEmpty()) {
            return Map.of();
        }
        Map<Long, String> result = new LinkedHashMap<>();
        for (ListingImage image : listingImageRepository.findAllByListingIdInOrderByListingIdAscSortOrderAsc(ids)) {
            result.putIfAbsent(image.getListing().getId(), imageStorage.publicUrl(image.getStorageKey()));
        }
        return result;
    }

    /**
     * Resolves a listing or raises the shared not-found error.
     *
     * @param listingId listing identifier
     * @return persisted listing
     */
    private Listing requireListing(Long listingId) {
        return listingRepository.findById(listingId)
                .orElseThrow(() -> new ApplicationException(ErrorType.NOT_FOUND, "Listing not found"));
    }

    /**
     * Resolves a listing and verifies ownership before image mutation.
     *
     * @param listingId listing identifier
     * @param dealerId expected owner identifier
     * @return owned listing
     */
    private Listing requireOwnedListing(Long listingId, Long dealerId) {
        Listing listing = requireListing(listingId);
        if (!listing.getDealer().getId().equals(dealerId)) {
            throw new ApplicationException(ErrorType.FORBIDDEN, "Not your listing");
        }
        return listing;
    }

    /**
     * Locks a listing and verifies ownership before enforcing its image quota.
     *
     * @param listingId listing identifier
     * @param dealerId expected owner identifier
     * @return locked owned listing
     */
    private Listing requireOwnedListingForUpdate(Long listingId, Long dealerId) {
        Listing listing = listingRepository.findByIdForUpdate(listingId)
                .orElseThrow(() -> new ApplicationException(ErrorType.NOT_FOUND, "Listing not found"));
        if (!listing.getDealer().getId().equals(dealerId)) {
            throw new ApplicationException(ErrorType.FORBIDDEN, "Not your listing");
        }
        return listing;
    }

    /**
     * Maps image metadata to its public response including the externally reachable URL.
     *
     * @param image image metadata entity
     * @return image response
     */
    private ListingImageResponse toResponse(ListingImage image) {
        return new ListingImageResponse(image.getId(), imageStorage.publicUrl(image.getStorageKey()), image.getSortOrder());
    }
}
