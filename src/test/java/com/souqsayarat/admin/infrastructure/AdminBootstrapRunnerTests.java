package com.souqsayarat.admin.infrastructure;

import com.souqsayarat.dealer.Dealer;
import com.souqsayarat.dealer.application.DealerModerationService;
import org.junit.jupiter.api.Test;
import org.springframework.boot.ApplicationArguments;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class AdminBootstrapRunnerTests {

    /**
     * Verifies blank bootstrap configuration leaves dealer roles unchanged.
     */
    @Test
    void skipsBootstrapWhenEmailIsBlank() {
        DealerModerationService service = mock(DealerModerationService.class);
        AdminBootstrapRunner runner = new AdminBootstrapRunner(service, "  ");

        runner.run(mock(ApplicationArguments.class));

        verifyNoInteractions(service);
    }

    /**
     * Verifies configured bootstrap email is normalized and promoted at startup.
     */
    @Test
    void promotesConfiguredExistingAccount() {
        DealerModerationService service = mock(DealerModerationService.class);
        Dealer dealer = new Dealer();
        dealer.setId(7L);
        when(service.promoteAdminByEmail("admin@example.com")).thenReturn(dealer);
        AdminBootstrapRunner runner = new AdminBootstrapRunner(service, " admin@example.com ");

        runner.run(mock(ApplicationArguments.class));

        verify(service).promoteAdminByEmail("admin@example.com");
    }
}
