# RoastFlow — Database

PostgreSQL 18 · Flyway · `ddl-auto=validate`. Lokasi migration: `src/main/resources/db/migration/`.

## Aturan

1. Migration yang sudah diterapkan (**V1–V8**) **tidak boleh diedit**. Perubahan = migration baru.
2. Migration berikutnya: **V9**. Cek folder migration dulu untuk memastikan nomor terakhir.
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

> Catatan sejarah: kolom `purchases.farms_id` pernah salah nama dan diperbaiki menjadi `farm_id`; checksum V4 pernah di-repair. Nama yang benar: `farm_id`.

## Skema ringkas (sesuai desain; verifikasi dengan file SQL aktual)

Semua tabel bisnis punya `created_by UUID → users` (V18, nullable; ADR-022).

Nama dan kode di bawah yang ditandai **unik** juga unik case-insensitive lewat index `uk_<table>_<col>_ci` (V9).

**suppliers** — id, name VARCHAR(150) NOT NULL **unik**, phone VARCHAR(30), address TEXT, created_at, updated_at · idx name

**farms** — id, name VARCHAR(150) NOT NULL **unik**, origin VARCHAR(200) NOT NULL, timestamps · idx origin

**coffee_varieties** — id, name VARCHAR(100) NOT NULL **unik**, timestamps

**purchases** — id, supplier_id → suppliers, farm_id → farms, variety_id → coffee_varieties, purchase_date DATE, commodity VARCHAR(20) `CHERRY`/`GREEN_BEAN` (V11), price_per_kg NUMERIC(15,2) > 0, total_weight_kg NUMERIC(15,3) > 0, total_amount NUMERIC(18,2) > 0, timestamps · idx supplier/farm/variety/purchase_date

**cherry_lots** — id, purchase_id → purchases, lot_code VARCHAR(50) **unik**, initial_weight_kg > 0, remaining_weight_kg ≥ 0 dan ≤ initial, status VARCHAR(30), timestamps · idx purchase_id, status
Status awal yang dirancang: AVAILABLE, PROCESSING, PROCESSED, DEPLETED (cek enum aktual).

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

**green_bean_lots** — id, processing_batch_id → processing_batches (nullable, **unik**: 1 batch = 1 lot), purchase_id → purchases (nullable; tepat satu sumber, V11), processing_method VARCHAR(30) NOT NULL, lot_code VARCHAR(50) **unik**, initial_weight_kg > 0, remaining_weight_kg ≥ 0 dan ≤ initial, hulling_date DATE (wajib untuk lot dari batch), status VARCHAR(30) (`AVAILABLE`/`DEPLETED`), timestamps · idx status, hulling_date (processing_batch_id sudah ter-index oleh UNIQUE)
- Dibuat otomatis saat `POST /processing-batches/{id}/complete`, dalam transaksi yang sama dengan inventory `IN GREEN_BEAN`.
- `hulling_date >= drying_end_date` dijaga di entity (CHECK tidak bisa membandingkan kolom antar tabel).
- Siap roasting tidak disimpan; dihitung dari `hulling_date + 14 hari`.

## Usulan berikutnya (BELUM diputuskan — diskusikan dulu)

- Pembelian green bean langsung (Phase 1, K3) → longgarkan `processing_batch_id` (nullable) + kolom `source`, lewat migration baru.
- Reject rimbang (K4) → untuk sementara tidak masuk inventory. Bila nanti menjadi lot green bean grade rendah dari batch yang sama, `uk_green_bean_lots_processing_batch_id` harus diganti (mis. unik per `processing_batch_id` + grade).
- Sortasi ukuran green bean (K6) → desain tabel sorting harus bisa menampung dimensi selain GOOD/DEFECT.
- Berikutnya: `green_bean_sorting_results`, `roasting_batches`, `roasted_coffee_lots`.
