-- Tokens of the "forgot password" e-mails. Only a hash of each token is stored.
CREATE TABLE sbat_auth_password_reset_token (
  id bigint AUTO_INCREMENT PRIMARY KEY,
  created_by varchar(255) NOT NULL,
  created_date datetime(6),
  last_modified_by varchar(255) NOT NULL,
  last_modified_date datetime(6),
  token_hash varchar(64) NOT NULL UNIQUE,
  expiry_date datetime(6) NOT NULL,
  user_id bigint NOT NULL,
  FOREIGN KEY (user_id) REFERENCES `user` (id) ON DELETE CASCADE
);
