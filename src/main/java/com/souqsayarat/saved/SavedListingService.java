package com.souqsayarat.saved;

import com.souqsayarat.dealer.Dealer;
import com.souqsayarat.dealer.DealerRepository;
import com.souqsayarat.listing.Listing;
import com.souqsayarat.listing.ListingRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class SavedListingService {

    private final SavedListingRepository savedListingRepository;
    private final ListingRepository listingRepository;
    private final DealerRepository dealerRepository;

    public SavedListingService(SavedListingRepository savedListingRepository,
                                ListingRepository listingRepository,
                                DealerRepository dealerRepository) {
        this.savedListingRepository = savedListingRepository;
        this.listingRepository = listingRepository;
        this.dealerRepository = dealerRepository;
    }

    @Transactional
    void save(Long dealerId, Long listingId) {
        if (savedListingRepository.findByDealerIdAndListingId(dealerId, listingId).isPresent()) {
            return;
        }

        Dealer dealer = dealerRepository.getReferenceById(dealerId);
        Listing listing = listingRepository.findById(listingId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Listing not found"));

        SavedListing savedListing = new SavedListing();
        savedListing.setDealer(dealer);
        savedListing.setListing(listing);
        savedListingRepository.save(savedListing);
    }

    @Transactional
    void unsave(Long dealerId, Long listingId) {
        savedListingRepository.findByDealerIdAndListingId(dealerId, listingId)
                .ifPresent(savedListingRepository::delete);
    }

    Page<SavedListingResponse> list(Long dealerId, Pageable pageable) {
        return savedListingRepository.findAllByDealerIdOrderByCreatedAtDesc(dealerId, pageable)
                .map(SavedListingResponse::from);
    }
}
