package com.souqsayarat.listing.application;

import com.souqsayarat.dealer.Dealer;
import com.souqsayarat.listing.Listing;
import com.souqsayarat.listing.ListingImage;
import com.souqsayarat.listing.ListingImageRepository;
import com.souqsayarat.listing.ListingRepository;
import com.souqsayarat.listing.application.port.ImageOptimizer;
import com.souqsayarat.listing.application.port.ImageStorage;
import com.souqsayarat.listing.application.port.ImageUpload;
import com.souqsayarat.shared.error.ApplicationException;
import com.souqsayarat.shared.error.ErrorType;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ListingImageServiceTests {

    /**
     * Verifies that listing image uploads are optimized before object storage receives them.
     */
    @Test
    void optimizesImageBeforeStorageUpload() {
        ListingImageRepository imageRepository = mock(ListingImageRepository.class);
        ListingRepository listingRepository = mock(ListingRepository.class);
        ImageOptimizer imageOptimizer = mock(ImageOptimizer.class);
        ImageStorage imageStorage = mock(ImageStorage.class);
        ImageUpload original = mock(ImageUpload.class);
        ImageUpload optimized = mock(ImageUpload.class);
        Dealer owner = new Dealer();
        owner.setId(7L);
        Listing listing = new Listing();
        listing.setId(11L);
        listing.setDealer(owner);

        when(listingRepository.findByIdForUpdate(11L)).thenReturn(Optional.of(listing));
        when(imageRepository.countByListingId(11L)).thenReturn(0L);
        when(imageOptimizer.optimize(original)).thenReturn(optimized);
        when(imageStorage.upload("listings/11", optimized)).thenReturn("listings/11/optimized.jpg");
        when(imageStorage.publicUrl("listings/11/optimized.jpg")).thenReturn("https://images/optimized.jpg");
        when(imageRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        ListingImageService service = new ListingImageService(
                imageRepository, listingRepository, imageOptimizer, imageStorage);
        ListingImageResponse response = service.upload(11L, 7L, original);

        InOrder processingOrder = inOrder(imageOptimizer, imageStorage);
        processingOrder.verify(imageOptimizer).optimize(original);
        processingOrder.verify(imageStorage).upload("listings/11", optimized);
        assertThat(response.url()).isEqualTo("https://images/optimized.jpg");
        assertThat(response.sortOrder()).isZero();
    }

    /**
     * Verifies that transaction rollback removes an object uploaded before image metadata persistence.
     */
    @Test
    void deletesUploadedObjectWhenMetadataTransactionRollsBack() {
        ListingImageRepository imageRepository = mock(ListingImageRepository.class);
        ListingRepository listingRepository = mock(ListingRepository.class);
        ImageOptimizer imageOptimizer = mock(ImageOptimizer.class);
        ImageStorage imageStorage = mock(ImageStorage.class);
        ImageUpload original = mock(ImageUpload.class);
        ImageUpload optimized = mock(ImageUpload.class);
        Dealer owner = new Dealer();
        owner.setId(7L);
        Listing listing = new Listing();
        listing.setId(11L);
        listing.setDealer(owner);

        when(listingRepository.findByIdForUpdate(11L)).thenReturn(Optional.of(listing));
        when(imageRepository.countByListingId(11L)).thenReturn(0L);
        when(imageOptimizer.optimize(original)).thenReturn(optimized);
        when(imageStorage.upload("listings/11", optimized)).thenReturn("listings/11/rollback.jpg");
        when(imageStorage.publicUrl("listings/11/rollback.jpg")).thenReturn("https://images/rollback.jpg");
        when(imageRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        ListingImageService service = new ListingImageService(
                imageRepository, listingRepository, imageOptimizer, imageStorage);

        TransactionSynchronizationManager.initSynchronization();
        try {
            service.upload(11L, 7L, original);
            TransactionSynchronizationManager.getSynchronizations().forEach(
                    synchronization -> synchronization.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }

        verify(imageStorage).delete("listings/11/rollback.jpg");
    }

    /**
     * Verifies reordering rewrites sort orders to match the requested id sequence.
     */
    @Test
    void reorderRewritesSortOrders() {
        ListingImageRepository imageRepository = mock(ListingImageRepository.class);
        ListingRepository listingRepository = mock(ListingRepository.class);
        ImageStorage imageStorage = mock(ImageStorage.class);
        Listing listing = ownedListing(11L, 7L);
        ListingImage first = image(1L, listing, 0);
        ListingImage second = image(2L, listing, 1);
        ListingImage third = image(3L, listing, 2);
        when(listingRepository.findByIdForUpdate(11L)).thenReturn(Optional.of(listing));
        when(imageRepository.findAllByListingIdOrderBySortOrderAsc(11L))
                .thenReturn(List.of(first, second, third));
        when(imageStorage.publicUrl(anyString())).thenReturn("https://images/any.jpg");

        ListingImageService service = new ListingImageService(
                imageRepository, listingRepository, mock(ImageOptimizer.class), imageStorage);
        List<ListingImageResponse> responses = service.reorder(11L, 7L, List.of(3L, 1L, 2L));

        assertThat(third.getSortOrder()).isZero();
        assertThat(first.getSortOrder()).isEqualTo(1);
        assertThat(second.getSortOrder()).isEqualTo(2);
        assertThat(responses).extracting(ListingImageResponse::id).containsExactly(3L, 1L, 2L);
        assertThat(responses).extracting(ListingImageResponse::sortOrder).containsExactly(0, 1, 2);
    }

    /**
     * Verifies an id list that does not cover the listing's images exactly is rejected.
     */
    @Test
    void reorderRejectsMismatchedIdSet() {
        ListingImageRepository imageRepository = mock(ListingImageRepository.class);
        ListingRepository listingRepository = mock(ListingRepository.class);
        Listing listing = ownedListing(11L, 7L);
        when(listingRepository.findByIdForUpdate(11L)).thenReturn(Optional.of(listing));
        when(imageRepository.findAllByListingIdOrderBySortOrderAsc(11L))
                .thenReturn(List.of(image(1L, listing, 0), image(2L, listing, 1)));

        ListingImageService service = new ListingImageService(
                imageRepository, listingRepository, mock(ImageOptimizer.class), mock(ImageStorage.class));

        assertThatThrownBy(() -> service.reorder(11L, 7L, List.of(1L)))
                .isInstanceOfSatisfying(ApplicationException.class,
                        ex -> assertThat(ex.type()).isEqualTo(ErrorType.BAD_REQUEST));
        assertThatThrownBy(() -> service.reorder(11L, 7L, List.of(1L, 99L)))
                .isInstanceOfSatisfying(ApplicationException.class,
                        ex -> assertThat(ex.type()).isEqualTo(ErrorType.BAD_REQUEST));
        assertThatThrownBy(() -> service.reorder(11L, 7L, List.of(1L, 1L, 2L)))
                .isInstanceOfSatisfying(ApplicationException.class,
                        ex -> assertThat(ex.type()).isEqualTo(ErrorType.BAD_REQUEST));
    }

    /**
     * Verifies a non-owner cannot reorder another dealer's images.
     */
    @Test
    void reorderRejectsNonOwner() {
        ListingImageRepository imageRepository = mock(ListingImageRepository.class);
        ListingRepository listingRepository = mock(ListingRepository.class);
        when(listingRepository.findByIdForUpdate(11L)).thenReturn(Optional.of(ownedListing(11L, 7L)));

        ListingImageService service = new ListingImageService(
                imageRepository, listingRepository, mock(ImageOptimizer.class), mock(ImageStorage.class));

        assertThatThrownBy(() -> service.reorder(11L, 8L, List.of(1L)))
                .isInstanceOfSatisfying(ApplicationException.class,
                        ex -> assertThat(ex.type()).isEqualTo(ErrorType.FORBIDDEN));
    }

    /**
     * Creates a listing stub owned by the identified dealer.
     *
     * @param listingId listing identifier
     * @param dealerId owner identifier
     * @return listing stub
     */
    private Listing ownedListing(Long listingId, Long dealerId) {
        Dealer owner = new Dealer();
        owner.setId(dealerId);
        Listing listing = new Listing();
        listing.setId(listingId);
        listing.setDealer(owner);
        return listing;
    }

    /**
     * Creates an image stub attached to a listing.
     *
     * @param id image identifier
     * @param listing owning listing stub
     * @param sortOrder stored sort position
     * @return image stub
     */
    private ListingImage image(Long id, Listing listing, int sortOrder) {
        ListingImage image = new ListingImage();
        image.setId(id);
        image.setListing(listing);
        image.setStorageKey("listings/11/" + id + ".jpg");
        image.setSortOrder(sortOrder);
        return image;
    }
}
