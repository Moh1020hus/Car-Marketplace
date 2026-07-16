package com.souqsayarat.messaging.application;

import com.souqsayarat.dealer.Dealer;
import com.souqsayarat.messaging.Conversation;

import java.time.Instant;

public record ConversationResponse(
        Long id,
        Long listingId,
        String listingMake,
        String listingModel,
        Long otherPartyDealerId,
        String otherPartyName,
        String lastMessagePreview,
        Instant lastMessageAt,
        long unreadCount
) {
    /**
     * Maps a conversation to the viewer-relative summary returned by the API.
     *
     * @param conversation conversation entity
     * @param viewerId dealer viewing the conversation
     * @param unreadCount messages unread by the viewer
     * @return conversation summary
     */
    static ConversationResponse from(Conversation conversation, Long viewerId, long unreadCount) {
        Dealer otherParty = conversation.getBuyer().getId().equals(viewerId)
                ? conversation.getSeller()
                : conversation.getBuyer();

        return new ConversationResponse(
                conversation.getId(),
                conversation.getListing().getId(),
                conversation.getListing().getMake(),
                conversation.getListing().getModel(),
                otherParty.getId(),
                otherParty.getName(),
                conversation.getLastMessagePreview(),
                conversation.getLastMessageAt(),
                unreadCount);
    }
}
