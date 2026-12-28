CREATE TABLE products (
    id BIGINT NOT NULL AUTO_INCREMENT,
    vendor_id BIGINT NOT NULL,
    category_id BIGINT NOT NULL,

    name VARCHAR(150) NOT NULL,
    sku VARCHAR(50) NOT NULL,
    description VARCHAR(1000),
    price DECIMAL(12,2) NOT NULL,

    status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',

    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT pk_products PRIMARY KEY (id),

    CONSTRAINT uk_products_sku UNIQUE (sku),

    CONSTRAINT fk_products_vendor
        FOREIGN KEY (vendor_id) REFERENCES vendors(id),

    CONSTRAINT fk_products_category
        FOREIGN KEY (category_id) REFERENCES categories(id),

    CONSTRAINT chk_products_price CHECK (price > 0),

    CONSTRAINT chk_products_status
        CHECK (status IN ('DRAFT', 'ACTIVE', 'INACTIVE')),

    INDEX idx_products_vendor_id (vendor_id),
    INDEX idx_products_category_id (category_id),
    INDEX idx_products_status (status)
);