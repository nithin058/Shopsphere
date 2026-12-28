
CREATE TABLE inventory (

    id BIGINT NOT NULL AUTO_INCREMENT,

    product_id BIGINT NOT NULL,

    available_quantity INT NOT NULL DEFAULT 0,

    low_stock_threshold INT NOT NULL DEFAULT 5,

    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP,

    CONSTRAINT pk_inventory
        PRIMARY KEY (id),

    CONSTRAINT uk_inventory_product
        UNIQUE (product_id),

    CONSTRAINT fk_inventory_product
        FOREIGN KEY (product_id)
        REFERENCES products(id),

    CONSTRAINT chk_inventory_quantity
        CHECK (available_quantity >= 0),

    CONSTRAINT chk_inventory_threshold
        CHECK (low_stock_threshold >= 0)

);
