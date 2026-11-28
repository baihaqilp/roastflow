-- Who did it: filled from the logged-in user by JPA auditing. NULL for rows written before V18 or by the system itself.

ALTER TABLE suppliers
    ADD COLUMN created_by UUID,
    ADD CONSTRAINT fk_suppliers_created_by FOREIGN KEY (created_by) REFERENCES users (id);

ALTER TABLE farms
    ADD COLUMN created_by UUID,
    ADD CONSTRAINT fk_farms_created_by FOREIGN KEY (created_by) REFERENCES users (id);

ALTER TABLE coffee_varieties
    ADD COLUMN created_by UUID,
    ADD CONSTRAINT fk_coffee_varieties_created_by FOREIGN KEY (created_by) REFERENCES users (id);

ALTER TABLE purchases
    ADD COLUMN created_by UUID,
    ADD CONSTRAINT fk_purchases_created_by FOREIGN KEY (created_by) REFERENCES users (id);

ALTER TABLE cherry_lots
    ADD COLUMN created_by UUID,
    ADD CONSTRAINT fk_cherry_lots_created_by FOREIGN KEY (created_by) REFERENCES users (id);

ALTER TABLE processing_batches
    ADD COLUMN created_by UUID,
    ADD CONSTRAINT fk_processing_batches_created_by FOREIGN KEY (created_by) REFERENCES users (id);

ALTER TABLE processing_steps
    ADD COLUMN created_by UUID,
    ADD CONSTRAINT fk_processing_steps_created_by FOREIGN KEY (created_by) REFERENCES users (id);

ALTER TABLE green_bean_lots
    ADD COLUMN created_by UUID,
    ADD CONSTRAINT fk_green_bean_lots_created_by FOREIGN KEY (created_by) REFERENCES users (id);

ALTER TABLE green_bean_sortings
    ADD COLUMN created_by UUID,
    ADD CONSTRAINT fk_green_bean_sortings_created_by FOREIGN KEY (created_by) REFERENCES users (id);

ALTER TABLE green_bean_dispositions
    ADD COLUMN created_by UUID,
    ADD CONSTRAINT fk_green_bean_dispositions_created_by FOREIGN KEY (created_by) REFERENCES users (id);

ALTER TABLE green_bean_weighings
    ADD COLUMN created_by UUID,
    ADD CONSTRAINT fk_green_bean_weighings_created_by FOREIGN KEY (created_by) REFERENCES users (id);

ALTER TABLE roasting_batches
    ADD COLUMN created_by UUID,
    ADD CONSTRAINT fk_roasting_batches_created_by FOREIGN KEY (created_by) REFERENCES users (id);

ALTER TABLE roasted_coffee_lots
    ADD COLUMN created_by UUID,
    ADD CONSTRAINT fk_roasted_coffee_lots_created_by FOREIGN KEY (created_by) REFERENCES users (id);

ALTER TABLE roasted_coffee_weighings
    ADD COLUMN created_by UUID,
    ADD CONSTRAINT fk_roasted_coffee_weighings_created_by FOREIGN KEY (created_by) REFERENCES users (id);

ALTER TABLE inventory_transactions
    ADD COLUMN created_by UUID,
    ADD CONSTRAINT fk_inventory_transactions_created_by FOREIGN KEY (created_by) REFERENCES users (id);

-- A batch changes state on one row, so each lifecycle step keeps its own actor.
ALTER TABLE processing_batches
    ADD COLUMN started_by UUID,
    ADD COLUMN drying_started_by UUID,
    ADD COLUMN completed_by UUID,
    ADD COLUMN canceled_by UUID,
    ADD CONSTRAINT fk_processing_batches_started_by FOREIGN KEY (started_by) REFERENCES users (id),
    ADD CONSTRAINT fk_processing_batches_drying_started_by FOREIGN KEY (drying_started_by) REFERENCES users (id),
    ADD CONSTRAINT fk_processing_batches_completed_by FOREIGN KEY (completed_by) REFERENCES users (id),
    ADD CONSTRAINT fk_processing_batches_canceled_by FOREIGN KEY (canceled_by) REFERENCES users (id);
