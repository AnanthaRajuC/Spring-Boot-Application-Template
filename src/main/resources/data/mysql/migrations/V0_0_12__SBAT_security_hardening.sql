-- Usernames that can no longer be registered: those of deleted users, whose records are still filed under the name,
-- and the names the application itself writes into created_by.
CREATE TABLE sbat_auth_retired_username (
  username varchar(255) NOT NULL,
  PRIMARY KEY (username)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
INSERT INTO sbat_auth_retired_username (username) VALUES ('system'), ('installation'), ('anonymoususer');

-- Raised when a password changes, so that access tokens issued before are refused.
ALTER TABLE `user` ADD COLUMN token_version int NOT NULL DEFAULT 0;

-- Only a hash of each token is stored from here on. Sessions and verification links already issued keep working.
UPDATE sbat_auth_refresh_token SET token = SHA2(token, 256) WHERE token IS NOT NULL;
UPDATE sbat_auth_verification_token SET token = SHA2(token, 256) WHERE token IS NOT NULL;
