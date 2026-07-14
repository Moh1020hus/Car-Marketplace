CREATE TABLE search_history (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    dealer_id   BIGINT NOT NULL REFERENCES dealers(id) ON DELETE CASCADE,
    city        VARCHAR(100),
    min_price   NUMERIC(12, 2),
    max_price   NUMERIC(12, 2),
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_search_history_dealer ON search_history (dealer_id, created_at DESC);
