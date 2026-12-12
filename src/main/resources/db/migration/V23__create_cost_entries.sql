-- Costing (ADR-033): extra costs per processing or roasting batch, and the packaging material cost of each product piece.
CREATE TABLE cost_entries (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),

    -- No FK: the target lives in processing_batches or roasting_batches, like the ledger's lot_id; existence is checked on input.
    target_type VARCHAR(30) NOT NULL,
    target_id UUID NOT NULL,
    category VARCHAR(20) NOT NULL,
    amount NUMERIC(15,2) NOT NULL,
    notes VARCHAR(500),

    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by UUID,

    CONSTRAINT fk_cost_entries_created_by
        FOREIGN KEY (created_by) REFERENCES users (id),

    CONSTRAINT chk_cost_entries_target_type
        CHECK (target_type IN ('PROCESSING_BATCH', 'ROASTING_BATCH')),

    CONSTRAINT chk_cost_entries_category
        CHECK (category IN ('LABOR', 'ENERGY', 'OTHER')),

    CONSTRAINT chk_cost_entries_amount
        CHECK (amount > 0)
);

CREATE INDEX idx_cost_entries_target
    ON cost_entries (target_type, target_id);

ALTER TABLE products
    ADD COLUMN packaging_cost_per_pcs NUMERIC(15,2) NOT NULL DEFAULT 0,
    ADD CONSTRAINT chk_products_packaging_cost_per_pcs CHECK (packaging_cost_per_pcs >= 0);
