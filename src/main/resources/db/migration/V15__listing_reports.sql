CREATE TABLE listing_reports (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    listing_id      BIGINT NOT NULL REFERENCES listings(id) ON DELETE CASCADE,
    reporter_id     BIGINT NOT NULL REFERENCES dealers(id) ON DELETE CASCADE,
    reason          VARCHAR(20) NOT NULL,
    comment         VARCHAR(500),
    status          VARCHAR(20) NOT NULL DEFAULT 'OPEN',
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (reporter_id, listing_id),
    CONSTRAINT chk_listing_reports_reason
        CHECK (reason IN ('SCAM', 'WRONG_INFO', 'SOLD_ELSEWHERE', 'OTHER')),
    CONSTRAINT chk_listing_reports_status
        CHECK (status IN ('OPEN', 'RESOLVED', 'DISMISSED'))
);

CREATE INDEX idx_listing_reports_status ON listing_reports (status);
CREATE INDEX idx_listing_reports_listing ON listing_reports (listing_id);
