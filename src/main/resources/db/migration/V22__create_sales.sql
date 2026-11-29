-- POS step 3 (ADR-031): a sale, its lines, and the exact stock each line took. Order columns are used from step 4.
CREATE TABLE sales (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),

    code VARCHAR(50) NOT NULL,
    channel VARCHAR(10) NOT NULL,
    status VARCHAR(20) NOT NULL,
    sale_date DATE NOT NULL,

    customer_name VARCHAR(100),
    customer_phone VARCHAR(30),
    customer_address VARCHAR(500),

    subtotal NUMERIC(15,2) NOT NULL,
    discount NUMERIC(15,2) NOT NULL DEFAULT 0,
    discount_reason VARCHAR(200),
    shipping_fee NUMERIC(15,2) NOT NULL DEFAULT 0,
    total NUMERIC(15,2) NOT NULL,

    payment_method VARCHAR(20),
    cash_received NUMERIC(15,2),
    change_due NUMERIC(15,2),

    canceled_date DATE,
    cancellation_reason VARCHAR(500),
    canceled_by UUID,

    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by UUID,

    CONSTRAINT fk_sales_created_by FOREIGN KEY (created_by) REFERENCES users (id),
    CONSTRAINT fk_sales_canceled_by FOREIGN KEY (canceled_by) REFERENCES users (id),

    CONSTRAINT chk_sales_channel CHECK (channel IN ('WALK_IN', 'ORDER')),
    CONSTRAINT chk_sales_status CHECK (status IN ('RESERVED', 'PAID', 'COMPLETED', 'CANCELED')),
    CONSTRAINT chk_sales_payment_method CHECK (payment_method IS NULL OR payment_method IN ('CASH', 'QRIS', 'TRANSFER')),

    CONSTRAINT chk_sales_amounts CHECK (
        subtotal >= 0 AND discount >= 0 AND discount <= subtotal AND shipping_fee >= 0
        AND total = subtotal - discount + shipping_fee),
    CONSTRAINT chk_sales_discount_reason CHECK (discount = 0 OR discount_reason IS NOT NULL),

    -- Cash records what was handed over and the change; other methods record neither.
    CONSTRAINT chk_sales_cash CHECK (
        (payment_method = 'CASH' AND cash_received >= total AND change_due = cash_received - total)
        OR (payment_method IS DISTINCT FROM 'CASH' AND cash_received IS NULL AND change_due IS NULL)),
    CONSTRAINT chk_sales_paid CHECK (status IN ('RESERVED', 'CANCELED') OR payment_method IS NOT NULL),
    CONSTRAINT chk_sales_walk_in_paid CHECK (channel = 'ORDER' OR payment_method IS NOT NULL),
    CONSTRAINT chk_sales_order_customer CHECK (channel = 'WALK_IN' OR (customer_name IS NOT NULL AND customer_phone IS NOT NULL)),
    CONSTRAINT chk_sales_canceled CHECK (
        (status = 'CANCELED') = (canceled_date IS NOT NULL AND cancellation_reason IS NOT NULL))
);

CREATE UNIQUE INDEX uk_sales_code_ci ON sales (lower(code));
CREATE INDEX idx_sales_sale_date ON sales (sale_date);

CREATE TABLE sale_lines (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),

    sale_id UUID NOT NULL,
    line_no INTEGER NOT NULL,
    line_type VARCHAR(20) NOT NULL,
    product_id UUID,
    green_bean_lot_id UUID,
    roasted_coffee_lot_id UUID,
    -- Product name or lot code at the time of sale, so a receipt never changes afterwards.
    description VARCHAR(150) NOT NULL,
    quantity NUMERIC(15,3) NOT NULL,
    unit_price NUMERIC(15,2) NOT NULL,
    line_amount NUMERIC(15,2) NOT NULL,

    CONSTRAINT fk_sale_lines_sale FOREIGN KEY (sale_id) REFERENCES sales (id),
    CONSTRAINT fk_sale_lines_product FOREIGN KEY (product_id) REFERENCES products (id),
    CONSTRAINT fk_sale_lines_green_bean_lot FOREIGN KEY (green_bean_lot_id) REFERENCES green_bean_lots (id),
    CONSTRAINT fk_sale_lines_roasted_coffee_lot FOREIGN KEY (roasted_coffee_lot_id) REFERENCES roasted_coffee_lots (id),
    CONSTRAINT uk_sale_lines_sale_line_no UNIQUE (sale_id, line_no),

    CONSTRAINT chk_sale_lines_source CHECK (
        (line_type = 'PACKAGED' AND product_id IS NOT NULL AND green_bean_lot_id IS NULL AND roasted_coffee_lot_id IS NULL
            AND quantity = trunc(quantity))
        OR (line_type = 'ROASTED_BULK' AND roasted_coffee_lot_id IS NOT NULL AND product_id IS NULL AND green_bean_lot_id IS NULL)
        OR (line_type = 'GREEN_BEAN_BULK' AND green_bean_lot_id IS NOT NULL AND product_id IS NULL AND roasted_coffee_lot_id IS NULL)),
    CONSTRAINT chk_sale_lines_amounts CHECK (quantity > 0 AND unit_price > 0 AND line_amount >= 0)
);

CREATE INDEX idx_sale_lines_sale_id ON sale_lines (sale_id);

-- Which stock a line took: one packaging run (FIFO may split a line over several) or the chosen loose lot.
CREATE TABLE sale_line_allocations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),

    sale_line_id UUID NOT NULL,
    lot_type VARCHAR(30) NOT NULL,
    lot_id UUID NOT NULL,
    lot_code VARCHAR(50) NOT NULL,
    pcs INTEGER,
    quantity_kg NUMERIC(15,3) NOT NULL,

    CONSTRAINT fk_sale_line_allocations_line FOREIGN KEY (sale_line_id) REFERENCES sale_lines (id),

    CONSTRAINT chk_sale_line_allocations_lot_type CHECK (lot_type IN ('PACKAGED_COFFEE', 'ROASTED_COFFEE', 'GREEN_BEAN')),
    CONSTRAINT chk_sale_line_allocations_pcs CHECK ((lot_type = 'PACKAGED_COFFEE') = (pcs IS NOT NULL) AND (pcs IS NULL OR pcs > 0)),
    CONSTRAINT chk_sale_line_allocations_quantity CHECK (quantity_kg > 0)
);

CREATE INDEX idx_sale_line_allocations_line_id ON sale_line_allocations (sale_line_id);
CREATE INDEX idx_sale_line_allocations_lot_id ON sale_line_allocations (lot_id);
