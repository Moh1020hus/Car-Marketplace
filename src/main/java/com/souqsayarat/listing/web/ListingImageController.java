package com.souqsayarat.listing.web;

import com.souqsayarat.auth.security.DealerPrincipal;
import com.souqsayarat.listing.application.ListingImageResponse;
import com.souqsayarat.listing.application.ListingImageService;
import jakarta.validation.Valid;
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

    /**
     * Creates the listing image HTTP adapter.
     *
     * @param listingImageService listing image application service
     */
    public ListingImageController(ListingImageService listingImageService) {
        this.listingImageService = listingImageService;
    }

    /**
     * Lists ordered images for a listing.
     *
     * @param listingId listing identifier
     * @return ordered image responses
     */
    @GetMapping
    public List<ListingImageResponse> list(@PathVariable Long listingId) {
        return listingImageService.list(listingId);
    }

    /**
     * Uploads a multipart image to an owned listing through the framework-neutral upload port.
     *
     * @param listingId listing identifier
     * @param file multipart image received from the client
     * @param principal authenticated dealer
     * @return HTTP 201 response containing image metadata
     */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ListingImageResponse> upload(
            @PathVariable Long listingId,
            @RequestParam("file") MultipartFile file,
            @AuthenticationPrincipal DealerPrincipal principal
    ) {
        ListingImageResponse response = listingImageService.upload(
                listingId, principal.dealerId(), new MultipartImageUpload(file));
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /**
     * Rewrites the display order of an owned listing's images.
     *
     * @param listingId listing identifier
     * @param request validated image ids in the desired order
     * @param principal authenticated dealer
     * @return image responses in the new order
     */
    @PutMapping("/order")
    public List<ListingImageResponse> reorder(
            @PathVariable Long listingId,
            @Valid @RequestBody ReorderImagesRequest request,
            @AuthenticationPrincipal DealerPrincipal principal
    ) {
        return listingImageService.reorder(listingId, principal.dealerId(), request.imageIds());
    }

    /**
     * Deletes an image from an owned listing.
     *
     * @param listingId listing identifier
     * @param imageId image identifier
     * @param principal authenticated dealer
     * @return empty HTTP 204 response
     */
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
