package com.souqsayarat.messaging.application;

import com.souqsayarat.dealer.DealerRepository;
import com.souqsayarat.listing.Listing;
import com.souqsayarat.listing.ListingRepository;
import com.souqsayarat.messaging.Conversation;
import com.souqsayarat.messaging.ConversationRepository;
import com.souqsayarat.messaging.Message;
import com.souqsayarat.messaging.MessageRepository;
import com.souqsayarat.shared.error.ApplicationException;
import com.souqsayarat.shared.error.ErrorType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class ConversationService {

    private final ConversationRepository conversationRepository;
    private final MessageRepository messageRepository;
    private final ListingRepository listingRepository;
    private final DealerRepository dealerRepository;

    /**
     * Creates the messaging service with conversation, message, listing, and dealer persistence dependencies.
     *
     * @param conversationRepository repository for conversation state
     * @param messageRepository repository for message state and unread queries
     * @param listingRepository repository used to resolve the discussed listing
     * @param dealerRepository repository used to reference message senders and buyers
     */
    public ConversationService(ConversationRepository conversationRepository, MessageRepository messageRepository,
                                ListingRepository listingRepository, DealerRepository dealerRepository) {
        this.conversationRepository = conversationRepository;
        this.messageRepository = messageRepository;
        this.listingRepository = listingRepository;
        this.dealerRepository = dealerRepository;
    }

    /**
     * Opens or reuses a buyer/listing conversation and appends the buyer's initial message.
     *
     * @param listingId listing being discussed
     * @param buyerId authenticated buyer identifier
     * @param messageBody initial message text
     * @return resulting conversation response
     */
    @Transactional
    public ConversationResponse startOrContinue(Long listingId, Long buyerId, String messageBody) {
        Listing listing = listingRepository.findById(listingId)
                .orElseThrow(() -> new ApplicationException(ErrorType.NOT_FOUND, "Listing not found"));

        if (listing.getDealer().getId().equals(buyerId)) {
            throw new ApplicationException(ErrorType.CONFLICT, "You cannot message yourself about your own listing");
        }

        Conversation conversation = conversationRepository.findByListingIdAndBuyerId(listingId, buyerId)
                .orElseGet(() -> {
                    Conversation created = new Conversation();
                    created.setListing(listing);
                    created.setBuyer(dealerRepository.getReferenceById(buyerId));
                    created.setSeller(listing.getDealer());
                    return conversationRepository.save(created);
                });

        appendMessage(conversation, buyerId, messageBody);

        return ConversationResponse.from(conversation, buyerId, 0);
    }

    /**
     * Lists conversations where the dealer is buyer or seller and includes unread counts.
     *
     * @param dealerId authenticated dealer identifier
     * @param pageable pagination settings
     * @return page of conversation summaries
     */
    public Page<ConversationResponse> listMine(Long dealerId, Pageable pageable) {
        Page<Conversation> conversations = conversationRepository.findAllForDealer(dealerId, pageable);
        Map<Long, Long> unreadCounts = unreadCountsByConversation(conversations.getContent(), dealerId);
        return conversations.map(c -> ConversationResponse.from(c, dealerId, unreadCounts.getOrDefault(c.getId(), 0L)));
    }

    /**
     * Loads a participant's messages and marks messages from the other party as read.
     *
     * @param conversationId conversation identifier
     * @param viewerId authenticated viewer identifier
     * @param pageable pagination settings
     * @return chronological page of messages
     */
    @Transactional
    public Page<MessageResponse> getMessages(Long conversationId, Long viewerId, Pageable pageable) {
        Conversation conversation = requireParticipant(conversationId, viewerId);
        messageRepository.markRead(conversation.getId(), viewerId, Instant.now());
        return messageRepository.findAllByConversationIdOrderByCreatedAtAsc(conversationId, pageable)
                .map(m -> MessageResponse.from(m, viewerId));
    }

    /**
     * Appends a reply from a verified conversation participant.
     *
     * @param conversationId conversation identifier
     * @param senderId authenticated sender identifier
     * @param body reply text
     * @return created message response
     */
    @Transactional
    public MessageResponse reply(Long conversationId, Long senderId, String body) {
        Conversation conversation = requireParticipant(conversationId, senderId);
        Message message = appendMessage(conversation, senderId, body);
        return MessageResponse.from(message, senderId);
    }

    /**
     * Persists a message and updates the conversation's latest-message summary.
     *
     * @param conversation destination conversation
     * @param senderId sender dealer identifier
     * @param body message text
     * @return persisted message
     */
    private Message appendMessage(Conversation conversation, Long senderId, String body) {
        Message message = new Message();
        message.setConversation(conversation);
        message.setSender(dealerRepository.getReferenceById(senderId));
        message.setBody(body);
        messageRepository.save(message);

        conversation.setLastMessageAt(message.getCreatedAt());
        conversation.setLastMessagePreview(body.length() > 200 ? body.substring(0, 200) : body);

        return message;
    }

    /**
     * Resolves a conversation and verifies that the dealer is its buyer or seller.
     *
     * @param conversationId conversation identifier
     * @param dealerId dealer that must be a participant
     * @return authorized conversation
     */
    private Conversation requireParticipant(Long conversationId, Long dealerId) {
        Conversation conversation = conversationRepository.findByIdFetchingParticipants(conversationId)
                .orElseThrow(() -> new ApplicationException(ErrorType.NOT_FOUND, "Conversation not found"));
        if (!conversation.getBuyer().getId().equals(dealerId) && !conversation.getSeller().getId().equals(dealerId)) {
            throw new ApplicationException(ErrorType.FORBIDDEN, "Not your conversation");
        }
        return conversation;
    }

    /**
     * Loads unread message totals for a set of conversations in one aggregate query.
     *
     * @param conversations conversations being summarized
     * @param viewerId dealer viewing the summaries
     * @return conversation identifier to unread count mapping
     */
    private Map<Long, Long> unreadCountsByConversation(List<Conversation> conversations, Long viewerId) {
        List<Long> ids = conversations.stream().map(Conversation::getId).toList();
        if (ids.isEmpty()) {
            return Map.of();
        }
        Map<Long, Long> result = new HashMap<>();
        for (MessageRepository.UnreadCount row : messageRepository.countUnreadByConversation(ids, viewerId)) {
            result.put(row.getConversationId(), row.getUnread());
        }
        return result;
    }
}
