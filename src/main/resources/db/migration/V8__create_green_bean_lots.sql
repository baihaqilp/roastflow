CREATE TABLE green_bean_lots (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),

    processing_batch_id UUID NOT NULL,

    lot_code VARCHAR(50) NOT NULL,

    initial_weight_kg NUMERIC(15,3) NOT NULL,
    remaining_weight_kg NUMERIC(15,3) NOT NULL,

    hulling_date DATE NOT NULL,

    status VARCHAR(30) NOT NULL,

    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uk_green_bean_lots_lot_code
        UNIQUE (lot_code),

    -- One completed processing batch produces exactly one green bean lot.
    CONSTRAINT uk_green_bean_lots_processing_batch_id
        UNIQUE (processing_batch_id),

    CONSTRAINT fk_green_bean_lots_processing_batch
        FOREIGN KEY (processing_batch_id)
        REFERENCES processing_batches(id),

    CONSTRAINT chk_green_bean_lots_initial_weight
        CHECK (initial_weight_kg > 0),

    CONSTRAINT chk_green_bean_lots_remaining_weight
        CHECK (remaining_weight_kg >= 0),

    CONSTRAINT chk_green_bean_lots_remaining_not_exceed_initial
        CHECK (remaining_weight_kg <= initial_weight_kg)
);

-- processing_batch_id is already indexed by its UNIQUE constraint.

CREATE INDEX idx_green_bean_lots_status
    ON green_bean_lots (status);

CREATE INDEX idx_green_bean_lots_hulling_date
    ON green_bean_lots (hulling_date);
