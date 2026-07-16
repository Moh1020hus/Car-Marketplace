package com.souqsayarat.listing;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SearchHistoryRepository extends JpaRepository<SearchHistory, Long> {

    /**
     * Loads the twenty most recent search signals for recommendation generation.
     *
     * @param dealerId dealer identifier
     * @return recent search history in newest-first order
     */
    List<SearchHistory> findTop20ByDealerIdOrderByCreatedAtDesc(Long dealerId);
}
