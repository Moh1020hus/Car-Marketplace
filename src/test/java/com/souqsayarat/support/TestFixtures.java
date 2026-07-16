package com.souqsayarat.support;

import com.souqsayarat.dealer.AuthProvider;
import com.souqsayarat.dealer.Dealer;
import com.souqsayarat.listing.BodyType;
import com.souqsayarat.listing.Condition;
import com.souqsayarat.listing.FuelType;
import com.souqsayarat.listing.Listing;
import com.souqsayarat.listing.Transmission;
import com.souqsayarat.messaging.Conversation;
import com.souqsayarat.messaging.Message;
import com.souqsayarat.saved.SavedListing;

import java.math.BigDecimal;

public final class TestFixtures {

    /**
     * Prevents construction because the class only exposes deterministic test-data factories.
     */
    private TestFixtures() {
    }

    /**
     * Creates a complete local dealer suitable for persistence and authenticated test scenarios.
     *
     * @param email unique dealer email
     * @return unsaved dealer fixture
     */
    public static Dealer dealer(String email) {
        Dealer dealer = new Dealer();
        dealer.setName("Test Dealer");
        dealer.setEmail(email);
        dealer.setPasswordHash("test-password-hash");
        dealer.setPhone("+963944000000");
        dealer.setCity("Damascus");
        dealer.setAuthProvider(AuthProvider.LOCAL);
        dealer.setEmailVerified(true);
        return dealer;
    }

    /**
     * Creates an active vehicle listing owned by the supplied dealer.
     *
     * @param dealer persisted owner
     * @param make vehicle make used to distinguish fixtures
     * @return unsaved listing fixture
     */
    public static Listing listing(Dealer dealer, String make) {
        Listing listing = new Listing();
        listing.setDealer(dealer);
        listing.setMake(make);
        listing.setModel("Test Model");
        listing.setYear(2022);
        listing.setPriceUsd(new BigDecimal("12500.00"));
        listing.setMileageKm(45000);
        listing.setCity("Damascus");
        listing.setDescription("Integration test listing");
        listing.setCondition(Condition.USED);
        listing.setFuelType(FuelType.PETROL);
        listing.setTransmission(Transmission.AUTOMATIC);
        listing.setBodyType(BodyType.SEDAN);
        return listing;
    }

    /**
     * Creates a buyer/seller conversation for a listing.
     *
     * @param listing persisted listing
     * @param buyer persisted buyer
     * @param seller persisted seller
     * @return unsaved conversation fixture
     */
    public static Conversation conversation(Listing listing, Dealer buyer, Dealer seller) {
        Conversation conversation = new Conversation();
        conversation.setListing(listing);
        conversation.setBuyer(buyer);
        conversation.setSeller(seller);
        conversation.setLastMessagePreview("Hello");
        return conversation;
    }

    /**
     * Creates a message associated with a persisted conversation and sender.
     *
     * @param conversation persisted conversation
     * @param sender persisted sender
     * @param body message body
     * @return unsaved message fixture
     */
    public static Message message(Conversation conversation, Dealer sender, String body) {
        Message message = new Message();
        message.setConversation(conversation);
        message.setSender(sender);
        message.setBody(body);
        return message;
    }

    /**
     * Creates a saved-listing relationship between a dealer and listing.
     *
     * @param dealer persisted dealer
     * @param listing persisted listing
     * @return unsaved saved-listing fixture
     */
    public static SavedListing savedListing(Dealer dealer, Listing listing) {
        SavedListing savedListing = new SavedListing();
        savedListing.setDealer(dealer);
        savedListing.setListing(listing);
        return savedListing;
    }
}
