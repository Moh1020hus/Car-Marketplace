package com.souqsayarat.messaging;

import com.souqsayarat.dealer.DealerRepository;
import com.souqsayarat.listing.Listing;
import com.souqsayarat.listing.ListingRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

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

    public ConversationService(ConversationRepository conversationRepository, MessageRepository messageRepository,
                                ListingRepository listingRepository, DealerRepository dealerRepository) {
        this.conversationRepository = conversationRepository;
        this.messageRepository = messageRepository;
        this.listingRepository = listingRepository;
        this.dealerRepository = dealerRepository;
    }

    @Transactional
    ConversationResponse startOrContinue(Long listingId, Long buyerId, String messageBody) {
        Listing listing = listingRepository.findById(listingId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Listing not found"));

        if (listing.getDealer().getId().equals(buyerId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You cannot message yourself about your own listing");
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

    Page<ConversationResponse> listMine(Long dealerId, Pageable pageable) {
        Page<Conversation> conversations = conversationRepository.findAllForDealer(dealerId, pageable);
        Map<Long, Long> unreadCounts = unreadCountsByConversation(conversations.getContent(), dealerId);
        return conversations.map(c -> ConversationResponse.from(c, dealerId, unreadCounts.getOrDefault(c.getId(), 0L)));
    }

    @Transactional
    Page<MessageResponse> getMessages(Long conversationId, Long viewerId, Pageable pageable) {
        Conversation conversation = requireParticipant(conversationId, viewerId);
        messageRepository.markRead(conversation.getId(), viewerId, Instant.now());
        return messageRepository.findAllByConversationIdOrderByCreatedAtAsc(conversationId, pageable)
                .map(m -> MessageResponse.from(m, viewerId));
    }

    @Transactional
    MessageResponse reply(Long conversationId, Long senderId, String body) {
        Conversation conversation = requireParticipant(conversationId, senderId);
        Message message = appendMessage(conversation, senderId, body);
        return MessageResponse.from(message, senderId);
    }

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

    private Conversation requireParticipant(Long conversationId, Long dealerId) {
        Conversation conversation = conversationRepository.findByIdFetchingParticipants(conversationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Conversation not found"));
        if (!conversation.getBuyer().getId().equals(dealerId) && !conversation.getSeller().getId().equals(dealerId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not your conversation");
        }
        return conversation;
    }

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
