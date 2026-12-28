
CREATE TABLE orders (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    order_number VARCHAR(50) NOT NULL,
    idempotency_key VARCHAR(100),

    subtotal DECIMAL(12,2) NOT NULL,
    shipping_fee DECIMAL(12,2) NOT NULL DEFAULT 0,
    tax_amount DECIMAL(12,2) NOT NULL DEFAULT 0,
    discount_amount DECIMAL(12,2) NOT NULL DEFAULT 0,
    total_amount DECIMAL(12,2) NOT NULL,

    order_status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    payment_status VARCHAR(30) NOT NULL DEFAULT 'PENDING',

    shipping_name VARCHAR(100) NOT NULL,
    shipping_phone VARCHAR(20) NOT NULL,
    shipping_address VARCHAR(500) NOT NULL,
    shipping_city VARCHAR(100) NOT NULL,
    shipping_postal_code VARCHAR(10) NOT NULL,

    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT pk_orders PRIMARY KEY (id),
    CONSTRAINT uk_orders_number UNIQUE (order_number),
    CONSTRAINT uk_orders_idempotency UNIQUE (idempotency_key),
    CONSTRAINT fk_orders_user FOREIGN KEY (user_id)
        REFERENCES users(id),

    CONSTRAINT chk_orders_amounts CHECK (
        subtotal >= 0 AND shipping_fee >= 0
        AND tax_amount >= 0 AND discount_amount >= 0
        AND total_amount >= 0
    ),

    INDEX idx_orders_user_created (user_id, created_at)
);

CREATE TABLE vendor_orders (
    id BIGINT NOT NULL AUTO_INCREMENT,
    order_id BIGINT NOT NULL,
    vendor_id BIGINT NOT NULL,

    subtotal DECIMAL(12,2) NOT NULL,
    vendor_order_status VARCHAR(30) NOT NULL DEFAULT 'PENDING',

    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT pk_vendor_orders PRIMARY KEY (id),

    CONSTRAINT uk_order_vendor UNIQUE (order_id, vendor_id),

    CONSTRAINT fk_vendor_orders_order FOREIGN KEY (order_id)
        REFERENCES orders(id),

    CONSTRAINT fk_vendor_orders_vendor FOREIGN KEY (vendor_id)
        REFERENCES vendors(id),

    INDEX idx_vendor_orders_vendor_status
        (vendor_id, vendor_order_status)
);

CREATE TABLE order_items (
    id BIGINT NOT NULL AUTO_INCREMENT,
    vendor_order_id BIGINT NOT NULL,
    product_id BIGINT NOT NULL,

    product_name VARCHAR(150) NOT NULL,
    sku VARCHAR(100) NOT NULL,

    unit_price DECIMAL(12,2) NOT NULL,
    quantity INT NOT NULL,
    line_total DECIMAL(12,2) NOT NULL,

    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_order_items PRIMARY KEY (id),

    CONSTRAINT fk_order_items_vendor_order
        FOREIGN KEY (vendor_order_id)
        REFERENCES vendor_orders(id),

    CONSTRAINT fk_order_items_product
        FOREIGN KEY (product_id)
        REFERENCES products(id),

    CONSTRAINT chk_order_item_quantity CHECK (quantity > 0),
    CONSTRAINT chk_order_item_price CHECK (unit_price >= 0),
    CONSTRAINT chk_order_item_total CHECK (line_total >= 0),

    INDEX idx_order_items_product (product_id)
);
