ALTER TABLE saved_listings DROP CONSTRAINT saved_listings_listing_id_fkey;
ALTER TABLE saved_listings ADD CONSTRAINT saved_listings_listing_id_fkey
    FOREIGN KEY (listing_id) REFERENCES listings(id) ON DELETE CASCADE;

ALTER TABLE listing_images DROP CONSTRAINT listing_images_listing_id_fkey;
ALTER TABLE listing_images ADD CONSTRAINT listing_images_listing_id_fkey
    FOREIGN KEY (listing_id) REFERENCES listings(id) ON DELETE CASCADE;
