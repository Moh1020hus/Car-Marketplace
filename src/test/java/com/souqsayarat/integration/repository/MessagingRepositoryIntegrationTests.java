package com.souqsayarat.integration.repository;

import com.souqsayarat.dealer.Dealer;
import com.souqsayarat.dealer.DealerRepository;
import com.souqsayarat.listing.Listing;
import com.souqsayarat.listing.ListingRepository;
import com.souqsayarat.messaging.Conversation;
import com.souqsayarat.messaging.ConversationRepository;
import com.souqsayarat.messaging.Message;
import com.souqsayarat.messaging.MessageRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

import static com.souqsayarat.support.TestFixtures.conversation;
import static com.souqsayarat.support.TestFixtures.dealer;
import static com.souqsayarat.support.TestFixtures.listing;
import static com.souqsayarat.support.TestFixtures.message;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = "storage.s3.auto-create-bucket=false")
@Transactional
class MessagingRepositoryIntegrationTests {

    @Autowired
    private DealerRepository dealerRepository;

    @Autowired
    private ListingRepository listingRepository;

    @Autowired
    private ConversationRepository conversationRepository;

    @Autowired
    private MessageRepository messageRepository;

    @Autowired
    private EntityManager entityManager;

    /**
     * Verifies that unread aggregation counts only incoming unread messages for the viewer.
     */
    @Test
    void countsOnlyUnreadIncomingMessages() {
        Conversation savedConversation = persistConversation("unread");
        Dealer buyer = savedConversation.getBuyer();
        Dealer seller = savedConversation.getSeller();
        Message readIncoming = message(savedConversation, seller, "Already read");
        readIncoming.setReadAt(Instant.now());
        messageRepository.save(message(savedConversation, seller, "Unread incoming"));
        messageRepository.save(message(savedConversation, buyer, "Outgoing"));
        messageRepository.saveAndFlush(readIncoming);

        List<MessageRepository.UnreadCount> counts = messageRepository.countUnreadByConversation(
                List.of(savedConversation.getId()), buyer.getId());

        assertThat(counts).singleElement().satisfies(count -> {
            assertThat(count.getConversationId()).isEqualTo(savedConversation.getId());
            assertThat(count.getUnread()).isEqualTo(1);
        });
    }

    /**
     * Verifies that marking a conversation read updates only messages sent by the other participant.
     */
    @Test
    void marksOnlyIncomingMessagesAsRead() {
        Conversation savedConversation = persistConversation("read");
        Dealer buyer = savedConversation.getBuyer();
        Message incoming = messageRepository.save(message(savedConversation, savedConversation.getSeller(), "Incoming"));
        Message outgoing = messageRepository.saveAndFlush(message(savedConversation, buyer, "Outgoing"));

        assertThat(messageRepository.markRead(savedConversation.getId(), buyer.getId(), Instant.now())).isEqualTo(1);
        entityManager.clear();

        assertThat(messageRepository.findById(incoming.getId()).orElseThrow().getReadAt()).isNotNull();
        assertThat(messageRepository.findById(outgoing.getId()).orElseThrow().getReadAt()).isNull();
    }

    /**
     * Persists a complete conversation graph for repository query tests.
     *
     * @param suffix unique email and make suffix
     * @return persisted conversation
     */
    private Conversation persistConversation(String suffix) {
        Dealer seller = dealerRepository.save(dealer("seller-" + suffix + "@example.com"));
        Dealer buyer = dealerRepository.save(dealer("buyer-" + suffix + "@example.com"));
        Listing savedListing = listingRepository.save(listing(seller, "Make-" + suffix));
        return conversationRepository.saveAndFlush(conversation(savedListing, buyer, seller));
    }
}
