-- Security Phase 1: Add nullable password_hash to users, expand role CHECK to include VENDOR,
-- and link vendors to owning users via nullable unique FK (preserves all existing seeded data).

ALTER TABLE users
    ADD COLUMN password_hash VARCHAR(255) NULL AFTER email;

ALTER TABLE users
    DROP CHECK chk_users_role;

ALTER TABLE users
    ADD CONSTRAINT chk_users_role
        CHECK (role IN ('CUSTOMER', 'VENDOR', 'ADMIN'));

ALTER TABLE vendors
    ADD COLUMN user_id BIGINT NULL AFTER id,
    ADD CONSTRAINT uk_vendors_user UNIQUE (user_id),
    ADD CONSTRAINT fk_vendors_user
        FOREIGN KEY (user_id) REFERENCES users(id);
