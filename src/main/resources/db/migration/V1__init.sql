CREATE TABLE dealers (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name            VARCHAR(200) NOT NULL,
    email           VARCHAR(255) NOT NULL,
    password_hash   VARCHAR(100) NOT NULL,
    phone           VARCHAR(30)  NOT NULL,
    city            VARCHAR(100) NOT NULL,
    subscription_tier VARCHAR(20) NOT NULL DEFAULT 'FREE',
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE UNIQUE INDEX idx_dealers_email ON dealers (lower(email));

CREATE TABLE listings (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    dealer_id       BIGINT NOT NULL REFERENCES dealers(id),
    make            VARCHAR(100) NOT NULL,
    model           VARCHAR(100) NOT NULL,
    year            INTEGER NOT NULL,
    price_usd       NUMERIC(12, 2) NOT NULL,
    mileage_km      INTEGER NOT NULL,
    city             VARCHAR(100) NOT NULL,
    description     TEXT,
    status          VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    is_boosted      BOOLEAN NOT NULL DEFAULT FALSE,
    boosted_until   TIMESTAMPTZ,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_listings_search ON listings (make, model, city, status);
CREATE INDEX idx_listings_dealer ON listings (dealer_id);
CREATE INDEX idx_listings_boosted ON listings (is_boosted, boosted_until);
