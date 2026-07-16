ALTER TABLE dealers
    ADD COLUMN email_verified BOOLEAN NOT NULL DEFAULT FALSE;

-- Accounts created before this feature are grandfathered in to avoid locking out
-- existing users. New local accounts retain the FALSE default until code confirmation.
UPDATE dealers SET email_verified = TRUE;
