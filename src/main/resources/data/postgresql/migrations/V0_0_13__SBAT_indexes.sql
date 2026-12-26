-- Indexes for the columns that requests look rows up by.
CREATE INDEX example_person_created_by ON example_person (created_by);
CREATE INDEX sbat_auth_refresh_token_token ON sbat_auth_refresh_token (token);
CREATE INDEX sbat_auth_refresh_token_username ON sbat_auth_refresh_token (username);
CREATE INDEX sbat_auth_verification_token_token ON sbat_auth_verification_token (token);

-- MySQL and H2 index foreign key columns on their own, PostgreSQL does not.
CREATE INDEX sbat_auth_permission_role_role_id ON sbat_auth_permission_role (role_id);
CREATE INDEX sbat_auth_permission_role_permission_id ON sbat_auth_permission_role (permission_id);
CREATE INDEX sbat_auth_role_user_user_id ON sbat_auth_role_user (user_id);
CREATE INDEX sbat_auth_role_user_role_id ON sbat_auth_role_user (role_id);
CREATE INDEX sbat_auth_verification_token_user_id ON sbat_auth_verification_token (user_id);
CREATE INDEX sbat_auth_password_reset_token_user_id ON sbat_auth_password_reset_token (user_id);
CREATE INDEX example_address_geo_id ON example_address (geo_id);
CREATE INDEX example_person_address_id ON example_person (address_id);
