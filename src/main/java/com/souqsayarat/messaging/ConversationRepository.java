package com.souqsayarat.messaging;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ConversationRepository extends JpaRepository<Conversation, Long> {

    Optional<Conversation> findByListingIdAndBuyerId(Long listingId, Long buyerId);

    @Query("""
            SELECT c FROM Conversation c
            JOIN FETCH c.listing
            JOIN FETCH c.buyer
            JOIN FETCH c.seller
            WHERE c.buyer.id = :dealerId OR c.seller.id = :dealerId
            ORDER BY c.lastMessageAt DESC
            """)
    Page<Conversation> findAllForDealer(@Param("dealerId") Long dealerId, Pageable pageable);

    @Query("""
            SELECT c FROM Conversation c
            JOIN FETCH c.listing
            JOIN FETCH c.buyer
            JOIN FETCH c.seller
            WHERE c.id = :id
            """)
    Optional<Conversation> findByIdFetchingParticipants(@Param("id") Long id);
}
