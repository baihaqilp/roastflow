-- Services already reject duplicates with existsBy...IgnoreCase; these indexes close the race
-- where two concurrent requests both pass that pre-check.

CREATE UNIQUE INDEX uk_suppliers_name_ci
    ON suppliers (lower(name));

CREATE UNIQUE INDEX uk_farms_name_ci
    ON farms (lower(name));

CREATE UNIQUE INDEX uk_coffee_varieties_name_ci
    ON coffee_varieties (lower(name));

CREATE UNIQUE INDEX uk_cherry_lots_lot_code_ci
    ON cherry_lots (lower(lot_code));

CREATE UNIQUE INDEX uk_processing_batches_batch_code_ci
    ON processing_batches (lower(batch_code));

CREATE UNIQUE INDEX uk_green_bean_lots_lot_code_ci
    ON green_bean_lots (lower(lot_code));
