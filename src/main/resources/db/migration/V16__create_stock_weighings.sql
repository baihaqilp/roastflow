-- Re-weighing a lot records what the scale showed; any difference becomes an ADJUSTMENT_IN/OUT ledger entry.
CREATE TABLE green_bean_weighings (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),

    green_bean_lot_id UUID NOT NULL,
    weighed_date DATE NOT NULL,
    recorded_weight_kg NUMERIC(15,3) NOT NULL,
    measured_weight_kg NUMERIC(15,3) NOT NULL,
    reason VARCHAR(20) NOT NULL,
    notes VARCHAR(500),

    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_green_bean_weighings_lot
        FOREIGN KEY (green_bean_lot_id) REFERENCES green_bean_lots (id),

    CONSTRAINT chk_green_bean_weighings_weights
        CHECK (recorded_weight_kg >= 0 AND measured_weight_kg >= 0),

    CONSTRAINT chk_green_bean_weighings_reason
        CHECK (reason IN ('MOISTURE_LOSS', 'SPILLAGE', 'INPUT_ERROR', 'OTHER'))
);

CREATE INDEX idx_green_bean_weighings_lot_id
    ON green_bean_weighings (green_bean_lot_id);

CREATE TABLE roasted_coffee_weighings (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),

    roasted_coffee_lot_id UUID NOT NULL,
    weighed_date DATE NOT NULL,
    recorded_weight_kg NUMERIC(15,3) NOT NULL,
    measured_weight_kg NUMERIC(15,3) NOT NULL,
    reason VARCHAR(20) NOT NULL,
    notes VARCHAR(500),

    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_roasted_coffee_weighings_lot
        FOREIGN KEY (roasted_coffee_lot_id) REFERENCES roasted_coffee_lots (id),

    CONSTRAINT chk_roasted_coffee_weighings_weights
        CHECK (recorded_weight_kg >= 0 AND measured_weight_kg >= 0),

    CONSTRAINT chk_roasted_coffee_weighings_reason
        CHECK (reason IN ('MOISTURE_LOSS', 'SPILLAGE', 'INPUT_ERROR', 'OTHER'))
);

CREATE INDEX idx_roasted_coffee_weighings_lot_id
    ON roasted_coffee_weighings (roasted_coffee_lot_id);
