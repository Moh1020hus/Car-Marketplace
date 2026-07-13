package com.souqsayarat.listing;

import com.souqsayarat.storage.ImageStorageService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class ListingImageService {

    private static final int MAX_IMAGES_PER_LISTING = 10;

    private final ListingImageRepository listingImageRepository;
    private final ListingRepository listingRepository;
    private final ImageStorageService imageStorageService;

    public ListingImageService(ListingImageRepository listingImageRepository,
                                ListingRepository listingRepository,
                                ImageStorageService imageStorageService) {
        this.listingImageRepository = listingImageRepository;
        this.listingRepository = listingRepository;
        this.imageStorageService = imageStorageService;
    }

    List<ListingImageResponse> list(Long listingId) {
        requireListing(listingId);
        return listingImageRepository.findAllByListingIdOrderBySortOrderAsc(listingId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    ListingImageResponse upload(Long listingId, Long dealerId, MultipartFile file) {
        Listing listing = requireOwnedListing(listingId, dealerId);

        long existingCount = listingImageRepository.countByListingId(listingId);
        if (existingCount >= MAX_IMAGES_PER_LISTING) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Maximum of %d images per listing reached".formatted(MAX_IMAGES_PER_LISTING));
        }

        String key = imageStorageService.upload("listings/%d".formatted(listingId), file);

        ListingImage image = new ListingImage();
        image.setListing(listing);
        image.setStorageKey(key);
        image.setSortOrder((int) existingCount);
        listingImageRepository.save(image);

        return toResponse(image);
    }

    @Transactional
    void delete(Long listingId, Long imageId, Long dealerId) {
        requireOwnedListing(listingId, dealerId);

        ListingImage image = listingImageRepository.findByIdAndListingId(imageId, listingId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Image not found"));

        listingImageRepository.delete(image);
        deleteFromStorageAfterCommit(List.of(image.getStorageKey()));
    }

    List<String> removeImageRecords(Long listingId) {
        List<ListingImage> images = listingImageRepository.findAllByListingIdOrderBySortOrderAsc(listingId);
        List<String> keys = images.stream().map(ListingImage::getStorageKey).toList();
        listingImageRepository.deleteAll(images);
        return keys;
    }

    void deleteFromStorageAfterCommit(List<String> keys) {
        if (keys.isEmpty()) {
            return;
        }
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            keys.forEach(imageStorageService::delete);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                keys.forEach(imageStorageService::delete);
            }
        });
    }

    Map<Long, String> coverImageUrls(List<Listing> listings) {
        List<Long> ids = listings.stream().map(Listing::getId).toList();
        if (ids.isEmpty()) {
            return Map.of();
        }
        Map<Long, String> result = new LinkedHashMap<>();
        for (ListingImage image : listingImageRepository.findAllByListingIdInOrderByListingIdAscSortOrderAsc(ids)) {
            result.putIfAbsent(image.getListing().getId(), imageStorageService.publicUrl(image.getStorageKey()));
        }
        return result;
    }

    private Listing requireListing(Long listingId) {
        return listingRepository.findById(listingId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Listing not found"));
    }

    private Listing requireOwnedListing(Long listingId, Long dealerId) {
        Listing listing = requireListing(listingId);
        if (!listing.getDealer().getId().equals(dealerId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not your listing");
        }
        return listing;
    }

    private ListingImageResponse toResponse(ListingImage image) {
        return new ListingImageResponse(image.getId(), imageStorageService.publicUrl(image.getStorageKey()), image.getSortOrder());
    }
}
