-- Google Sign-In support: dealers can be created via Google (no local password),
-- so password/phone/city become optional and we track the auth provider + Google id.

ALTER TABLE dealers ALTER COLUMN password_hash DROP NOT NULL;
ALTER TABLE dealers ALTER COLUMN phone DROP NOT NULL;
ALTER TABLE dealers ALTER COLUMN city DROP NOT NULL;

ALTER TABLE dealers ADD COLUMN google_sub VARCHAR(255);
ALTER TABLE dealers ADD COLUMN auth_provider VARCHAR(20) NOT NULL DEFAULT 'LOCAL';

-- Postgres allows multiple NULLs under a UNIQUE constraint, so local accounts
-- (google_sub = NULL) are unaffected; Google accounts get a unique sub.
ALTER TABLE dealers ADD CONSTRAINT uq_dealers_google_sub UNIQUE (google_sub);
