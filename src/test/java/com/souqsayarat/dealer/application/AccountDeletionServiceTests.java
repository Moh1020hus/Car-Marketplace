package com.souqsayarat.dealer.application;

import com.souqsayarat.auth.application.GoogleIdentity;
import com.souqsayarat.auth.application.port.GoogleIdentityVerifier;
import com.souqsayarat.auth.application.port.PasswordHasher;
import com.souqsayarat.dealer.Dealer;
import com.souqsayarat.dealer.DealerRepository;
import com.souqsayarat.listing.application.ListingCommandService;
import com.souqsayarat.shared.error.ApplicationException;
import com.souqsayarat.shared.error.ErrorType;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class AccountDeletionServiceTests {

    private DealerRepository dealerRepository;
    private GoogleIdentityVerifier googleIdentityVerifier;
    private ListingCommandService listingCommandService;
    private AccountDeletionService service;

    /**
     * Creates the service under test with mocked persistence and re-authentication ports.
     */
    @BeforeEach
    void setUp() {
        dealerRepository = mock(DealerRepository.class);
        googleIdentityVerifier = mock(GoogleIdentityVerifier.class);
        listingCommandService = mock(ListingCommandService.class);
        service = new AccountDeletionService(
                dealerRepository, fakeHasher(), googleIdentityVerifier, listingCommandService,
                mock(EntityManager.class));
    }

    /**
     * Verifies that a correct password deletes listings first and then the account.
     */
    @Test
    void deletesLocalAccountAfterPasswordCheck() {
        Dealer dealer = localDealer();
        when(dealerRepository.findById(7L)).thenReturn(Optional.of(dealer));
        when(dealerRepository.getReferenceById(7L)).thenReturn(dealer);

        service.deleteAccount(7L, "correct-password", null);

        verify(listingCommandService).deleteAllForDealer(7L);
        verify(dealerRepository).delete(dealer);
    }

    /**
     * Verifies that a wrong password blocks deletion entirely.
     */
    @Test
    void rejectsWrongPassword() {
        Dealer dealer = localDealer();
        when(dealerRepository.findById(7L)).thenReturn(Optional.of(dealer));

        assertThatThrownBy(() -> service.deleteAccount(7L, "wrong-password", null))
                .isInstanceOfSatisfying(ApplicationException.class,
                        exception -> assertThat(exception.type()).isEqualTo(ErrorType.UNAUTHORIZED));
        verifyNoInteractions(listingCommandService);
    }

    /**
     * Verifies that a local account cannot delete itself without presenting its password.
     */
    @Test
    void rejectsMissingPasswordForLocalAccount() {
        Dealer dealer = localDealer();
        when(dealerRepository.findById(7L)).thenReturn(Optional.of(dealer));

        assertThatThrownBy(() -> service.deleteAccount(7L, null, null))
                .isInstanceOf(ApplicationException.class);
        verifyNoInteractions(listingCommandService);
    }

    /**
     * Verifies that a Google-only account deletes with a fresh matching ID token.
     */
    @Test
    void deletesGoogleAccountWithMatchingSubject() {
        Dealer dealer = googleDealer();
        when(dealerRepository.findById(7L)).thenReturn(Optional.of(dealer));
        when(dealerRepository.getReferenceById(7L)).thenReturn(dealer);
        when(googleIdentityVerifier.verify("google-token"))
                .thenReturn(new GoogleIdentity("google-sub-7", "dealer@example.com", "Dealer"));

        service.deleteAccount(7L, null, "google-token");

        verify(listingCommandService).deleteAllForDealer(7L);
        verify(dealerRepository).delete(dealer);
    }

    /**
     * Verifies that a verified token for a different Google account cannot delete this one.
     */
    @Test
    void rejectsGoogleSubjectMismatch() {
        Dealer dealer = googleDealer();
        when(dealerRepository.findById(7L)).thenReturn(Optional.of(dealer));
        when(googleIdentityVerifier.verify("google-token"))
                .thenReturn(new GoogleIdentity("someone-else", "other@example.com", "Other"));

        assertThatThrownBy(() -> service.deleteAccount(7L, null, "google-token"))
                .isInstanceOf(ApplicationException.class);
        verifyNoInteractions(listingCommandService);
    }

    /**
     * Verifies that a Google-only account cannot delete itself without a fresh ID token.
     */
    @Test
    void rejectsMissingGoogleTokenForGoogleAccount() {
        Dealer dealer = googleDealer();
        when(dealerRepository.findById(7L)).thenReturn(Optional.of(dealer));

        assertThatThrownBy(() -> service.deleteAccount(7L, null, " "))
                .isInstanceOf(ApplicationException.class);
        verifyNoInteractions(googleIdentityVerifier, listingCommandService);
    }

    /**
     * Verifies that a missing account surfaces the shared not-found error.
     */
    @Test
    void rejectsUnknownDealer() {
        when(dealerRepository.findById(7L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.deleteAccount(7L, "any", null))
                .isInstanceOfSatisfying(ApplicationException.class,
                        exception -> assertThat(exception.type()).isEqualTo(ErrorType.NOT_FOUND));
    }

    /**
     * Creates a local dealer fixture whose fake hash matches "correct-password".
     *
     * @return local dealer fixture
     */
    private Dealer localDealer() {
        Dealer dealer = new Dealer();
        dealer.setId(7L);
        dealer.setEmail("dealer@example.com");
        dealer.setPasswordHash("hash:correct-password");
        return dealer;
    }

    /**
     * Creates a Google-only dealer fixture without a local password.
     *
     * @return Google dealer fixture
     */
    private Dealer googleDealer() {
        Dealer dealer = new Dealer();
        dealer.setId(7L);
        dealer.setEmail("dealer@example.com");
        dealer.setPasswordHash(null);
        dealer.setGoogleSub("google-sub-7");
        return dealer;
    }

    /**
     * Creates a deterministic hasher that prefixes values instead of applying real BCrypt.
     *
     * @return fake password hasher
     */
    private PasswordHasher fakeHasher() {
        return new PasswordHasher() {
            /**
             * Prefixes the raw value to produce a recognizable deterministic hash.
             *
             * @param rawPassword plaintext value
             * @return deterministic fake hash
             */
            @Override
            public String hash(String rawPassword) {
                return "hash:" + rawPassword;
            }

            /**
             * Matches by reproducing the deterministic fake hash.
             *
             * @param rawPassword plaintext value
             * @param passwordHash stored fake hash
             * @return {@code true} when the value produces the stored hash
             */
            @Override
            public boolean matches(String rawPassword, String passwordHash) {
                return ("hash:" + rawPassword).equals(passwordHash);
            }
        };
    }
}
