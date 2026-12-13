-- Invoice for an order before payment (ADR-031): due date and the buyer's PO number, plus the seller's letterhead.
ALTER TABLE sales
    ADD COLUMN due_date DATE,
    ADD COLUMN purchase_order_ref VARCHAR(100),
    ADD CONSTRAINT chk_sales_due_date CHECK (due_date IS NULL OR due_date >= sale_date),
    -- A walk-in sale is paid on the spot, so it never gets an invoice.
    ADD CONSTRAINT chk_sales_invoice_fields_order_only
        CHECK (channel = 'ORDER' OR (due_date IS NULL AND purchase_order_ref IS NULL));

-- A single row: the business that issues the invoices.
CREATE TABLE business_profile (
    id SMALLINT PRIMARY KEY,

    business_name VARCHAR(100) NOT NULL,
    address VARCHAR(500),
    phone VARCHAR(30),
    email VARCHAR(100),

    bank_name VARCHAR(100),
    bank_account_number VARCHAR(50),
    bank_account_holder VARCHAR(100),
    invoice_notes VARCHAR(1000),

    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by UUID,

    CONSTRAINT fk_business_profile_updated_by
        FOREIGN KEY (updated_by) REFERENCES users (id),

    CONSTRAINT chk_business_profile_single_row
        CHECK (id = 1)
);
