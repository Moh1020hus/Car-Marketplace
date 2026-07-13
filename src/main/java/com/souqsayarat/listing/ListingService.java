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

@Service
public class ListingService {

    private final ListingRepository listingRepository;
    private final DealerRepository dealerRepository;

    public ListingService(ListingRepository listingRepository, DealerRepository dealerRepository) {
        this.listingRepository = listingRepository;
        this.dealerRepository = dealerRepository;
    }

    Page<ListingResponse> search(ListingSearchCriteria criteria, int page, int size) {
        Sort sort = Sort.by(Sort.Order.desc("boosted"), Sort.Order.desc("createdAt"));
        Page<Listing> results = listingRepository.findAll(
                ListingSpecifications.matches(criteria), PageRequest.of(page, size, sort));
        return results.map(ListingResponse::from);
    }

    ListingResponse get(Long id) {
        return ListingResponse.from(findActiveOrThrow(id));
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
    ListingResponse markSold(Long id, Long dealerId) {
        Listing listing = findActiveOrThrow(id);
        if (!listing.getDealer().getId().equals(dealerId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not your listing");
        }
        listing.setStatus(ListingStatus.SOLD);
        return ListingResponse.from(listing);
    }

    private Listing findActiveOrThrow(Long id) {
        return listingRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Listing not found"));
    }
}
