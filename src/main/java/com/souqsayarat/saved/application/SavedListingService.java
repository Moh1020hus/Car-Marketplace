package com.souqsayarat.saved.application;

import com.souqsayarat.dealer.Dealer;
import com.souqsayarat.dealer.DealerRepository;
import com.souqsayarat.listing.Listing;
import com.souqsayarat.listing.ListingRepository;
import com.souqsayarat.saved.SavedListing;
import com.souqsayarat.saved.SavedListingRepository;
import com.souqsayarat.shared.error.ApplicationException;
import com.souqsayarat.shared.error.ErrorType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SavedListingService {

    private final SavedListingRepository savedListingRepository;
    private final ListingRepository listingRepository;
    private final DealerRepository dealerRepository;

    /**
     * Creates the saved-listing service with bookmark, listing, and dealer repositories.
     *
     * @param savedListingRepository repository for saved-listing relationships
     * @param listingRepository repository used to resolve listings
     * @param dealerRepository repository used to reference the saving dealer
     */
    public SavedListingService(SavedListingRepository savedListingRepository,
                                ListingRepository listingRepository,
                                DealerRepository dealerRepository) {
        this.savedListingRepository = savedListingRepository;
        this.listingRepository = listingRepository;
        this.dealerRepository = dealerRepository;
    }

    /**
     * Saves a listing for a dealer while treating repeated requests as idempotent.
     *
     * @param dealerId authenticated dealer identifier
     * @param listingId listing identifier
     */
    @Transactional
    public void save(Long dealerId, Long listingId) {
        if (savedListingRepository.findByDealerIdAndListingId(dealerId, listingId).isPresent()) {
            return;
        }

        Dealer dealer = dealerRepository.getReferenceById(dealerId);
        Listing listing = listingRepository.findById(listingId)
                .orElseThrow(() -> new ApplicationException(ErrorType.NOT_FOUND, "Listing not found"));

        SavedListing savedListing = new SavedListing();
        savedListing.setDealer(dealer);
        savedListing.setListing(listing);
        savedListingRepository.save(savedListing);
    }

    /**
     * Removes a saved-listing relationship when it exists.
     *
     * @param dealerId authenticated dealer identifier
     * @param listingId listing identifier
     */
    @Transactional
    public void unsave(Long dealerId, Long listingId) {
        savedListingRepository.findByDealerIdAndListingId(dealerId, listingId)
                .ifPresent(savedListingRepository::delete);
    }

    /**
     * Lists a dealer's saved listings in newest-saved order.
     *
     * @param dealerId authenticated dealer identifier
     * @param pageable pagination settings
     * @return page of saved listing responses
     */
    public Page<SavedListingResponse> list(Long dealerId, Pageable pageable) {
        return savedListingRepository.findAllByDealerIdOrderByCreatedAtDesc(dealerId, pageable)
                .map(SavedListingResponse::from);
    }
}
