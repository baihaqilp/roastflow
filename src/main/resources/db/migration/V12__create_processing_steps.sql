-- Steps before drying (sorting, depulping, washing, soaking, fermentation); drying and hulling stay on the batch.
CREATE TABLE processing_steps (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),

    processing_batch_id UUID NOT NULL,
    step_type VARCHAR(30) NOT NULL,
    sequence_no INTEGER NOT NULL,

    start_date DATE NOT NULL,
    end_date DATE,
    weight_kg NUMERIC(15,3),
    notes VARCHAR(500),

    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_processing_steps_batch
        FOREIGN KEY (processing_batch_id) REFERENCES processing_batches (id),

    -- Each step happens once per batch and occupies exactly one position.
    CONSTRAINT uk_processing_steps_batch_sequence
        UNIQUE (processing_batch_id, sequence_no),

    CONSTRAINT uk_processing_steps_batch_step_type
        UNIQUE (processing_batch_id, step_type),

    CONSTRAINT chk_processing_steps_sequence
        CHECK (sequence_no > 0),

    CONSTRAINT chk_processing_steps_dates
        CHECK (end_date IS NULL OR end_date >= start_date),

    CONSTRAINT chk_processing_steps_weight
        CHECK (weight_kg IS NULL OR weight_kg > 0)
);
