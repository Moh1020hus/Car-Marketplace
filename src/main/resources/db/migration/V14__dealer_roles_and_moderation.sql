ALTER TABLE dealers
    ADD COLUMN role VARCHAR(20) NOT NULL DEFAULT 'DEALER',
    ADD COLUMN banned_at TIMESTAMPTZ;

ALTER TABLE dealers ADD CONSTRAINT chk_dealers_role
    CHECK (role IN ('DEALER', 'ADMIN'));

ALTER TABLE listings DROP CONSTRAINT chk_listings_status;
ALTER TABLE listings ADD CONSTRAINT chk_listings_status
    CHECK (status IN ('ACTIVE', 'SOLD', 'EXPIRED', 'REMOVED'));
