# RoastFlow — Database

PostgreSQL 18 · Flyway · `ddl-auto=validate`. Lokasi migration: `src/main/resources/db/migration/`.

## Aturan

1. Migration yang sudah diterapkan (**V1–V24**) **tidak boleh diedit**. Perubahan = migration baru.
2. Migration berikutnya: **V25**. Cek folder migration dulu untuk memastikan nomor terakhir.
3. Jangan `flyway repair` tanpa persetujuan pemilik.
4. Tabel plural snake_case; FK singular `<entity>_id`; `id UUID PRIMARY KEY DEFAULT gen_random_uuid()` (extension `pgcrypto` dibuat di V1).
5. Timestamp: `created_at` / `updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP`.
6. Berat `NUMERIC(15,3)`; uang `NUMERIC(15,2)` atau `NUMERIC(18,2)`.
7. Enum disimpan sebagai `VARCHAR(30)`.
8. Nama: `uk_`, `fk_`, `chk_`, `idx_` + `<table>_<kolom/aturan>`.

## Riwayat migration

| Versi | File | Tabel |
| --- | --- | --- |
| V1 | `V1__create_suppliers.sql` | suppliers |
| V2 | `V2__create_farms.sql` | farms |
| V3 | `V3__create_coffee_varieties.sql` | coffee_varieties |
| V4 | `V4__create_purchases.sql` | purchases |
| V5 | `V5__create_cherry_lots.sql` | cherry_lots |
| V6 | `V6__create_inventory_transactions.sql` | inventory_transactions |
| V7 | `V7__create_processing_batches.sql` | processing_batches |
| V8 | `V8__create_green_bean_lots.sql` | green_bean_lots |
| V9 | `V9__add_case_insensitive_unique_indexes.sql` | unique index `lower(...)`: suppliers.name, farms.name, coffee_varieties.name, cherry_lots.lot_code, processing_batches.batch_code, green_bean_lots.lot_code |
| V10 | `V10__require_positive_processing_output.sql` | processing_batches: `output_green_bean_kg` NULL atau > 0 (sebelumnya ≥ 0) |
| V11 | `V11__support_direct_green_bean_purchases.sql` | purchases.commodity; green_bean_lots: purchase_id → purchases, processing_method NOT NULL, processing_batch_id & hulling_date nullable, CHECK tepat satu sumber |
| V12 | `V12__create_processing_steps.sql` | processing_steps |
| V13 | `V13__add_processing_batch_cancellation.sql` | processing_batches: canceled_date, cancellation_reason, CHECK konsisten dengan status `CANCELED` |
| V14 | `V14__create_green_bean_sorting.sql` | green_bean_sortings, green_bean_dispositions; green_bean_lots.grade & source_sorting_id; CHECK sumber diperluas (batch / purchase / sorting) |
| V15 | `V15__create_roasting.sql` | roasting_batches, roasted_coffee_lots |
| V16 | `V16__create_stock_weighings.sql` | green_bean_weighings, roasted_coffee_weighings |
| V17 | `V17__create_users_and_refresh_tokens.sql` | users, refresh_tokens |
| V18 | `V18__add_audit_actor_columns.sql` | `created_by` → users di 15 tabel bisnis + `started_by`/`drying_started_by`/`completed_by`/`canceled_by` di processing_batches |
| V19 | `V19__create_code_formats_and_counters.sql` | code_formats (6 format awal, `updated_by` → users), code_counters (PK jenis + lingkup, `last_value > 0`) — kode otomatis (ADR-030) |
| V20 | `V20__create_cashier_role_products_and_bulk_prices.sql` | peran `CASHIER` di CHECK users.role; products (nama unik case-insensitive, berat bersih g, gilingan, harga per pcs); bulk_prices (tepat satu lot GOOD/roasted, unik per lot, harga per kg); code_formats + `PACKAGING_RUN`, `SALE` (ADR-031) |
| V21 | `V21__create_packaging_runs.sql` | packaging_runs: produk + roasted lot, pcs/sisa pcs, `packed_weight_kg`, `roasted_used_kg ≥ packed_weight_kg`, kode unik case-insensitive (ADR-031) |
| V22 | `V22__create_sales.sql` | sales (kanal, status, pelanggan, subtotal/diskon/ongkir/total, bayar, batal; CHECK uang dan status), sale_lines (sumber tepat satu sesuai jenis, pcs bulat), sale_line_allocations (lot + kode + pcs + kg) (ADR-031) |
| V23 | `V23__create_cost_entries.sql` | cost_entries (biaya per processing/roasting batch, kategori, jumlah > 0); products.packaging_cost_per_pcs ≥ 0 (ADR-033) |
| V24 | `V24__add_invoice_fields.sql` | sales.due_date (≥ sale_date) + purchase_order_ref, hanya untuk pesanan; business_profile satu baris (kop + rekening invoice, ADR-031) |

> Catatan sejarah: kolom `purchases.farms_id` pernah salah nama dan diperbaiki menjadi `farm_id`; checksum V4 pernah di-repair. Nama yang benar: `farm_id`.

## ERD

Dibuat dari skema nyata: V1–V18 diterapkan ke container `postgres:18` sementara, lalu tabel, kolom, dan FK dibaca dari katalog PostgreSQL (2026-11-29). Agar terbaca, diagram tidak menampilkan `created_at`, `updated_at`, kolom aktor (`created_by`, `started_by`, … → `users`), dan catatan.

```mermaid
erDiagram
    suppliers ||--o{ purchases : supplies
    farms ||--o{ purchases : "grown at"
    coffee_varieties ||--o{ purchases : variety
    purchases ||--o{ cherry_lots : "cherry purchase"
    purchases |o--o{ green_bean_lots : "direct green bean purchase"
    cherry_lots ||--o{ processing_batches : "consumed by"
    processing_batches ||--o{ processing_steps : "steps before drying"
    processing_batches |o--o| green_bean_lots : "completes into"
    green_bean_lots ||--o{ green_bean_sortings : "sorted in"
    green_bean_sortings |o--o{ green_bean_lots : "GOOD / DEFECT output"
    green_bean_lots ||--o{ green_bean_dispositions : "DEFECT given away / sold"
    green_bean_lots ||--o{ green_bean_weighings : reweighed
    green_bean_lots ||--o{ roasting_batches : "roasted in"
    roasting_batches ||--o| roasted_coffee_lots : produces
    roasted_coffee_lots ||--o{ roasted_coffee_weighings : reweighed
    users ||--o{ refresh_tokens : sessions

    suppliers {
        uuid id PK
        varchar name UK
        varchar phone
        text address
    }
    farms {
        uuid id PK
        varchar name UK
        varchar origin
    }
    coffee_varieties {
        uuid id PK
        varchar name UK
    }
    purchases {
        uuid id PK
        uuid supplier_id FK
        uuid farm_id FK
        uuid variety_id FK
        varchar commodity "CHERRY | GREEN_BEAN"
        date purchase_date
        numeric price_per_kg "15,2"
        numeric total_weight_kg "15,3"
        numeric total_amount "18,2, computed"
    }
    cherry_lots {
        uuid id PK
        uuid purchase_id FK
        varchar lot_code UK
        numeric initial_weight_kg
        numeric remaining_weight_kg
        varchar status "AVAILABLE | DEPLETED"
    }
    processing_batches {
        uuid id PK
        uuid cherry_lot_id FK
        varchar batch_code UK
        varchar processing_method
        varchar status
        numeric input_weight_kg
        date start_date
        date drying_start_date
        date drying_end_date
        numeric output_green_bean_kg
        date canceled_date
    }
    processing_steps {
        uuid id PK
        uuid processing_batch_id FK
        varchar step_type
        int sequence_no
        date start_date
        date end_date
        numeric weight_kg
    }
    green_bean_lots {
        uuid id PK
        uuid processing_batch_id FK "UK, source 1"
        uuid purchase_id FK "source 2"
        uuid source_sorting_id FK "source 3"
        varchar lot_code UK
        varchar grade "UNSORTED | GOOD | DEFECT"
        varchar processing_method
        numeric initial_weight_kg
        numeric remaining_weight_kg
        date hulling_date
        varchar status
    }
    green_bean_sortings {
        uuid id PK
        uuid source_lot_id FK
        date sorted_date
        numeric input_weight_kg
        numeric good_weight_kg
        numeric defect_weight_kg
    }
    green_bean_dispositions {
        uuid id PK
        uuid green_bean_lot_id FK
        varchar disposition_type
        date disposition_date
        numeric weight_kg
    }
    green_bean_weighings {
        uuid id PK
        uuid green_bean_lot_id FK
        date weighed_date
        numeric recorded_weight_kg
        numeric measured_weight_kg
        varchar reason
    }
    roasting_batches {
        uuid id PK
        uuid green_bean_lot_id FK
        varchar batch_code UK
        date roast_date
        numeric input_weight_kg
        numeric output_weight_kg
        varchar roast_level
    }
    roasted_coffee_lots {
        uuid id PK
        uuid roasting_batch_id FK "UK"
        numeric initial_weight_kg
        numeric remaining_weight_kg
        varchar status
    }
    roasted_coffee_weighings {
        uuid id PK
        uuid roasted_coffee_lot_id FK
        date weighed_date
        numeric recorded_weight_kg
        numeric measured_weight_kg
        varchar reason
    }
    inventory_transactions {
        uuid id PK
        uuid lot_id "no FK: cherry, green bean or roasted lot"
        varchar lot_type
        varchar transaction_type "IN, OUT_*, ADJUSTMENT_*"
        numeric quantity_kg "always > 0"
        varchar reference_type
        uuid reference_id
    }
    users {
        uuid id PK
        varchar username UK
        varchar password_hash
        varchar role
        boolean enabled
    }
    refresh_tokens {
        uuid id PK
        uuid user_id FK
        varchar token_hash UK "SHA-256"
        timestamptz expires_at
        timestamptz revoked_at
    }
    products ||--o{ packaging_runs : "packed as"
    roasted_coffee_lots ||--o{ packaging_runs : "packed from"
    packaging_runs {
        uuid id PK
        varchar code UK "case-insensitive"
        uuid product_id FK
        uuid roasted_coffee_lot_id FK
        date packed_date
        integer pcs "> 0"
        integer remaining_pcs "0..pcs"
        numeric packed_weight_kg "pcs x net weight"
        numeric roasted_used_kg ">= packed"
        varchar status
    }
    sales ||--|{ sale_lines : "has"
    sale_lines ||--|{ sale_line_allocations : "took"
    products ||--o{ sale_lines : "sold as"
    sales {
        uuid id PK
        varchar code UK "INV-YYYY-NNNNN"
        varchar channel "WALK_IN/ORDER"
        varchar status
        date sale_date
        numeric subtotal
        numeric discount "<= subtotal"
        numeric shipping_fee
        numeric total "subtotal - discount + shipping"
        varchar payment_method
        numeric cash_received ">= total if CASH"
        numeric change_due
        date due_date "ORDER only, >= sale_date"
        varchar purchase_order_ref "ORDER only"
    }
    business_profile {
        smallint id PK "always 1"
        varchar business_name
        varchar bank_account_number
        text invoice_notes
    }
    sale_lines {
        uuid id PK
        uuid sale_id FK
        integer line_no
        varchar line_type
        uuid product_id FK
        uuid green_bean_lot_id FK
        uuid roasted_coffee_lot_id FK
        numeric quantity "pcs or kg"
        numeric unit_price
        numeric line_amount
    }
    sale_line_allocations {
        uuid id PK
        uuid sale_line_id FK
        varchar lot_type
        uuid lot_id "packaging run or lot"
        varchar lot_code
        integer pcs
        numeric quantity_kg
    }
    green_bean_lots |o--o| bulk_prices : "priced"
    roasted_coffee_lots |o--o| bulk_prices : "priced"
    cost_entries {
        uuid id PK
        varchar target_type "PROCESSING_BATCH/ROASTING_BATCH"
        uuid target_id "no FK, polymorphic"
        varchar category
        numeric amount "> 0"
    }
    products {
        uuid id PK
        varchar name UK "case-insensitive"
        integer net_weight_g "> 0"
        varchar grind "BEAN/GROUND"
        numeric price "> 0"
        boolean active
        numeric packaging_cost_per_pcs ">= 0"
    }
    bulk_prices {
        uuid id PK
        uuid green_bean_lot_id FK, UK
        uuid roasted_coffee_lot_id FK, UK
        numeric price_per_kg "> 0"
    }
    code_formats ||--o{ code_counters : "numbers"
    code_formats {
        varchar code_type PK
        varchar pattern
    }
    code_counters {
        varchar code_type PK, FK
        varchar scope_key PK "year or parent lot code"
        integer last_value "> 0"
    }
```

Yang tidak terlihat dari garis relasi:
- **Green bean lot punya tepat satu sumber** (`chk_green_bean_lots_single_source`): batch sendiri (`UNSORTED`, `hulling_date` wajib), pembelian langsung (`UNSORTED`), atau hasil sorting (`GOOD`/`DEFECT`). Satu sorting menghasilkan paling banyak satu lot per grade (`uk_green_bean_lots_sorting_grade`).
- **`inventory_transactions.lot_id` tanpa FK** karena menunjuk ke tiga tabel lot (polimorfik lewat `lot_type`). Kecocokan ledger dengan stok dibuktikan lewat `GET /inventory/reconciliation` (ADR-018), bukan oleh DB.
- `processing_batches → green_bean_lots` maksimal satu (`uk_green_bean_lots_processing_batch_id`, K4), begitu pula `roasting_batches → roasted_coffee_lots`.
- Semua kolom aktor nullable dan ber-FK ke `users` (ADR-022); `users` tidak ber-FK ke tabel bisnis.
- `code_formats`/`code_counters` (V19, ADR-030) tidak ber-FK ke tabel lot: kode hasil generator disimpan sebagai teks di tabel lot, dan unique index `lower(...)` V9 tetap menjaga keunikannya.

## Skema ringkas

Semua tabel bisnis punya `created_by UUID → users` (V18, nullable; ADR-022).

Nama dan kode di bawah yang ditandai **unik** juga unik case-insensitive lewat index `uk_<table>_<col>_ci` (V9).

**suppliers** — id, name VARCHAR(150) NOT NULL **unik**, phone VARCHAR(30), address TEXT, created_at, updated_at · idx name

**farms** — id, name VARCHAR(150) NOT NULL **unik**, origin VARCHAR(200) NOT NULL, timestamps · idx origin

**coffee_varieties** — id, name VARCHAR(100) NOT NULL **unik**, timestamps

**purchases** — id, supplier_id → suppliers, farm_id → farms, variety_id → coffee_varieties, purchase_date DATE, commodity VARCHAR(20) `CHERRY`/`GREEN_BEAN` (V11), price_per_kg NUMERIC(15,2) > 0, total_weight_kg NUMERIC(15,3) > 0, total_amount NUMERIC(18,2) > 0, timestamps · idx supplier/farm/variety/purchase_date

**cherry_lots** — id, purchase_id → purchases, lot_code VARCHAR(50) **unik**, initial_weight_kg > 0, remaining_weight_kg ≥ 0 dan ≤ initial, status VARCHAR(30) `AVAILABLE`/`DEPLETED` (`CherryLotStatus`, tanpa CHECK DB), timestamps · idx purchase_id, status

**inventory_transactions** — id, lot_id UUID, lot_type VARCHAR(30), transaction_type VARCHAR(30), quantity_kg NUMERIC(15,3) > 0, reference_type VARCHAR(50), reference_id UUID, created_at · idx lot_id, (reference_type, reference_id), created_at
(Tidak ada FK di `lot_id` karena bisa menunjuk ke beberapa jenis lot — polimorfik via `lot_type`.)

**processing_batches** — id, cherry_lot_id → cherry_lots, batch_code VARCHAR(50) **unik**, processing_method VARCHAR(30), input_weight_kg > 0, start_date DATE, drying_start_date, drying_end_date, output_green_bean_kg (NULL atau > 0, V10), status VARCHAR(30), timestamps · idx cherry_lot_id, status, processing_method, start_date

**processing_steps** — id, processing_batch_id → processing_batches, step_type VARCHAR(30), sequence_no > 0, start_date DATE NOT NULL, end_date (NULL atau ≥ start_date), weight_kg (NULL atau > 0), notes VARCHAR(500), created_at · **unik** (batch, sequence_no) dan (batch, step_type)

**users** — id, username VARCHAR(50) **unik** case-insensitive, password_hash VARCHAR(100) (`{bcrypt}`), role `OWNER`/`PROCESSING_OPERATOR`/`ROASTING_OPERATOR`, enabled, timestamps

**refresh_tokens** — id, user_id → users, token_hash VARCHAR(64) **unik** (SHA-256, token asli tidak disimpan), expires_at, revoked_at, created_at

**green_bean_weighings** / **roasted_coffee_weighings** — id, lot → green_bean_lots / roasted_coffee_lots, weighed_date, recorded_weight_kg ≥ 0, measured_weight_kg ≥ 0, reason `MOISTURE_LOSS`/`SPILLAGE`/`INPUT_ERROR`/`OTHER`, notes VARCHAR(500), created_at

**roasting_batches** — id, batch_code VARCHAR(50) **unik** (juga case-insensitive), green_bean_lot_id → green_bean_lots, roast_date, input_weight_kg > 0, output_weight_kg > 0 dan < input, roast_level VARCHAR(20), profile_notes VARCHAR(500), timestamps

**roasted_coffee_lots** — id, roasting_batch_id → roasting_batches (**unik**), initial_weight_kg > 0, remaining_weight_kg ≥ 0 dan ≤ initial, status `AVAILABLE`/`DEPLETED`, timestamps

**green_bean_sortings** — id, source_lot_id → green_bean_lots, sorted_date, input_weight_kg > 0, good_weight_kg ≥ 0, defect_weight_kg ≥ 0, GOOD + DEFECT > 0 dan ≤ input, notes, created_at

**green_bean_dispositions** — id, green_bean_lot_id → green_bean_lots, disposition_type `GIVEN_AWAY`/`SOLD`, disposition_date, weight_kg > 0, notes, created_at

**green_bean_lots** — id, processing_batch_id → processing_batches (nullable, **unik**: 1 batch = 1 lot), purchase_id → purchases (nullable), source_sorting_id → green_bean_sortings (nullable, V14); tepat satu dari tiga sumber (CHECK, V11 → V14), grade `UNSORTED`/`GOOD`/`DEFECT` (unik per sorting + grade), processing_method VARCHAR(30) NOT NULL, lot_code VARCHAR(50) **unik**, initial_weight_kg > 0, remaining_weight_kg ≥ 0 dan ≤ initial, hulling_date DATE (wajib untuk lot dari batch), status VARCHAR(30) (`AVAILABLE`/`DEPLETED`), timestamps · idx status, hulling_date (processing_batch_id sudah ter-index oleh UNIQUE)
- Dibuat otomatis saat `POST /processing-batches/{id}/complete`, dalam transaksi yang sama dengan inventory `IN GREEN_BEAN`.
- `hulling_date >= drying_end_date` dijaga di entity (CHECK tidak bisa membandingkan kolom antar tabel).
- Siap roasting tidak disimpan; dihitung dari `hulling_date + 14 hari`.

## Usulan berikutnya (BELUM diputuskan — diskusikan dulu)

- Reject rimbang (K4) → untuk sementara tidak masuk inventory. Bila nanti menjadi lot green bean grade rendah dari batch yang sama, `uk_green_bean_lots_processing_batch_id` harus diganti (mis. unik per `processing_batch_id` + grade).
- Sortasi ukuran green bean (K6) → kolom tambahan di `green_bean_sortings` / `green_bean_lots` (ADR-016), tanpa membongkar tabel.
