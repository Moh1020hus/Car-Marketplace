CREATE TABLE saved_listings (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    dealer_id       BIGINT NOT NULL REFERENCES dealers(id),
    listing_id      BIGINT NOT NULL REFERENCES listings(id),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (dealer_id, listing_id)
);

CREATE INDEX idx_saved_listings_dealer ON saved_listings (dealer_id);
