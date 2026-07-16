package com.souqsayarat.listing;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ListingImageRepository extends JpaRepository<ListingImage, Long> {

    /**
     * Loads all listing images in display order.
     *
     * @param listingId listing identifier
     * @return ordered image metadata
     */
    List<ListingImage> findAllByListingIdOrderBySortOrderAsc(Long listingId);

    /**
     * Loads images for multiple listings grouped by listing and ordered by display position.
     *
     * @param listingIds listing identifiers
     * @return grouped and ordered image metadata
     */
    List<ListingImage> findAllByListingIdInOrderByListingIdAscSortOrderAsc(Collection<Long> listingIds);

    /**
     * Counts images attached to a listing.
     *
     * @param listingId listing identifier
     * @return image count
     */
    long countByListingId(Long listingId);

    /**
     * Finds an image only when it belongs to the supplied listing.
     *
     * @param id image identifier
     * @param listingId listing identifier
     * @return matching image when present
     */
    Optional<ListingImage> findByIdAndListingId(Long id, Long listingId);
}
