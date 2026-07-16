package com.souqsayarat.dealer.application;

import com.souqsayarat.auth.application.RefreshTokenService;
import com.souqsayarat.auth.application.port.PasswordHasher;
import com.souqsayarat.dealer.Dealer;
import com.souqsayarat.dealer.DealerRepository;
import com.souqsayarat.shared.error.ApplicationException;
import com.souqsayarat.shared.error.ErrorType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class PasswordChangeServiceTests {

    private DealerRepository dealerRepository;
    private RefreshTokenService refreshTokenService;
    private PasswordChangeService service;

    /**
     * Creates the service under test with a mocked repository and deterministic hasher.
     */
    @BeforeEach
    void setUp() {
        dealerRepository = mock(DealerRepository.class);
        refreshTokenService = mock(RefreshTokenService.class);
        service = new PasswordChangeService(dealerRepository, fakeHasher(), refreshTokenService);
    }

    /**
     * Verifies that a local account with the correct current password receives the new hash
     * and loses every other active session.
     */
    @Test
    void changesPasswordWhenCurrentPasswordMatches() {
        Dealer dealer = dealerWithPassword("hash:old-password");
        when(dealerRepository.findById(7L)).thenReturn(Optional.of(dealer));

        service.changePassword(7L, "old-password", "new-password-1");

        assertThat(dealer.getPasswordHash()).isEqualTo("hash:new-password-1");
        verify(refreshTokenService).revokeAll(7L);
    }

    /**
     * Verifies that a wrong current password is rejected and the stored hash is untouched.
     */
    @Test
    void rejectsWrongCurrentPassword() {
        Dealer dealer = dealerWithPassword("hash:old-password");
        when(dealerRepository.findById(7L)).thenReturn(Optional.of(dealer));

        assertThatThrownBy(() -> service.changePassword(7L, "not-the-password", "new-password-1"))
                .isInstanceOfSatisfying(ApplicationException.class,
                        exception -> assertThat(exception.type()).isEqualTo(ErrorType.UNAUTHORIZED));
        assertThat(dealer.getPasswordHash()).isEqualTo("hash:old-password");
    }

    /**
     * Verifies that omitting the current password on a local account is rejected.
     */
    @Test
    void rejectsMissingCurrentPasswordForLocalAccount() {
        Dealer dealer = dealerWithPassword("hash:old-password");
        when(dealerRepository.findById(7L)).thenReturn(Optional.of(dealer));

        assertThatThrownBy(() -> service.changePassword(7L, null, "new-password-1"))
                .isInstanceOf(ApplicationException.class);
        assertThat(dealer.getPasswordHash()).isEqualTo("hash:old-password");
    }

    /**
     * Verifies that a Google-created account without a password may set one directly.
     */
    @Test
    void setsFirstPasswordForPasswordlessAccount() {
        Dealer dealer = dealerWithPassword(null);
        when(dealerRepository.findById(7L)).thenReturn(Optional.of(dealer));

        service.changePassword(7L, null, "first-password-1");

        assertThat(dealer.getPasswordHash()).isEqualTo("hash:first-password-1");
    }

    /**
     * Verifies that a missing account surfaces the shared not-found error.
     */
    @Test
    void rejectsUnknownDealer() {
        when(dealerRepository.findById(7L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.changePassword(7L, null, "new-password-1"))
                .isInstanceOfSatisfying(ApplicationException.class,
                        exception -> assertThat(exception.type()).isEqualTo(ErrorType.NOT_FOUND));
    }

    /**
     * Creates a dealer fixture with the supplied stored password hash.
     *
     * @param passwordHash stored hash, or {@code null} for Google-created accounts
     * @return dealer fixture
     */
    private Dealer dealerWithPassword(String passwordHash) {
        Dealer dealer = new Dealer();
        dealer.setId(7L);
        dealer.setEmail("dealer@example.com");
        dealer.setPasswordHash(passwordHash);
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
