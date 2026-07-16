package com.souqsayarat.listing.application;

import com.souqsayarat.dealer.Dealer;
import com.souqsayarat.dealer.DealerRepository;
import com.souqsayarat.dealer.application.SubscriptionService;
import com.souqsayarat.listing.Listing;
import com.souqsayarat.listing.ListingRepository;
import com.souqsayarat.listing.ListingStatus;
import com.souqsayarat.shared.error.ApplicationException;
import com.souqsayarat.shared.error.ErrorType;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ListingCommandServiceTests {
    /**
     * Verifies moderation removal disables boosts and moves the listing out of public visibility.
     */
    @Test
    void removesListingByAdminAndClearsBoost() {
        ListingRepository listingRepository = mock(ListingRepository.class);
        Listing listing = new Listing();
        listing.setId(13L);
        listing.setStatus(ListingStatus.ACTIVE);
        listing.setBoosted(true);
        listing.setBoostedUntil(Instant.parse("2026-07-17T10:00:00Z"));
        when(listingRepository.findById(13L)).thenReturn(Optional.of(listing));
        ListingCommandService service = new ListingCommandService(
                listingRepository,
                mock(DealerRepository.class),
                mock(ListingImageService.class),
                mock(SubscriptionService.class),
                mock(BoostPolicy.class)
        );

        service.removeByAdmin(13L);

        assertThat(listing.getStatus()).isEqualTo(ListingStatus.REMOVED);
        assertThat(listing.isBoosted()).isFalse();
        assertThat(listing.getBoostedUntil()).isNull();
    }


    /**
     * Verifies listing creation is blocked before a dealer supplies required contact details.
     */
    @Test
    void rejectsListingCreationUntilDealerProfileIsComplete() {
        ListingRepository listingRepository = mock(ListingRepository.class);
        DealerRepository dealerRepository = mock(DealerRepository.class);
        Dealer dealer = new Dealer();
        dealer.setId(7L);
        dealer.setPhone(null);
        dealer.setCity(null);
        when(dealerRepository.findByIdForUpdate(7L)).thenReturn(Optional.of(dealer));

        ListingCommandService service = new ListingCommandService(
                listingRepository,
                dealerRepository,
                mock(ListingImageService.class),
                mock(SubscriptionService.class),
                mock(BoostPolicy.class)
        );

        assertThatThrownBy(() -> service.create(null, 7L))
                .isInstanceOfSatisfying(ApplicationException.class, exception -> {
                    assertThat(exception.type()).isEqualTo(ErrorType.BAD_REQUEST);
                    assertThat(exception.getMessage())
                            .isEqualTo("Complete your dealer profile before posting a listing");
                });
        verifyNoInteractions(listingRepository);
    }
}
