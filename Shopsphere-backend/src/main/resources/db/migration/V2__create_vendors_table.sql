
CREATE TABLE vendors (
    id BIGINT NOT NULL AUTO_INCREMENT,
    business_name VARCHAR(150) NOT NULL,
    email VARCHAR(150) NOT NULL,
    phone VARCHAR(15) NOT NULL,
    description VARCHAR(500),
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    
    CONSTRAINT pk_vendors PRIMARY KEY (id),
    CONSTRAINT uk_vendors_email UNIQUE (email),
    CONSTRAINT chk_vendors_status
        CHECK (status IN ('PENDING', 'ACTIVE', 'SUSPENDED'))
);
