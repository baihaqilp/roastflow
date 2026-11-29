-- POS step 2 (ADR-031): roasted coffee packed into pieces of one product. Each run is a PACKAGED_COFFEE lot in the ledger.
CREATE TABLE packaging_runs (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),

    code VARCHAR(50) NOT NULL,
    product_id UUID NOT NULL,
    roasted_coffee_lot_id UUID NOT NULL,
    packed_date DATE NOT NULL,
    pcs INTEGER NOT NULL,
    remaining_pcs INTEGER NOT NULL,
    -- pcs x the product's net weight, stored because a CHECK cannot read the products table.
    packed_weight_kg NUMERIC(15,3) NOT NULL,
    roasted_used_kg NUMERIC(15,3) NOT NULL,
    status VARCHAR(20) NOT NULL,

    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by UUID,

    CONSTRAINT fk_packaging_runs_product
        FOREIGN KEY (product_id) REFERENCES products (id),

    CONSTRAINT fk_packaging_runs_roasted_coffee_lot
        FOREIGN KEY (roasted_coffee_lot_id) REFERENCES roasted_coffee_lots (id),

    CONSTRAINT fk_packaging_runs_created_by
        FOREIGN KEY (created_by) REFERENCES users (id),

    CONSTRAINT chk_packaging_runs_pcs
        CHECK (pcs > 0 AND remaining_pcs >= 0 AND remaining_pcs <= pcs),

    CONSTRAINT chk_packaging_runs_weights
        CHECK (packed_weight_kg > 0 AND roasted_used_kg >= packed_weight_kg),

    CONSTRAINT chk_packaging_runs_status
        CHECK (status IN ('AVAILABLE', 'DEPLETED'))
);

CREATE UNIQUE INDEX uk_packaging_runs_code_ci
    ON packaging_runs (lower(code));

CREATE INDEX idx_packaging_runs_product_id
    ON packaging_runs (product_id);

CREATE INDEX idx_packaging_runs_roasted_coffee_lot_id
    ON packaging_runs (roasted_coffee_lot_id);
