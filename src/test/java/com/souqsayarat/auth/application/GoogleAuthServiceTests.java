package com.souqsayarat.auth.application;

import com.souqsayarat.auth.application.port.GoogleIdentityVerifier;
import com.souqsayarat.dealer.AuthProvider;
import com.souqsayarat.dealer.Dealer;
import com.souqsayarat.dealer.DealerRepository;
import com.souqsayarat.shared.error.ApplicationException;
import com.souqsayarat.shared.error.ErrorType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GoogleAuthServiceTests {

    @Mock
    private DealerRepository dealerRepository;

    @Mock
    private GoogleIdentityVerifier tokenVerifier;

    private GoogleAuthService service;

    /**
     * Creates a fresh Google authentication service around mocked persistence and verification ports.
     */
    @BeforeEach
    void setUp() {
        service = new GoogleAuthService(dealerRepository, tokenVerifier);
    }

    /**
     * Verifies that an existing Google-subject link resolves without creating another account.
     */
    @Test
    void returnsDealerAlreadyLinkedByGoogleSubject() {
        GoogleIdentity identity = new GoogleIdentity("google-123", "user@example.com", "User");
        Dealer dealer = dealer(7L, "user@example.com");
        dealer.setGoogleSub(identity.subject());
        when(tokenVerifier.verify("token")).thenReturn(identity);
        when(dealerRepository.findByGoogleSub(identity.subject())).thenReturn(Optional.of(dealer));

        assertThat(service.authenticate("token")).isSameAs(dealer);
        assertThat(dealer.isEmailVerified()).isTrue();

        verify(dealerRepository, never()).existsByEmailIgnoreCase(identity.email());
        verify(dealerRepository, never()).save(dealer);
    }

    /**
     * Verifies that a new verified identity creates a Google-backed dealer account.
     */
    @Test
    void createsGoogleDealerWhenIdentityIsNew() {
        GoogleIdentity identity = new GoogleIdentity("google-123", "user@example.com", "User");
        when(tokenVerifier.verify("token")).thenReturn(identity);
        when(dealerRepository.findByGoogleSub(identity.subject())).thenReturn(Optional.empty());
        when(dealerRepository.existsByEmailIgnoreCase(identity.email())).thenReturn(false);
        when(dealerRepository.save(any(Dealer.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Dealer saved = service.authenticate("token");

        assertThat(saved.isEmailVerified()).isTrue();
        assertThat(saved.getName()).isEqualTo("User");
        assertThat(saved.getEmail()).isEqualTo("user@example.com");
        assertThat(saved.getGoogleSub()).isEqualTo("google-123");
        assertThat(saved.getAuthProvider()).isEqualTo(AuthProvider.GOOGLE);
        assertThat(saved.getPasswordHash()).isNull();
    }

    /**
     * Verifies that Google login does not silently attach to an existing local email account.
     */
    @Test
    void refusesToAutoLinkExistingEmailAccount() {
        GoogleIdentity identity = new GoogleIdentity("google-123", "user@example.com", "User");
        when(tokenVerifier.verify("token")).thenReturn(identity);
        when(dealerRepository.findByGoogleSub(identity.subject())).thenReturn(Optional.empty());
        when(dealerRepository.existsByEmailIgnoreCase(identity.email())).thenReturn(true);

        assertError(() -> service.authenticate("token"), ErrorType.CONFLICT);
    }

    /**
     * Verifies that an authenticated dealer can link a matching verified Google identity.
     */
    @Test
    void linksMatchingGoogleIdentityToAuthenticatedDealer() {
        Dealer dealer = dealer(7L, "user@example.com");
        GoogleIdentity identity = new GoogleIdentity("google-123", "USER@example.com", "User");
        when(tokenVerifier.verify("token")).thenReturn(identity);
        when(dealerRepository.findById(7L)).thenReturn(Optional.of(dealer));
        when(dealerRepository.findByGoogleSub(identity.subject())).thenReturn(Optional.empty());

        Dealer result = service.link(7L, "token");

        assertThat(result).isSameAs(dealer);
        assertThat(dealer.getGoogleSub()).isEqualTo(identity.subject());
        assertThat(dealer.isEmailVerified()).isTrue();
        assertThat(dealer.getAuthProvider()).isEqualTo(AuthProvider.LOCAL);
    }

    /**
     * Verifies that account linking rejects a Google identity with a different email address.
     */
    @Test
    void refusesToLinkDifferentEmail() {
        Dealer dealer = dealer(7L, "local@example.com");
        GoogleIdentity identity = new GoogleIdentity("google-123", "other@example.com", "User");
        when(tokenVerifier.verify("token")).thenReturn(identity);
        when(dealerRepository.findById(7L)).thenReturn(Optional.of(dealer));
        when(dealerRepository.findByGoogleSub(identity.subject())).thenReturn(Optional.empty());

        assertError(() -> service.link(7L, "token"), ErrorType.CONFLICT);
        assertThat(dealer.getGoogleSub()).isNull();
    }

    /**
     * Creates a local dealer fixture for Google authentication use-case tests.
     *
     * @param id dealer identifier
     * @param email dealer email
     * @return dealer fixture
     */
    private Dealer dealer(Long id, String email) {
        Dealer dealer = new Dealer();
        dealer.setId(id);
        dealer.setName("Dealer");
        dealer.setEmail(email);
        dealer.setPasswordHash("hash");
        return dealer;
    }

    /**
     * Executes an action and verifies its transport-neutral application error category.
     *
     * @param action action expected to fail
     * @param type expected error category
     */
    private void assertError(Runnable action, ErrorType type) {
        assertThatThrownBy(action::run)
                .isInstanceOf(ApplicationException.class)
                .satisfies(error -> assertThat(((ApplicationException) error).type()).isEqualTo(type));
    }
}
