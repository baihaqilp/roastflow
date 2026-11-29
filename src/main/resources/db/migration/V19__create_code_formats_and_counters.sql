-- Lot and batch codes are generated from an owner-editable pattern when the operator leaves the code empty (ADR-030).
CREATE TABLE code_formats (
    code_type VARCHAR(30) PRIMARY KEY,
    pattern VARCHAR(100) NOT NULL,

    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by UUID,

    CONSTRAINT fk_code_formats_updated_by
        FOREIGN KEY (updated_by) REFERENCES users (id),

    CONSTRAINT chk_code_formats_code_type
        CHECK (code_type IN ('CHERRY_LOT', 'PROCESSING_BATCH', 'GREEN_BEAN_LOT',
                             'SORTED_GOOD', 'SORTED_DEFECT', 'ROASTING_BATCH'))
);

INSERT INTO code_formats (code_type, pattern) VALUES
    ('CHERRY_LOT', 'CH-{YYYY}-{SEQ:4}'),
    ('PROCESSING_BATCH', 'PB-{YYYY}-{SEQ:4}'),
    ('GREEN_BEAN_LOT', 'GB-{YYYY}-{SEQ:4}'),
    ('SORTED_GOOD', '{PARENT}-G{SEQ:1}'),
    ('SORTED_DEFECT', '{PARENT}-D{SEQ:1}'),
    ('ROASTING_BATCH', 'RB-{YYYY}-{SEQ:4}');

-- One row per code type and scope (a year, or a parent lot id for sorted lots); taken inside the creating transaction.
CREATE TABLE code_counters (
    code_type VARCHAR(30) NOT NULL,
    scope_key VARCHAR(64) NOT NULL,
    last_value INTEGER NOT NULL,

    CONSTRAINT pk_code_counters PRIMARY KEY (code_type, scope_key),

    CONSTRAINT fk_code_counters_code_type
        FOREIGN KEY (code_type) REFERENCES code_formats (code_type),

    CONSTRAINT chk_code_counters_last_value
        CHECK (last_value > 0)
);
