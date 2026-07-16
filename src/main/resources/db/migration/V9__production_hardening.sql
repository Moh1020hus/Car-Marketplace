ALTER TABLE search_history ADD COLUMN make VARCHAR(100);

ALTER TABLE dealers ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE listings ADD COLUMN version BIGINT NOT NULL DEFAULT 0;

ALTER TABLE dealers ADD CONSTRAINT chk_dealers_auth_provider
    CHECK (auth_provider IN ('LOCAL', 'GOOGLE'));
ALTER TABLE dealers ADD CONSTRAINT chk_dealers_subscription_tier
    CHECK (subscription_tier IN ('FREE', 'BASIC', 'PREMIUM'));
ALTER TABLE dealers ADD CONSTRAINT chk_dealers_auth_identity
    CHECK (
        (auth_provider = 'LOCAL' AND password_hash IS NOT NULL)
        OR (auth_provider = 'GOOGLE' AND google_sub IS NOT NULL)
    );

ALTER TABLE listings ADD CONSTRAINT chk_listings_year
    CHECK (year BETWEEN 1950 AND 2100);
ALTER TABLE listings ADD CONSTRAINT chk_listings_price
    CHECK (price_usd > 0);
ALTER TABLE listings ADD CONSTRAINT chk_listings_mileage
    CHECK (mileage_km >= 0);
ALTER TABLE listings ADD CONSTRAINT chk_listings_status
    CHECK (status IN ('ACTIVE', 'SOLD', 'EXPIRED'));
ALTER TABLE listings ADD CONSTRAINT chk_listings_boost
    CHECK (is_boosted = FALSE OR boosted_until IS NOT NULL);

ALTER TABLE listing_images ADD CONSTRAINT chk_listing_images_sort_order
    CHECK (sort_order BETWEEN 0 AND 9);
ALTER TABLE listing_images ADD CONSTRAINT uq_listing_images_order
    UNIQUE (listing_id, sort_order);

ALTER TABLE messages ADD CONSTRAINT chk_messages_body
    CHECK (char_length(trim(body)) BETWEEN 1 AND 2000);

ALTER TABLE search_history ADD CONSTRAINT chk_search_history_prices
    CHECK (
        (min_price IS NULL OR min_price >= 0)
        AND (max_price IS NULL OR max_price >= 0)
        AND (min_price IS NULL OR max_price IS NULL OR min_price <= max_price)
    );

CREATE INDEX idx_listings_active_normalized_search
    ON listings (lower(make), lower(model), lower(city), created_at DESC)
    WHERE status = 'ACTIVE';
