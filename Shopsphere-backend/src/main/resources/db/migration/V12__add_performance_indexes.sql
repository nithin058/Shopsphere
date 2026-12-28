-- Performance indexes based on EXPLAIN analysis of product listing, sorting, and thumbnail queries.
-- Non-destructive migration: preserves all existing tables, records, and V1-V11 migration history.

CREATE INDEX idx_products_status_created_id
    ON products (status, created_at DESC, id ASC);

CREATE INDEX idx_products_created_id
    ON products (created_at DESC, id ASC);

CREATE INDEX idx_product_images_product_created_id
    ON product_images (product_id, created_at, id);
