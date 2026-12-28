-- Security Phase 8: Support Google OAuth2 identity linking safely.
-- Preserves all existing password-based LOCAL accounts (oauth_subject = NULL).
-- Prevents linking the same Google subject ID to multiple ShopSphere users.

ALTER TABLE users
    ADD COLUMN auth_provider VARCHAR(20)  NOT NULL DEFAULT 'LOCAL' AFTER role,
    ADD COLUMN oauth_subject VARCHAR(191) NULL AFTER auth_provider,
    ADD CONSTRAINT uk_users_oauth_subject UNIQUE (oauth_subject);
