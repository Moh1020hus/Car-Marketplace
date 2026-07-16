package com.souqsayarat.integration.repository;

import com.souqsayarat.dealer.Dealer;
import com.souqsayarat.dealer.DealerRepository;
import com.souqsayarat.listing.Listing;
import com.souqsayarat.listing.ListingRepository;
import com.souqsayarat.saved.SavedListing;
import com.souqsayarat.saved.SavedListingRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.annotation.Transactional;

import static com.souqsayarat.support.TestFixtures.dealer;
import static com.souqsayarat.support.TestFixtures.listing;
import static com.souqsayarat.support.TestFixtures.savedListing;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = "storage.s3.auto-create-bucket=false")
@Transactional
class SavedListingRepositoryIntegrationTests {

    @Autowired
    private DealerRepository dealerRepository;

    @Autowired
    private ListingRepository listingRepository;

    @Autowired
    private SavedListingRepository savedListingRepository;

    @Autowired
    private EntityManager entityManager;

    /**
     * Verifies that saved listings are loaded with their nested listing after the persistence context is cleared.
     */
    @Test
    void fetchesNestedListingForSavedPage() {
        Dealer owner = dealerRepository.save(dealer("saved-owner@example.com"));
        Dealer saver = dealerRepository.save(dealer("saver@example.com"));
        Listing listing = listingRepository.save(listing(owner, "Saved Make"));
        SavedListing saved = savedListingRepository.saveAndFlush(savedListing(saver, listing));
        entityManager.clear();

        SavedListing loaded = savedListingRepository
                .findAllByDealerIdOrderByCreatedAtDesc(saver.getId(), PageRequest.of(0, 20))
                .getContent()
                .get(0);

        assertThat(loaded.getId()).isEqualTo(saved.getId());
        assertThat(loaded.getListing().getMake()).isEqualTo("Saved Make");
    }
}
