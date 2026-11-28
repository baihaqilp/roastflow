-- Sorting splits part of a rested lot into GOOD and DEFECT child lots; the rest of the input is unaccounted loss.
ALTER TABLE green_bean_lots
    ADD COLUMN grade VARCHAR(20) NOT NULL DEFAULT 'UNSORTED',
    ADD COLUMN source_sorting_id UUID;

ALTER TABLE green_bean_lots
    ADD CONSTRAINT chk_green_bean_lots_grade
        CHECK (grade IN ('UNSORTED', 'GOOD', 'DEFECT'));

CREATE TABLE green_bean_sortings (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),

    source_lot_id UUID NOT NULL,
    sorted_date DATE NOT NULL,
    input_weight_kg NUMERIC(15,3) NOT NULL,
    good_weight_kg NUMERIC(15,3) NOT NULL,
    defect_weight_kg NUMERIC(15,3) NOT NULL,
    notes VARCHAR(500),

    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_green_bean_sortings_source_lot
        FOREIGN KEY (source_lot_id) REFERENCES green_bean_lots (id),

    CONSTRAINT chk_green_bean_sortings_input
        CHECK (input_weight_kg > 0),

    CONSTRAINT chk_green_bean_sortings_outputs
        CHECK (good_weight_kg >= 0 AND defect_weight_kg >= 0 AND good_weight_kg + defect_weight_kg > 0),

    CONSTRAINT chk_green_bean_sortings_reconciliation
        CHECK (good_weight_kg + defect_weight_kg <= input_weight_kg)
);

CREATE INDEX idx_green_bean_sortings_source_lot_id
    ON green_bean_sortings (source_lot_id);

ALTER TABLE green_bean_lots
    ADD CONSTRAINT fk_green_bean_lots_source_sorting
        FOREIGN KEY (source_sorting_id) REFERENCES green_bean_sortings (id);

-- A lot comes from exactly one of: own processing, a purchase, or a sorting (which alone sets a real grade).
ALTER TABLE green_bean_lots
    DROP CONSTRAINT chk_green_bean_lots_single_source;

ALTER TABLE green_bean_lots
    ADD CONSTRAINT chk_green_bean_lots_single_source
        CHECK (
            (processing_batch_id IS NOT NULL AND purchase_id IS NULL AND source_sorting_id IS NULL
                AND hulling_date IS NOT NULL AND grade = 'UNSORTED')
            OR (processing_batch_id IS NULL AND purchase_id IS NOT NULL AND source_sorting_id IS NULL
                AND grade = 'UNSORTED')
            OR (processing_batch_id IS NULL AND purchase_id IS NULL AND source_sorting_id IS NOT NULL
                AND grade IN ('GOOD', 'DEFECT'))
        );

CREATE UNIQUE INDEX uk_green_bean_lots_sorting_grade
    ON green_bean_lots (source_sorting_id, grade)
    WHERE source_sorting_id IS NOT NULL;

-- Where DEFECT green bean goes: usually given away, sometimes sold.
CREATE TABLE green_bean_dispositions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),

    green_bean_lot_id UUID NOT NULL,
    disposition_type VARCHAR(20) NOT NULL,
    disposition_date DATE NOT NULL,
    weight_kg NUMERIC(15,3) NOT NULL,
    notes VARCHAR(500),

    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_green_bean_dispositions_lot
        FOREIGN KEY (green_bean_lot_id) REFERENCES green_bean_lots (id),

    CONSTRAINT chk_green_bean_dispositions_type
        CHECK (disposition_type IN ('GIVEN_AWAY', 'SOLD')),

    CONSTRAINT chk_green_bean_dispositions_weight
        CHECK (weight_kg > 0)
);

CREATE INDEX idx_green_bean_dispositions_lot_id
    ON green_bean_dispositions (green_bean_lot_id);
