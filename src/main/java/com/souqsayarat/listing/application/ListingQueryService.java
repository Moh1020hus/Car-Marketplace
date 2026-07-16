package com.souqsayarat.listing.application;

import com.souqsayarat.dealer.Dealer;
import com.souqsayarat.dealer.DealerRepository;
import com.souqsayarat.listing.Listing;
import com.souqsayarat.listing.ListingRepository;
import com.souqsayarat.listing.ListingStatus;
import com.souqsayarat.listing.SearchHistory;
import com.souqsayarat.listing.SearchHistoryRepository;
import com.souqsayarat.shared.error.ApplicationException;
import com.souqsayarat.shared.error.ErrorType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class ListingQueryService {

    private final ListingRepository listingRepository;
    private final DealerRepository dealerRepository;
    private final ListingImageService listingImageService;
    private final SearchHistoryRepository searchHistoryRepository;

    /**
     * Creates the listing read service with listing, dealer, image, and search-history dependencies.
     *
     * @param listingRepository repository used to query listings
     * @param dealerRepository repository used to resolve recommendation context
     * @param listingImageService service used to attach cover image URLs
     * @param searchHistoryRepository repository used to persist and read search signals
     */
    public ListingQueryService(ListingRepository listingRepository, DealerRepository dealerRepository,
                               ListingImageService listingImageService,
                               SearchHistoryRepository searchHistoryRepository) {
        this.listingRepository = listingRepository;
        this.dealerRepository = dealerRepository;
        this.listingImageService = listingImageService;
        this.searchHistoryRepository = searchHistoryRepository;
    }

    /**
     * Searches active listings with dynamic filters and boost-first ordering.
     *
     * @param criteria optional listing filters
     * @param page zero-based page index
     * @param size requested page size
     * @return page of matching listing responses
     */
    public Page<ListingResponse> search(ListingSearchCriteria criteria, int page, int size) {
        Sort sort = Sort.by(Sort.Order.desc("boosted"), Sort.Order.desc("createdAt"));
        Page<Listing> results = listingRepository.findAll(
                ListingSpecifications.matches(criteria), PageRequest.of(page, size, sort));
        Map<Long, String> coverImageUrls = listingImageService.coverImageUrls(results.getContent());
        return results.map(listing -> ListingResponse.from(listing, coverImageUrls.get(listing.getId())));
    }

    /**
     * Persists meaningful city, make, or price search signals for future recommendations.
     *
     * @param dealerId authenticated dealer identifier
     * @param criteria search criteria to record
     */
    @Transactional
    public void recordSearch(Long dealerId, ListingSearchCriteria criteria) {
        boolean hasSignal = (criteria.city() != null && !criteria.city().isBlank())
                || criteria.minPrice() != null || criteria.maxPrice() != null
                || (criteria.make() != null && !criteria.make().isBlank());
        if (!hasSignal) {
            return;
        }

        SearchHistory entry = new SearchHistory();
        entry.setDealer(dealerRepository.getReferenceById(dealerId));
        entry.setCity(truncateToColumn(criteria.city()));
        entry.setMake(truncateToColumn(criteria.make()));
        entry.setMinPrice(criteria.minPrice() == null ? null : BigDecimal.valueOf(criteria.minPrice()));
        entry.setMaxPrice(criteria.maxPrice() == null ? null : BigDecimal.valueOf(criteria.maxPrice()));
        searchHistoryRepository.save(entry);
    }

    /**
     * Bounds a recorded search signal to its VARCHAR(100) column so an oversized
     * filter value cannot fail the surrounding search request.
     *
     * @param value optional search signal value
     * @return value trimmed to the column limit
     */
    private String truncateToColumn(String value) {
        return value != null && value.length() > 100 ? value.substring(0, 100) : value;
    }

    /**
     * Ranks active listings using recent searched cities, dealer city, and observed price range.
     *
     * @param dealerId dealer receiving recommendations
     * @param page zero-based page index
     * @param size requested page size
     * @return personalized page of listing responses
     */
    public Page<ListingResponse> recommended(Long dealerId, int page, int size) {
        Dealer dealer = dealerRepository.findById(dealerId)
                .orElseThrow(() -> new ApplicationException(ErrorType.NOT_FOUND, "Dealer not found"));
        List<SearchHistory> history = searchHistoryRepository.findTop20ByDealerIdOrderByCreatedAtDesc(dealerId);

        Set<String> preferredCities = history.stream()
                .map(SearchHistory::getCity)
                .filter(city -> city != null && !city.isBlank())
                .map(String::toLowerCase)
                .collect(Collectors.toSet());
        if (dealer.getCity() != null && !dealer.getCity().isBlank()) {
            preferredCities.add(dealer.getCity().toLowerCase());
        }

        Set<String> preferredMakes = history.stream()
                .map(SearchHistory::getMake)
                .filter(make -> make != null && !make.isBlank())
                .map(String::toLowerCase)
                .collect(Collectors.toSet());

        BigDecimal minPrice = history.stream()
                .map(SearchHistory::getMinPrice).filter(java.util.Objects::nonNull)
                .min(BigDecimal::compareTo).orElse(null);
        BigDecimal maxPrice = history.stream()
                .map(SearchHistory::getMaxPrice).filter(java.util.Objects::nonNull)
                .max(BigDecimal::compareTo).orElse(null);
        if (minPrice == null || maxPrice == null) {
            minPrice = null;
            maxPrice = null;
        }

        Page<Listing> results = listingRepository.findAll(
                ListingSpecifications.recommended(preferredCities, preferredMakes, minPrice, maxPrice),
                PageRequest.of(page, size));
        Map<Long, String> coverImageUrls = listingImageService.coverImageUrls(results.getContent());
        return results.map(listing -> ListingResponse.from(listing, coverImageUrls.get(listing.getId())));
    }

    /**
     * Lists all listings owned by a dealer with boosted and newest entries first.
     *
     * @param dealerId owner dealer identifier
     * @param page zero-based page index
     * @param size requested page size
     * @return page of the dealer's listings
     */
    public Page<ListingResponse> mine(Long dealerId, int page, int size) {
        Page<Listing> results = listingRepository.findByDealerIdOrderByBoostedDescCreatedAtDesc(
                dealerId, PageRequest.of(page, size));
        Map<Long, String> coverImageUrls = listingImageService.coverImageUrls(results.getContent());
        return results.map(listing -> ListingResponse.from(listing, coverImageUrls.get(listing.getId())));
    }

    /**
     * Retrieves one listing and attaches its cover image URL when available.
     *
     * @param id listing identifier
     * @return listing response
     */
    public ListingResponse get(Long id) {
        Listing listing = findListing(id);
        Map<Long, String> coverImageUrls = listingImageService.coverImageUrls(List.of(listing));
        return ListingResponse.from(listing, coverImageUrls.get(listing.getId()));
    }

    /**
     * Resolves a listing or raises the shared not-found application error.
     *
     * @param id listing identifier
     * @return persisted listing
     */
    private Listing findListing(Long id) {
        Listing listing = listingRepository.findById(id)
                .orElseThrow(() -> new ApplicationException(ErrorType.NOT_FOUND, "Listing not found"));
        if (listing.getStatus() == ListingStatus.REMOVED) {
            throw new ApplicationException(ErrorType.NOT_FOUND, "Listing not found");
        }
        return listing;
    }
}
