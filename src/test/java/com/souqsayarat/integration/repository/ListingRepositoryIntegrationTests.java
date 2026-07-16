package com.souqsayarat.integration.repository;

import com.souqsayarat.dealer.Dealer;
import com.souqsayarat.dealer.DealerRepository;
import com.souqsayarat.listing.Listing;
import com.souqsayarat.listing.ListingRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

import static com.souqsayarat.support.TestFixtures.dealer;
import static com.souqsayarat.support.TestFixtures.listing;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = "storage.s3.auto-create-bucket=false")
@Transactional
class ListingRepositoryIntegrationTests {

    @Autowired
    private DealerRepository dealerRepository;

    @Autowired
    private ListingRepository listingRepository;

    @Autowired
    private EntityManager entityManager;

    /**
     * Verifies that a dealer's boosted listings are returned before ordinary listings.
     */
    @Test
    void ordersDealerListingsByBoostThenCreationTime() {
        Dealer owner = dealerRepository.save(dealer("listing-owner@example.com"));
        Listing ordinary = listing(owner, "Ordinary");
        ordinary.setCreatedAt(Instant.now().minusSeconds(60));
        Listing boosted = listing(owner, "Boosted");
        boosted.setBoosted(true);
        boosted.setBoostedUntil(Instant.now().plusSeconds(3600));
        listingRepository.save(ordinary);
        listingRepository.saveAndFlush(boosted);

        assertThat(listingRepository
                .findByDealerIdOrderByBoostedDescCreatedAtDesc(owner.getId(), PageRequest.of(0, 20))
                .getContent())
                .extracting(Listing::getMake)
                .containsExactly("Boosted", "Ordinary");
    }

    /**
     * Verifies that the bulk expiration query clears only boosts whose deadline has passed.
     */
    @Test
    void expiresOnlyStaleBoosts() {
        Dealer owner = dealerRepository.save(dealer("boost-owner@example.com"));
        Listing stale = listing(owner, "Stale");
        stale.setBoosted(true);
        stale.setBoostedUntil(Instant.now().minusSeconds(60));
        Listing current = listing(owner, "Current");
        current.setBoosted(true);
        current.setBoostedUntil(Instant.now().plusSeconds(3600));
        listingRepository.save(stale);
        listingRepository.saveAndFlush(current);

        assertThat(listingRepository.expireStaleBoosts()).isEqualTo(1);
        entityManager.clear();

        assertThat(listingRepository.findById(stale.getId()).orElseThrow().isBoosted()).isFalse();
        assertThat(listingRepository.findById(current.getId()).orElseThrow().isBoosted()).isTrue();
    }
}
