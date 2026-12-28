-- Security Phase 7: Hashed single-use OTPs and reset tokens for forgot-password recovery.
-- Raw OTPs and reset tokens are NEVER stored in plain text.

CREATE TABLE password_reset_otps (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id          BIGINT       NOT NULL,
    otp_salt         VARCHAR(32)  NOT NULL,
    otp_hash         CHAR(64)     NOT NULL,
    attempts         INT          NOT NULL DEFAULT 0,
    max_attempts     INT          NOT NULL DEFAULT 5,
    expires_at       DATETIME(6)  NOT NULL,
    verified_at      DATETIME(6)  NULL,
    reset_token_hash CHAR(64)     NULL,
    reset_expires_at DATETIME(6)  NULL,
    consumed_at      DATETIME(6)  NULL,
    created_at       DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uk_password_reset_token_hash UNIQUE (reset_token_hash),
    CONSTRAINT fk_password_reset_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE INDEX idx_password_reset_user_created ON password_reset_otps(user_id, created_at);
CREATE INDEX idx_password_reset_expires ON password_reset_otps(expires_at);
