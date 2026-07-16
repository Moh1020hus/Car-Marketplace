-- Account deletion removes the dealer row; these constraints let dependent rows
-- follow automatically. Listing-scoped cascades (images, saved listings, and
-- conversations about a listing) already exist from V4 and V5.

ALTER TABLE saved_listings DROP CONSTRAINT saved_listings_dealer_id_fkey;
ALTER TABLE saved_listings ADD CONSTRAINT saved_listings_dealer_id_fkey
    FOREIGN KEY (dealer_id) REFERENCES dealers(id) ON DELETE CASCADE;

ALTER TABLE conversations DROP CONSTRAINT conversations_buyer_id_fkey;
ALTER TABLE conversations ADD CONSTRAINT conversations_buyer_id_fkey
    FOREIGN KEY (buyer_id) REFERENCES dealers(id) ON DELETE CASCADE;

ALTER TABLE conversations DROP CONSTRAINT conversations_seller_id_fkey;
ALTER TABLE conversations ADD CONSTRAINT conversations_seller_id_fkey
    FOREIGN KEY (seller_id) REFERENCES dealers(id) ON DELETE CASCADE;

ALTER TABLE messages DROP CONSTRAINT messages_sender_id_fkey;
ALTER TABLE messages ADD CONSTRAINT messages_sender_id_fkey
    FOREIGN KEY (sender_id) REFERENCES dealers(id) ON DELETE CASCADE;
