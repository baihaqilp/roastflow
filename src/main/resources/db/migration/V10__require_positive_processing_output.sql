-- Domain and API already reject 0 kg output; the database allowed it (V7 used >= 0).
ALTER TABLE processing_batches
    DROP CONSTRAINT chk_processing_batches_output_weight;

ALTER TABLE processing_batches
    ADD CONSTRAINT chk_processing_batches_output_weight
        CHECK (output_green_bean_kg IS NULL OR output_green_bean_kg > 0);
