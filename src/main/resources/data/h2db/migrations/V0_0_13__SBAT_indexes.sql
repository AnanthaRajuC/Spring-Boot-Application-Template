-- Indexes for the columns that requests look rows up by.
CREATE INDEX example_person_created_by ON example_person (created_by);
CREATE INDEX sbat_auth_refresh_token_token ON sbat_auth_refresh_token (token);
CREATE INDEX sbat_auth_refresh_token_username ON sbat_auth_refresh_token (username);
CREATE INDEX sbat_auth_verification_token_token ON sbat_auth_verification_token (token);
