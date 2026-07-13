package com.souqsayarat.messaging;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

public interface MessageRepository extends JpaRepository<Message, Long> {

    Page<Message> findAllByConversationIdOrderByCreatedAtAsc(Long conversationId, Pageable pageable);

    @Modifying
    @Query("""
            UPDATE Message m SET m.readAt = :now
            WHERE m.conversation.id = :conversationId AND m.sender.id <> :viewerId AND m.readAt IS NULL
            """)
    int markRead(@Param("conversationId") Long conversationId, @Param("viewerId") Long viewerId, @Param("now") Instant now);

    @Query("""
            SELECT m.conversation.id AS conversationId, COUNT(m) AS unread
            FROM Message m
            WHERE m.conversation.id IN :conversationIds AND m.sender.id <> :viewerId AND m.readAt IS NULL
            GROUP BY m.conversation.id
            """)
    List<UnreadCount> countUnreadByConversation(@Param("conversationIds") Collection<Long> conversationIds,
                                                 @Param("viewerId") Long viewerId);

    interface UnreadCount {
        Long getConversationId();

        long getUnread();
    }
}
