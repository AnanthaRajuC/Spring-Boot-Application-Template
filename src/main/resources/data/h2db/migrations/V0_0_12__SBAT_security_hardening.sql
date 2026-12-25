-- Usernames that can not be registered. Without an expiry date: those of deleted users, whose records are still filed
-- under the name, and the names the application itself writes into created_by. With one: names held for a sign-up with
-- an e-mail address that already has an account, for as long as an unverified account would have kept them.
CREATE TABLE sbat_auth_reserved_username (
  username varchar(255) PRIMARY KEY,
  expiry_date timestamp with time zone,
  email_hash varchar(64)
);
INSERT INTO sbat_auth_reserved_username (username) VALUES ('system'), ('installation'), ('anonymoususer');

-- Raised when a password changes, so that access tokens issued before are refused.
ALTER TABLE `user` ADD COLUMN token_version int NOT NULL DEFAULT 0;

-- A refresh token is refused once the password changed after the sign in it comes from.
ALTER TABLE sbat_auth_refresh_token ADD COLUMN token_version int NOT NULL DEFAULT 0;

-- Only a hash of each token is stored from here on. Sessions and verification links already issued keep working.
UPDATE sbat_auth_refresh_token SET token = LOWER(RAWTOHEX(HASH('SHA-256', STRINGTOUTF8(token)))) WHERE token IS NOT NULL;
UPDATE sbat_auth_verification_token SET token = LOWER(RAWTOHEX(HASH('SHA-256', STRINGTOUTF8(token)))) WHERE token IS NOT NULL;
