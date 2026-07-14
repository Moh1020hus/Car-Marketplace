ALTER TABLE listings
    ADD COLUMN condition     VARCHAR(20),
    ADD COLUMN fuel_type     VARCHAR(20),
    ADD COLUMN transmission  VARCHAR(20),
    ADD COLUMN body_type     VARCHAR(20);

CREATE INDEX idx_listings_filters ON listings (condition, fuel_type, transmission, body_type);
