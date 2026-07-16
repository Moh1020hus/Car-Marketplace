-- Boosting a listing now consumes one credit. Credits arrive from monthly tier
-- grants (applied by the subscription scheduler) or from manual admin grants
-- after an out-of-band payment. The grant timestamp prevents double-granting
-- within one 30-day window.
ALTER TABLE dealers
    ADD COLUMN boost_credits INT NOT NULL DEFAULT 0,
    ADD COLUMN boost_credits_granted_at TIMESTAMPTZ;

ALTER TABLE dealers ADD CONSTRAINT chk_dealers_boost_credits
    CHECK (boost_credits >= 0);
