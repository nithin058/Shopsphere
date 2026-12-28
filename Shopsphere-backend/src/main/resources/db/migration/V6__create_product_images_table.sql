
CREATE TABLE product_images (
    id BIGINT NOT NULL AUTO_INCREMENT,

    image_url VARCHAR(1000) NOT NULL,

    cloudinary_public_id VARCHAR(255) NOT NULL,

    created_at DATETIME(6) NOT NULL,

    product_id BIGINT NOT NULL,

    PRIMARY KEY (id),

    UNIQUE KEY uk_product_images_cloudinary_public_id
        (cloudinary_public_id),

    CONSTRAINT fk_product_images_product
        FOREIGN KEY (product_id)
        REFERENCES products(id)
);
