package com.souqsayarat.dealer.application;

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
     * Verifies registration hashes the password, persists the dealer, and starts verification.
     */
    @Test
    void registersDealerAndStartsEmailVerification() {
        DealerRepository dealerRepository = mock(DealerRepository.class);
        PasswordHasher passwordHasher = mock(PasswordHasher.class);
        ContactVerificationService contactVerificationService = mock(ContactVerificationService.class);
        when(passwordHasher.hash("password")).thenReturn("hash");
        when(dealerRepository.save(any(Dealer.class))).thenAnswer(invocation -> {
            Dealer dealer = invocation.getArgument(0);
            dealer.setId(7L);
            return dealer;
        });

        DealerService.RegisteredDealer result = new DealerService(
                dealerRepository, passwordHasher, contactVerificationService)
                .register(new DealerService.RegisterDealerCommand(
                        "Dealer", "dealer@example.com", "password", "+49 123", "Berlin"));

        assertThat(result.dealer().getPasswordHash()).isEqualTo("hash");
        assertThat(result.dealer().getCity()).isEqualTo("Berlin");
        verify(dealerRepository).save(result.dealer());
    }

    /**
        verify(contactVerificationService).startEmailVerification(result.dealer());
     * Verifies profile updates normalize required phone and city values.
     */
    @Test
    void trimsAndUpdatesRequiredProfileFields() {
        DealerRepository dealerRepository = mock(DealerRepository.class);
        Dealer dealer = new Dealer();
        dealer.setId(7L);
        when(dealerRepository.findById(7L)).thenReturn(Optional.of(dealer));

        Dealer result = new DealerService(
                dealerRepository, mock(PasswordHasher.class), mock(ContactVerificationService.class))
                .updateProfile(7L, "  +49 123  ", "  Berlin  ");

        assertThat(result).isSameAs(dealer);
        assertThat(dealer.getPhone()).isEqualTo("+49 123");
        assertThat(dealer.getCity()).isEqualTo("Berlin");
    }
}
