package com.souqsayarat.dealer.application;

import com.souqsayarat.auth.application.RefreshTokenService;
import com.souqsayarat.dealer.Dealer;
import com.souqsayarat.dealer.DealerRepository;
import com.souqsayarat.dealer.DealerRole;
import com.souqsayarat.shared.error.ApplicationException;
import com.souqsayarat.shared.error.ErrorType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DealerModerationServiceTests {

    private static final Instant NOW = Instant.parse("2026-07-16T12:00:00Z");

    @Mock
    private DealerRepository dealerRepository;

    @Mock
    private RefreshTokenService refreshTokenService;

    private DealerModerationService service;

    /**
     * Creates the moderation service with a fixed clock before each test.
     */
    @BeforeEach
    void setUp() {
        service = new DealerModerationService(
                dealerRepository, refreshTokenService, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    /**
     * Verifies banning timestamps the account and terminates every refresh session.
     */
    @Test
    void bansDealerAndRevokesSessions() {
        Dealer dealer = dealer(7L, DealerRole.DEALER);
        when(dealerRepository.findById(7L)).thenReturn(Optional.of(dealer));

        assertThat(service.ban(7L)).isSameAs(dealer);

        assertThat(dealer.getBannedAt()).isEqualTo(NOW);
        verify(refreshTokenService).revokeAll(7L);
    }

    /**
     * Verifies administrator accounts cannot be suspended through moderation.
     */
    @Test
    void refusesToBanAdministrator() {
        Dealer admin = dealer(9L, DealerRole.ADMIN);
        when(dealerRepository.findById(9L)).thenReturn(Optional.of(admin));

        assertThatThrownBy(() -> service.ban(9L))
                .isInstanceOfSatisfying(ApplicationException.class, exception -> {
                    assertThat(exception.type()).isEqualTo(ErrorType.FORBIDDEN);
                    assertThat(exception.getMessage()).isEqualTo("Admin accounts cannot be banned");
                });
        verifyNoInteractions(refreshTokenService);
    }

    /**
     * Verifies bootstrap promotion is idempotent and restores a previously suspended account.
     */
    @Test
    void promotesConfiguredAdminIdempotently() {
        Dealer dealer = dealer(11L, DealerRole.DEALER);
        dealer.setBannedAt(NOW.minusSeconds(60));
        when(dealerRepository.findByEmailIgnoreCase("admin@example.com"))
                .thenReturn(Optional.of(dealer));

        service.promoteAdminByEmail("admin@example.com");
        service.promoteAdminByEmail("admin@example.com");

        assertThat(dealer.getRole()).isEqualTo(DealerRole.ADMIN);
        assertThat(dealer.getBannedAt()).isNull();
    }

    /**
     * Creates a dealer fixture with the supplied identifier and role.
     *
     * @param id dealer identifier
     * @param role dealer role
     * @return dealer fixture
     */
    private Dealer dealer(Long id, DealerRole role) {
        Dealer dealer = new Dealer();
        dealer.setId(id);
        dealer.setEmail("dealer@example.com");
        dealer.setRole(role);
        return dealer;
    }
}
