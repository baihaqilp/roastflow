-- POS step 1 (ADR-031): a cashier role, packaged products with a price per piece, and a sale price per kg for loose lots.
ALTER TABLE users DROP CONSTRAINT chk_users_role;
ALTER TABLE users ADD CONSTRAINT chk_users_role
    CHECK (role IN ('OWNER', 'PROCESSING_OPERATOR', 'ROASTING_OPERATOR', 'CASHIER'));

CREATE TABLE products (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),

    name VARCHAR(100) NOT NULL,
    net_weight_g INTEGER NOT NULL,
    grind VARCHAR(10) NOT NULL,
    price NUMERIC(15,2) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,

    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by UUID,

    CONSTRAINT fk_products_created_by
        FOREIGN KEY (created_by) REFERENCES users (id),

    CONSTRAINT chk_products_net_weight_g
        CHECK (net_weight_g > 0),

    CONSTRAINT chk_products_grind
        CHECK (grind IN ('BEAN', 'GROUND')),

    CONSTRAINT chk_products_price
        CHECK (price > 0)
);

CREATE UNIQUE INDEX uk_products_name_ci
    ON products (lower(name));

-- Exactly one lot per row; a lot without a row cannot be sold loose.
CREATE TABLE bulk_prices (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),

    green_bean_lot_id UUID,
    roasted_coffee_lot_id UUID,
    price_per_kg NUMERIC(15,2) NOT NULL,

    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by UUID,

    CONSTRAINT fk_bulk_prices_green_bean_lot
        FOREIGN KEY (green_bean_lot_id) REFERENCES green_bean_lots (id),

    CONSTRAINT fk_bulk_prices_roasted_coffee_lot
        FOREIGN KEY (roasted_coffee_lot_id) REFERENCES roasted_coffee_lots (id),

    CONSTRAINT fk_bulk_prices_updated_by
        FOREIGN KEY (updated_by) REFERENCES users (id),

    CONSTRAINT uk_bulk_prices_green_bean_lot_id
        UNIQUE (green_bean_lot_id),

    CONSTRAINT uk_bulk_prices_roasted_coffee_lot_id
        UNIQUE (roasted_coffee_lot_id),

    CONSTRAINT chk_bulk_prices_single_lot
        CHECK ((green_bean_lot_id IS NULL) <> (roasted_coffee_lot_id IS NULL)),

    CONSTRAINT chk_bulk_prices_price_per_kg
        CHECK (price_per_kg > 0)
);

ALTER TABLE code_formats DROP CONSTRAINT chk_code_formats_code_type;
ALTER TABLE code_formats ADD CONSTRAINT chk_code_formats_code_type
    CHECK (code_type IN ('CHERRY_LOT', 'PROCESSING_BATCH', 'GREEN_BEAN_LOT',
                         'SORTED_GOOD', 'SORTED_DEFECT', 'ROASTING_BATCH',
                         'PACKAGING_RUN', 'SALE'));

INSERT INTO code_formats (code_type, pattern) VALUES
    ('PACKAGING_RUN', 'PK-{YYYY}-{SEQ:4}'),
    ('SALE', 'INV-{YYYY}-{SEQ:5}');
