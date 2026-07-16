package com.souqsayarat.integration.repository;

import com.souqsayarat.dealer.Dealer;
import com.souqsayarat.dealer.DealerRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import static com.souqsayarat.support.TestFixtures.dealer;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = "storage.s3.auto-create-bucket=false")
@Transactional
class DealerRepositoryIntegrationTests {

    @Autowired
    private DealerRepository dealerRepository;

    /**
     * Verifies that email lookup honors the database's case-insensitive account identity rule.
     */
    @Test
    void findsDealerByEmailIgnoringCase() {
        Dealer saved = dealerRepository.saveAndFlush(dealer("owner@example.com"));

        assertThat(dealerRepository.findByEmailIgnoreCase("OWNER@EXAMPLE.COM"))
                .contains(saved);
        assertThat(dealerRepository.existsByEmailIgnoreCase("Owner@Example.com"))
                .isTrue();
    }

    /**
     * Verifies that Google subject lookup returns the linked account and ignores local accounts.
     */
    @Test
    void findsOnlyDealerLinkedToGoogleSubject() {
        dealerRepository.save(dealer("local@example.com"));
        Dealer google = dealer("google@example.com");
        google.setGoogleSub("google-subject-123");
        dealerRepository.saveAndFlush(google);

        assertThat(dealerRepository.findByGoogleSub("google-subject-123"))
                .contains(google);
        assertThat(dealerRepository.findByGoogleSub("missing-subject")).isEmpty();
    }
}
