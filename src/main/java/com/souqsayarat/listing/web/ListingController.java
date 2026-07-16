package com.souqsayarat.listing.web;

import com.souqsayarat.auth.security.DealerPrincipal;
import com.souqsayarat.listing.BodyType;
import com.souqsayarat.listing.Condition;
import com.souqsayarat.listing.FuelType;
import com.souqsayarat.listing.Transmission;
import com.souqsayarat.listing.application.ListingResponse;
import com.souqsayarat.listing.application.ListingSearchCriteria;
import com.souqsayarat.listing.application.ListingCommandService;
import com.souqsayarat.listing.application.ListingQueryService;
import com.souqsayarat.shared.web.PageResponse;
import com.souqsayarat.shared.web.PaginationRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/listings")
public class ListingController {

    private final ListingQueryService listingQueryService;
    private final ListingCommandService listingCommandService;

    /**
     * Creates the listing HTTP adapter with separate read and write use-case services.
     *
     * @param listingQueryService listing read service
     * @param listingCommandService listing write service
     */
    public ListingController(ListingQueryService listingQueryService, ListingCommandService listingCommandService) {
        this.listingQueryService = listingQueryService;
        this.listingCommandService = listingCommandService;
    }

    /**
     * Searches active listings and records meaningful criteria for authenticated users.
     *
     * @param principal optional authenticated dealer
     * @param make optional make filter
     * @param model optional model filter
     * @param city optional city filter
     * @param minPrice optional minimum price
     * @param maxPrice optional maximum price
     * @param minYear optional minimum model year
     * @param maxYear optional maximum model year
     * @param minMileage optional minimum mileage
     * @param maxMileage optional maximum mileage
     * @param condition optional vehicle condition
     * @param fuelType optional fuel type
     * @param transmission optional transmission type
     * @param bodyType optional body type
     * @param page zero-based page index
     * @param size requested page size, capped at 100
     * @return matching listing page
     */
    @GetMapping
    public PageResponse<ListingResponse> search(
            @AuthenticationPrincipal DealerPrincipal principal,
            @RequestParam(required = false) String make,
            @RequestParam(required = false) String model,
            @RequestParam(required = false) String city,
            @RequestParam(required = false) Double minPrice,
            @RequestParam(required = false) Double maxPrice,
            @RequestParam(required = false) Integer minYear,
            @RequestParam(required = false) Integer maxYear,
            @RequestParam(required = false) Integer minMileage,
            @RequestParam(required = false) Integer maxMileage,
            @RequestParam(required = false) Condition condition,
            @RequestParam(required = false) FuelType fuelType,
            @RequestParam(required = false) Transmission transmission,
            @RequestParam(required = false) BodyType bodyType,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        PaginationRequest pagination = PaginationRequest.of(page, size);
        ListingSearchCriteria criteria = new ListingSearchCriteria(
                make, model, city, minPrice, maxPrice, minYear, maxYear,
                minMileage, maxMileage, condition, fuelType, transmission, bodyType);
        if (principal != null) {
            listingQueryService.recordSearch(principal.dealerId(), criteria);
        }
        return PageResponse.from(
                listingQueryService.search(criteria, pagination.page(), pagination.size()));
    }

    /**
     * Returns personalized recommendations for the authenticated dealer.
     *
     * @param principal authenticated dealer
     * @param page zero-based page index
     * @param size requested page size, capped at 100
     * @return recommended listing page
     */
    @GetMapping("/recommended")
    public PageResponse<ListingResponse> recommended(
            @AuthenticationPrincipal DealerPrincipal principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        PaginationRequest pagination = PaginationRequest.of(page, size);
        return PageResponse.from(
                listingQueryService.recommended(principal.dealerId(), pagination.page(), pagination.size()));
    }

    /**
     * Returns listings owned by the authenticated dealer.
     *
     * @param principal authenticated dealer
     * @param page zero-based page index
     * @param size requested page size, capped at 100
     * @return owned listing page
     */
    @GetMapping("/mine")
    public PageResponse<ListingResponse> mine(
            @AuthenticationPrincipal DealerPrincipal principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        PaginationRequest pagination = PaginationRequest.of(page, size);
        return PageResponse.from(
                listingQueryService.mine(principal.dealerId(), pagination.page(), pagination.size()));
    }

    /**
     * Returns a listing by identifier.
     *
     * @param id listing identifier
     * @return listing response
     */
    @GetMapping("/{id}")
    public ListingResponse get(@PathVariable Long id) {
        return listingQueryService.get(id);
    }

    /**
     * Creates a listing for the authenticated dealer.
     *
     * @param request validated listing payload
     * @param principal authenticated dealer
     * @return HTTP 201 response containing the created listing
     */
    @PostMapping
    public ResponseEntity<ListingResponse> create(
            @Valid @RequestBody ListingRequest request, @AuthenticationPrincipal DealerPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(listingCommandService.create(request.toCommand(), principal.dealerId()));
    }

    /**
     * Replaces editable values on an owned active listing.
     *
     * @param id listing identifier
     * @param request validated replacement values
     * @param principal authenticated dealer
     * @return updated listing response
     */
    @PutMapping("/{id}")
    public ListingResponse update(
            @PathVariable Long id, @Valid @RequestBody ListingRequest request, @AuthenticationPrincipal DealerPrincipal principal) {
        return listingCommandService.update(id, request.toCommand(), principal.dealerId());
    }

    /**
     * Marks an owned listing as sold.
     *
     * @param id listing identifier
     * @param principal authenticated dealer
     * @return sold listing response
     */
    @PostMapping("/{id}/mark-sold")
    public ListingResponse markSold(@PathVariable Long id, @AuthenticationPrincipal DealerPrincipal principal) {
        return listingCommandService.markSold(id, principal.dealerId());
    }

    /**
     * Boosts an owned active listing.
     *
     * @param id listing identifier
     * @param principal authenticated dealer
     * @return boosted listing response
     */
    @PostMapping("/{id}/boost")
    public ListingResponse boost(@PathVariable Long id, @AuthenticationPrincipal DealerPrincipal principal) {
        return listingCommandService.boost(id, principal.dealerId());
    }

    /**
     * Deletes an owned listing and its images.
     *
     * @param id listing identifier
     * @param principal authenticated dealer
     * @return empty HTTP 204 response
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id, @AuthenticationPrincipal DealerPrincipal principal) {
        listingCommandService.delete(id, principal.dealerId());
        return ResponseEntity.noContent().build();
    }
}
