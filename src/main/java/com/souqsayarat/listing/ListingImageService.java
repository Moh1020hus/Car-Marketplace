package com.souqsayarat.listing;

import com.souqsayarat.storage.ImageStorageService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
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

        imageStorageService.delete(image.getStorageKey());
        listingImageRepository.delete(image);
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
