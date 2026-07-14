package com.souqsayarat.listing;

import com.souqsayarat.auth.DealerPrincipal;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/listings")
public class ListingController {

    private final ListingService listingService;

    public ListingController(ListingService listingService) {
        this.listingService = listingService;
    }

    @GetMapping
    public Page<ListingResponse> search(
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
        ListingSearchCriteria criteria = new ListingSearchCriteria(
                make, model, city, minPrice, maxPrice, minYear, maxYear,
                minMileage, maxMileage, condition, fuelType, transmission, bodyType);
        if (principal != null) {
            listingService.recordSearch(principal.dealerId(), criteria);
        }
        return listingService.search(criteria, page, Math.min(size, 100));
    }

    @GetMapping("/recommended")
    public Page<ListingResponse> recommended(
            @AuthenticationPrincipal DealerPrincipal principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return listingService.recommended(principal.dealerId(), page, Math.min(size, 100));
    }

    @GetMapping("/mine")
    public Page<ListingResponse> mine(
            @AuthenticationPrincipal DealerPrincipal principal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        return listingService.mine(principal.dealerId(), page, Math.min(size, 100));
    }

    @GetMapping("/{id}")
    public ListingResponse get(@PathVariable Long id) {
        return listingService.get(id);
    }

    @PostMapping
    public ResponseEntity<ListingResponse> create(
            @Valid @RequestBody ListingRequest request, @AuthenticationPrincipal DealerPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED).body(listingService.create(request, principal.dealerId()));
    }

    @PutMapping("/{id}")
    public ListingResponse update(
            @PathVariable Long id, @Valid @RequestBody ListingRequest request, @AuthenticationPrincipal DealerPrincipal principal) {
        return listingService.update(id, request, principal.dealerId());
    }

    @PostMapping("/{id}/mark-sold")
    public ListingResponse markSold(@PathVariable Long id, @AuthenticationPrincipal DealerPrincipal principal) {
        return listingService.markSold(id, principal.dealerId());
    }

    @PostMapping("/{id}/boost")
    public ListingResponse boost(@PathVariable Long id, @AuthenticationPrincipal DealerPrincipal principal) {
        return listingService.boost(id, principal.dealerId());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id, @AuthenticationPrincipal DealerPrincipal principal) {
        listingService.delete(id, principal.dealerId());
        return ResponseEntity.noContent().build();
    }
}
