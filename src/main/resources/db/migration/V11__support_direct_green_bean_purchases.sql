-- A purchase is either cherry (enters processing) or green bean (enters green bean stock directly).
ALTER TABLE purchases
    ADD COLUMN commodity VARCHAR(20) NOT NULL DEFAULT 'CHERRY';

ALTER TABLE purchases
    ADD CONSTRAINT chk_purchases_commodity
        CHECK (commodity IN ('CHERRY', 'GREEN_BEAN'));

ALTER TABLE green_bean_lots
    ADD COLUMN purchase_id UUID,
    ADD COLUMN processing_method VARCHAR(30);

-- Existing lots all come from a processing batch; copy its method before requiring the column.
UPDATE green_bean_lots g
SET processing_method = b.processing_method
FROM processing_batches b
WHERE g.processing_batch_id = b.id;

ALTER TABLE green_bean_lots
    ALTER COLUMN processing_method SET NOT NULL,
    ALTER COLUMN processing_batch_id DROP NOT NULL,
    ALTER COLUMN hulling_date DROP NOT NULL;

ALTER TABLE green_bean_lots
    ADD CONSTRAINT fk_green_bean_lots_purchase
        FOREIGN KEY (purchase_id) REFERENCES purchases (id);

-- Exactly one source; the seller's hulling date may be unknown, an own batch's never is.
ALTER TABLE green_bean_lots
    ADD CONSTRAINT chk_green_bean_lots_single_source
        CHECK (
            (processing_batch_id IS NOT NULL AND purchase_id IS NULL AND hulling_date IS NOT NULL)
            OR (processing_batch_id IS NULL AND purchase_id IS NOT NULL)
        );

CREATE INDEX idx_green_bean_lots_purchase_id
    ON green_bean_lots (purchase_id);
