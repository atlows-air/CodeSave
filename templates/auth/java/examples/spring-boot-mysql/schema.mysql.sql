-- Run only with explicit approval, in the selected local MySQL 8 database.
-- If either table already exists, inspect the existing schema before proceeding.
CREATE TABLE codesave_auth_user (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    username VARCHAR(24) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    salt BINARY(16) NOT NULL,
    password_hash BINARY(32) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uq_codesave_auth_username (username)
) ENGINE=InnoDB;

CREATE TABLE codesave_auth_session (
    token_hash BINARY(32) NOT NULL,
    user_id BIGINT UNSIGNED NOT NULL,
    expires_at BIGINT NOT NULL,
    PRIMARY KEY (token_hash),
    KEY ix_codesave_auth_expiration (expires_at),
    CONSTRAINT fk_codesave_auth_user FOREIGN KEY (user_id)
        REFERENCES codesave_auth_user (id) ON DELETE CASCADE
) ENGINE=InnoDB;
