package com.souqsayarat.dealer.application;

import com.souqsayarat.auth.application.port.TokenIssuer;
import com.souqsayarat.auth.application.port.PasswordHasher;
import com.souqsayarat.dealer.Dealer;
import com.souqsayarat.dealer.DealerRepository;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DealerServiceTests {

    /**
     * Verifies registration hashes the password, persists the dealer, and issues a token.
     */
    @Test
    void registersDealerAndIssuesApplicationToken() {
        DealerRepository dealerRepository = mock(DealerRepository.class);
        PasswordHasher passwordHasher = mock(PasswordHasher.class);
        TokenIssuer tokenIssuer = mock(TokenIssuer.class);
        when(passwordHasher.hash("password")).thenReturn("hash");
        when(dealerRepository.save(any(Dealer.class))).thenAnswer(invocation -> {
            Dealer dealer = invocation.getArgument(0);
            dealer.setId(7L);
            return dealer;
        });
        when(tokenIssuer.generateToken(7L, "dealer@example.com")).thenReturn("jwt");

        DealerService.RegisteredDealer result = new DealerService(
                dealerRepository, passwordHasher, tokenIssuer)
                .register(new DealerService.RegisterDealerCommand(
                        "Dealer", "dealer@example.com", "password", "+49 123", "Berlin"));

        assertThat(result.token()).isEqualTo("jwt");
        assertThat(result.dealer().getPasswordHash()).isEqualTo("hash");
        assertThat(result.dealer().getCity()).isEqualTo("Berlin");
        verify(dealerRepository).save(result.dealer());
    }

    /**
     * Verifies profile updates normalize required phone and city values.
     */
    @Test
    void trimsAndUpdatesRequiredProfileFields() {
        DealerRepository dealerRepository = mock(DealerRepository.class);
        Dealer dealer = new Dealer();
        dealer.setId(7L);
        when(dealerRepository.findById(7L)).thenReturn(Optional.of(dealer));

        Dealer result = new DealerService(
                dealerRepository, mock(PasswordHasher.class), mock(TokenIssuer.class))
                .updateProfile(7L, "  +49 123  ", "  Berlin  ");

        assertThat(result).isSameAs(dealer);
        assertThat(dealer.getPhone()).isEqualTo("+49 123");
        assertThat(dealer.getCity()).isEqualTo("Berlin");
    }
}
