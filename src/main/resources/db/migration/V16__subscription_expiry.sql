-- Paid tiers now carry an expiry set by an administrator after a manual payment
-- (cash/hawala/wallet). NULL means no expiry: normal for FREE, admin-granted
-- indefinite for paid tiers.
ALTER TABLE dealers ADD COLUMN subscription_expires_at TIMESTAMPTZ;
