package com.souqsayarat.messaging;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ConversationRepository extends JpaRepository<Conversation, Long> {

    /**
     * Finds the unique conversation between a buyer and a listing seller.
     *
     * @param listingId listing identifier
     * @param buyerId buyer dealer identifier
     * @return existing conversation when present
     */
    Optional<Conversation> findByListingIdAndBuyerId(Long listingId, Long buyerId);

    /**
     * Loads all conversations involving a dealer with listing and participants fetched eagerly.
     *
     * @param dealerId buyer or seller identifier
     * @param pageable pagination settings
     * @return newest-active conversation page
     */
    @Query("""
            SELECT c FROM Conversation c
            JOIN FETCH c.listing
            JOIN FETCH c.buyer
            JOIN FETCH c.seller
            WHERE c.buyer.id = :dealerId OR c.seller.id = :dealerId
            ORDER BY c.lastMessageAt DESC
            """)
    Page<Conversation> findAllForDealer(@Param("dealerId") Long dealerId, Pageable pageable);

    /**
     * Loads one conversation with listing, buyer, and seller for authorization and mapping.
     *
     * @param id conversation identifier
     * @return fully populated conversation when present
     */
    @Query("""
            SELECT c FROM Conversation c
            JOIN FETCH c.listing
            JOIN FETCH c.buyer
            JOIN FETCH c.seller
            WHERE c.id = :id
            """)
    Optional<Conversation> findByIdFetchingParticipants(@Param("id") Long id);
}
