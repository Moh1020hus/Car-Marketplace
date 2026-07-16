package com.souqsayarat.listing.application;

import com.souqsayarat.dealer.Dealer;
import com.souqsayarat.listing.Listing;
import com.souqsayarat.listing.ListingImageRepository;
import com.souqsayarat.listing.ListingRepository;
import com.souqsayarat.listing.application.port.ImageOptimizer;
import com.souqsayarat.listing.application.port.ImageStorage;
import com.souqsayarat.listing.application.port.ImageUpload;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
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
}
