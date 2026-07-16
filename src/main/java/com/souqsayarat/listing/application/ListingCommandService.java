package com.souqsayarat.listing.application;

import com.souqsayarat.dealer.Dealer;
import com.souqsayarat.dealer.DealerRepository;
import com.souqsayarat.dealer.SubscriptionTier;
import com.souqsayarat.dealer.application.SubscriptionService;
import com.souqsayarat.listing.Listing;
import com.souqsayarat.listing.ListingRepository;
import com.souqsayarat.listing.ListingStatus;
import com.souqsayarat.shared.error.ApplicationException;
import com.souqsayarat.shared.error.ErrorType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

@Service
public class ListingCommandService {

    private static final Duration BOOST_DURATION = Duration.ofDays(7);

    private final ListingRepository listingRepository;
    private final DealerRepository dealerRepository;
    private final ListingImageService listingImageService;
    private final SubscriptionService subscriptionService;
    private final BoostPolicy boostPolicy;

    /**
     * Creates the listing write service with ownership, persistence, image-cleanup,
     * entitlement, and boost-policy dependencies.
     *
     * @param listingRepository repository used to persist listing state
     * @param dealerRepository repository used to resolve listing owners
     * @param listingImageService service used to remove listing images safely
     * @param subscriptionService entitlement authority for listing quotas
     * @param boostPolicy domain rules deciding whether a boost is allowed
     */
    public ListingCommandService(ListingRepository listingRepository, DealerRepository dealerRepository,
                                 ListingImageService listingImageService,
                                 SubscriptionService subscriptionService,
                                 BoostPolicy boostPolicy) {
        this.listingRepository = listingRepository;
        this.dealerRepository = dealerRepository;
        this.listingImageService = listingImageService;
        this.subscriptionService = subscriptionService;
        this.boostPolicy = boostPolicy;
    }

    /**
     * Creates a listing after enforcing profile completeness and subscription limits.
     *
     * @param command validated listing values
     * @param dealerId authenticated owner identifier
     * @return created listing response
     */
    @Transactional
    public ListingResponse create(ListingCommand command, Long dealerId) {
        Dealer dealer = dealerRepository.findByIdForUpdate(dealerId)
                .orElseThrow(() -> new ApplicationException(ErrorType.NOT_FOUND, "Dealer not found"));
        if (dealer.getPhone() == null || dealer.getPhone().isBlank()
                || dealer.getCity() == null || dealer.getCity().isBlank()) {
            throw new ApplicationException(ErrorType.BAD_REQUEST,
                    "Complete your dealer profile before posting a listing");
        }

        SubscriptionTier effectiveTier = subscriptionService.effectiveTier(dealer);
        long activeCount = listingRepository.countByDealerIdAndStatus(dealer.getId(), ListingStatus.ACTIVE);
        if (activeCount >= effectiveTier.maxActiveListings()) {
            throw new ApplicationException(ErrorType.PAYMENT_REQUIRED,
                    "Active listing limit reached for %s tier (%d). Upgrade subscription to add more."
                            .formatted(effectiveTier, effectiveTier.maxActiveListings()));
        }

        Listing listing = new Listing();
        listing.setDealer(dealer);
        applyChanges(listing, command);
        return ListingResponse.from(listingRepository.save(listing));
    }

    /**
     * Updates an active listing owned by the authenticated dealer.
     *
     * @param id listing identifier
     * @param command replacement listing values
     * @param dealerId authenticated owner identifier
     * @return updated listing response
     */
    @Transactional
    public ListingResponse update(Long id, ListingCommand command, Long dealerId) {
        Listing listing = requireOwnedListing(id, dealerId);
        requireActive(listing, "edit");
        applyChanges(listing, command);
        return ListingResponse.from(listing);
    }

    /**
     * Marks an owned listing as sold.
     *
     * @param id listing identifier
     * @param dealerId authenticated owner identifier
     * @return sold listing response
     */
    @Transactional
    public ListingResponse markSold(Long id, Long dealerId) {
        Listing listing = requireOwnedListing(id, dealerId);
        requireNotRemoved(listing, "mark sold");
        listing.setStatus(ListingStatus.SOLD);
        return ListingResponse.from(listing);
    }

    /**
     * Boosts an active owned listing for the configured seven-day duration, consuming
     * one boost credit under a pessimistic dealer-row lock.
     *
     * @param id listing identifier
     * @param dealerId authenticated owner identifier
     * @return boosted listing response
     */
    @Transactional
    public ListingResponse boost(Long id, Long dealerId) {
        Listing listing = requireOwnedListing(id, dealerId);
        Dealer dealer = dealerRepository.findByIdForUpdate(dealerId)
                .orElseThrow(() -> new ApplicationException(ErrorType.NOT_FOUND, "Dealer not found"));
        boostPolicy.ensureBoostable(dealer, listing);
        dealer.setBoostCredits(dealer.getBoostCredits() - 1);
        listing.setBoosted(true);
        listing.setBoostedUntil(Instant.now().plus(BOOST_DURATION));
        return ListingResponse.from(listing);
    }

    /**
     * Deletes an owned listing, removes image records transactionally, and deletes stored files after commit.
     *
     * @param id listing identifier
     * @param dealerId authenticated owner identifier
     */
    @Transactional
    public void delete(Long id, Long dealerId) {
        Listing listing = requireOwnedListing(id, dealerId);
        List<String> imageKeys = listingImageService.removeImageRecords(id);
        listingRepository.delete(listing);
        listingImageService.deleteFromStorageAfterCommit(imageKeys);
    }

    /**
     * Deletes every listing of a dealer with image records and deferred storage cleanup.
     *
     * <p>Used by account deletion; database cascades then remove dependent rows such as
     * saved listings and conversations about the deleted listings.</p>
     *
     * @param dealerId owner dealer identifier
     */
    @Transactional
    public void deleteAllForDealer(Long dealerId) {
        for (Listing listing : listingRepository.findAllByDealerId(dealerId)) {
            List<String> imageKeys = listingImageService.removeImageRecords(listing.getId());
            listingRepository.delete(listing);
            listingImageService.deleteFromStorageAfterCommit(imageKeys);
        }
    }

    /**
     * Soft-removes a listing from the marketplace while retaining it for moderation history.
     *
     * @param listingId listing to remove
     */
    @Transactional
    public void removeByAdmin(Long listingId) {
        Listing listing = listingRepository.findById(listingId)
                .orElseThrow(() -> new ApplicationException(ErrorType.NOT_FOUND, "Listing not found"));
        listing.setStatus(ListingStatus.REMOVED);
        listing.setBoosted(false);
        listing.setBoostedUntil(null);
    }

    /**
     * Resolves a listing and verifies that it belongs to the authenticated dealer.
     *
     * @param id listing identifier
     * @param dealerId expected owner identifier
     * @return owned listing
     */
    private Listing requireOwnedListing(Long id, Long dealerId) {
        Listing listing = listingRepository.findById(id)
                .orElseThrow(() -> new ApplicationException(ErrorType.NOT_FOUND, "Listing not found"));
        if (!listing.getDealer().getId().equals(dealerId)) {
            throw new ApplicationException(ErrorType.FORBIDDEN, "Not your listing");
        }
        return listing;
    }

    /**
     * Prevents operations that are only valid for active listings.
     *
     * @param listing listing being changed
     * @param operation operation name included in conflict messages
     */
    private void requireActive(Listing listing, String operation) {
        if (listing.getStatus() != ListingStatus.ACTIVE) {
            throw new ApplicationException(ErrorType.CONFLICT,
                    "Cannot %s a listing with status %s".formatted(operation, listing.getStatus()));
        }
    }

    /**
     * Prevents an owner from changing a listing after an administrator removes it.
     *
     * @param listing moderated listing
     * @param operation attempted owner operation
     */
    private void requireNotRemoved(Listing listing, String operation) {
        if (listing.getStatus() == ListingStatus.REMOVED) {
            throw new ApplicationException(ErrorType.CONFLICT,
                    "Cannot %s a removed listing".formatted(operation));
        }
    }

    /**
     * Copies editable command values onto a listing entity.
     *
     * @param listing listing entity to mutate
     * @param command validated source values
     */
    private void applyChanges(Listing listing, ListingCommand command) {
        listing.setMake(command.make());
        listing.setModel(command.model());
        listing.setYear(command.year());
        listing.setPriceUsd(command.priceUsd());
        listing.setMileageKm(command.mileageKm());
        listing.setCity(command.city());
        listing.setDescription(command.description());
        listing.setCondition(command.condition());
        listing.setFuelType(command.fuelType());
        listing.setTransmission(command.transmission());
        listing.setBodyType(command.bodyType());
    }
}
