package com.souqsayarat.listing;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ListingImageRepository extends JpaRepository<ListingImage, Long> {

    List<ListingImage> findAllByListingIdOrderBySortOrderAsc(Long listingId);

    List<ListingImage> findAllByListingIdInOrderByListingIdAscSortOrderAsc(Collection<Long> listingIds);

    long countByListingId(Long listingId);

    Optional<ListingImage> findByIdAndListingId(Long id, Long listingId);
}
