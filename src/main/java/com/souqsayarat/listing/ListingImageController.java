package com.souqsayarat.listing;

import com.souqsayarat.auth.DealerPrincipal;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/listings/{listingId}/images")
public class ListingImageController {

    private final ListingImageService listingImageService;

    public ListingImageController(ListingImageService listingImageService) {
        this.listingImageService = listingImageService;
    }

    @GetMapping
    public List<ListingImageResponse> list(@PathVariable Long listingId) {
        return listingImageService.list(listingId);
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ListingImageResponse> upload(
            @PathVariable Long listingId,
            @RequestParam("file") MultipartFile file,
            @AuthenticationPrincipal DealerPrincipal principal
    ) {
        ListingImageResponse response = listingImageService.upload(listingId, principal.dealerId(), file);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @DeleteMapping("/{imageId}")
    public ResponseEntity<Void> delete(
            @PathVariable Long listingId,
            @PathVariable Long imageId,
            @AuthenticationPrincipal DealerPrincipal principal
    ) {
        listingImageService.delete(listingId, imageId, principal.dealerId());
        return ResponseEntity.noContent().build();
    }
}
