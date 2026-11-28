ALTER TABLE processing_batches
    ADD COLUMN canceled_date DATE,
    ADD COLUMN cancellation_reason VARCHAR(500);

-- A canceled batch always says when and why; any other batch has neither.
ALTER TABLE processing_batches
    ADD CONSTRAINT chk_processing_batches_cancellation
        CHECK (
            (status = 'CANCELED' AND canceled_date IS NOT NULL AND cancellation_reason IS NOT NULL)
            OR (status <> 'CANCELED' AND canceled_date IS NULL AND cancellation_reason IS NULL)
        );
