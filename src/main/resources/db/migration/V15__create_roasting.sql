-- One roast uses one GOOD green bean lot (no blends yet) and yields one roasted coffee lot.
CREATE TABLE roasting_batches (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),

    batch_code VARCHAR(50) NOT NULL,
    green_bean_lot_id UUID NOT NULL,
    roast_date DATE NOT NULL,
    input_weight_kg NUMERIC(15,3) NOT NULL,
    output_weight_kg NUMERIC(15,3) NOT NULL,
    roast_level VARCHAR(20) NOT NULL,
    profile_notes VARCHAR(500),

    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uk_roasting_batches_batch_code
        UNIQUE (batch_code),

    CONSTRAINT fk_roasting_batches_green_bean_lot
        FOREIGN KEY (green_bean_lot_id) REFERENCES green_bean_lots (id),

    CONSTRAINT chk_roasting_batches_input_weight
        CHECK (input_weight_kg > 0),

    -- Roasting always loses moisture, so output must be positive and lighter than the input.
    CONSTRAINT chk_roasting_batches_output_weight
        CHECK (output_weight_kg > 0 AND output_weight_kg < input_weight_kg),

    CONSTRAINT chk_roasting_batches_roast_level
        CHECK (roast_level IN ('LIGHT', 'MEDIUM_LIGHT', 'MEDIUM', 'MEDIUM_DARK', 'DARK'))
);

CREATE UNIQUE INDEX uk_roasting_batches_batch_code_ci
    ON roasting_batches (lower(batch_code));

CREATE INDEX idx_roasting_batches_green_bean_lot_id
    ON roasting_batches (green_bean_lot_id);

CREATE TABLE roasted_coffee_lots (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),

    roasting_batch_id UUID NOT NULL,
    initial_weight_kg NUMERIC(15,3) NOT NULL,
    remaining_weight_kg NUMERIC(15,3) NOT NULL,
    status VARCHAR(20) NOT NULL,

    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uk_roasted_coffee_lots_roasting_batch_id
        UNIQUE (roasting_batch_id),

    CONSTRAINT fk_roasted_coffee_lots_roasting_batch
        FOREIGN KEY (roasting_batch_id) REFERENCES roasting_batches (id),

    CONSTRAINT chk_roasted_coffee_lots_initial_weight
        CHECK (initial_weight_kg > 0),

    CONSTRAINT chk_roasted_coffee_lots_remaining_weight
        CHECK (remaining_weight_kg >= 0 AND remaining_weight_kg <= initial_weight_kg),

    CONSTRAINT chk_roasted_coffee_lots_status
        CHECK (status IN ('AVAILABLE', 'DEPLETED'))
);
