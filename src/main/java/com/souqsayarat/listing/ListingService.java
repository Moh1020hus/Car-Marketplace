package com.souqsayarat.listing;

import com.souqsayarat.dealer.Dealer;
import com.souqsayarat.dealer.DealerRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

@Service
public class ListingService {

    private static final Duration BOOST_DURATION = Duration.ofDays(7);

    private final ListingRepository listingRepository;
    private final DealerRepository dealerRepository;
    private final ListingImageService listingImageService;

    public ListingService(ListingRepository listingRepository, DealerRepository dealerRepository,
                           ListingImageService listingImageService) {
        this.listingRepository = listingRepository;
        this.dealerRepository = dealerRepository;
        this.listingImageService = listingImageService;
    }

    Page<ListingResponse> search(ListingSearchCriteria criteria, int page, int size) {
        Sort sort = Sort.by(Sort.Order.desc("boosted"), Sort.Order.desc("createdAt"));
        Page<Listing> results = listingRepository.findAll(
                ListingSpecifications.matches(criteria), PageRequest.of(page, size, sort));
        Map<Long, String> coverImageUrls = listingImageService.coverImageUrls(results.getContent());
        return results.map(listing -> ListingResponse.from(listing, coverImageUrls.get(listing.getId())));
    }

    ListingResponse get(Long id) {
        Listing listing = findActiveOrThrow(id);
        Map<Long, String> coverImageUrls = listingImageService.coverImageUrls(List.of(listing));
        return ListingResponse.from(listing, coverImageUrls.get(listing.getId()));
    }

    @Transactional
    ListingResponse create(ListingRequest request, Long dealerId) {
        Dealer dealer = dealerRepository.findById(dealerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Dealer not found"));

        long activeCount = listingRepository.countByDealerIdAndStatus(dealer.getId(), ListingStatus.ACTIVE);
        if (activeCount >= dealer.getSubscriptionTier().maxActiveListings()) {
            throw new ResponseStatusException(HttpStatus.PAYMENT_REQUIRED,
                    "Active listing limit reached for %s tier (%d). Upgrade subscription to add more."
                            .formatted(dealer.getSubscriptionTier(), dealer.getSubscriptionTier().maxActiveListings()));
        }

        Listing listing = new Listing();
        listing.setDealer(dealer);
        listing.setMake(request.make());
        listing.setModel(request.model());
        listing.setYear(request.year());
        listing.setPriceUsd(request.priceUsd());
        listing.setMileageKm(request.mileageKm());
        listing.setCity(request.city());
        listing.setDescription(request.description());

        return ListingResponse.from(listingRepository.save(listing));
    }

    @Transactional
    ListingResponse update(Long id, ListingRequest request, Long dealerId) {
        Listing listing = findActiveOrThrow(id);
        if (!listing.getDealer().getId().equals(dealerId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not your listing");
        }
        if (listing.getStatus() != ListingStatus.ACTIVE) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Cannot edit a listing with status %s".formatted(listing.getStatus()));
        }

        listing.setMake(request.make());
        listing.setModel(request.model());
        listing.setYear(request.year());
        listing.setPriceUsd(request.priceUsd());
        listing.setMileageKm(request.mileageKm());
        listing.setCity(request.city());
        listing.setDescription(request.description());

        return ListingResponse.from(listing);
    }

    @Transactional
    ListingResponse markSold(Long id, Long dealerId) {
        Listing listing = findActiveOrThrow(id);
        if (!listing.getDealer().getId().equals(dealerId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not your listing");
        }
        listing.setStatus(ListingStatus.SOLD);
        return ListingResponse.from(listing);
    }

    @Transactional
    ListingResponse boost(Long id, Long dealerId) {
        Listing listing = findActiveOrThrow(id);
        if (!listing.getDealer().getId().equals(dealerId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not your listing");
        }
        if (listing.getStatus() != ListingStatus.ACTIVE) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Cannot boost a listing with status %s".formatted(listing.getStatus()));
        }

        listing.setBoosted(true);
        listing.setBoostedUntil(Instant.now().plus(BOOST_DURATION));

        return ListingResponse.from(listing);
    }

    @Transactional
    void delete(Long id, Long dealerId) {
        Listing listing = findActiveOrThrow(id);
        if (!listing.getDealer().getId().equals(dealerId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not your listing");
        }

        List<String> imageKeys = listingImageService.removeImageRecords(id);
        listingRepository.delete(listing);
        listingImageService.deleteFromStorageAfterCommit(imageKeys);
    }

    private Listing findActiveOrThrow(Long id) {
        return listingRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Listing not found"));
    }
}
