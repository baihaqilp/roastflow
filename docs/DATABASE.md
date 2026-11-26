# RoastFlow — Database

PostgreSQL 18 · Flyway · `ddl-auto=validate`. Lokasi migration: `src/main/resources/db/migration/`.

## Aturan

1. Migration yang sudah diterapkan (**V1–V7**) **tidak boleh diedit**. Perubahan = migration baru.
2. Migration berikutnya: **V8**. Cek folder migration dulu untuk memastikan nomor terakhir.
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

> Catatan sejarah: kolom `purchases.farms_id` pernah salah nama dan diperbaiki menjadi `farm_id`; checksum V4 pernah di-repair. Nama yang benar: `farm_id`.

## Skema ringkas (sesuai desain; verifikasi dengan file SQL aktual)

**suppliers** — id, name VARCHAR(150) NOT NULL, phone VARCHAR(30), address TEXT, created_at, updated_at · idx name

**farms** — id, name VARCHAR(150) NOT NULL, origin VARCHAR(200) NOT NULL, timestamps · idx origin

**coffee_varieties** — id, name VARCHAR(100) NOT NULL **unik**, timestamps

**purchases** — id, supplier_id → suppliers, farm_id → farms, variety_id → coffee_varieties, purchase_date DATE, price_per_kg NUMERIC(15,2) > 0, total_weight_kg NUMERIC(15,3) > 0, total_amount NUMERIC(18,2) > 0, timestamps · idx supplier/farm/variety/purchase_date

**cherry_lots** — id, purchase_id → purchases, lot_code VARCHAR(50) **unik**, initial_weight_kg > 0, remaining_weight_kg ≥ 0 dan ≤ initial, status VARCHAR(30), timestamps · idx purchase_id, status
Status awal yang dirancang: AVAILABLE, PROCESSING, PROCESSED, DEPLETED (cek enum aktual).

**inventory_transactions** — id, lot_id UUID, lot_type VARCHAR(30), transaction_type VARCHAR(30), quantity_kg NUMERIC(15,3) > 0, reference_type VARCHAR(50), reference_id UUID, created_at · idx lot_id, (reference_type, reference_id), created_at
(Tidak ada FK di `lot_id` karena bisa menunjuk ke beberapa jenis lot — polimorfik via `lot_type`.)

**processing_batches** — id, cherry_lot_id → cherry_lots, batch_code VARCHAR(50) **unik**, processing_method VARCHAR(30), input_weight_kg > 0, start_date DATE, drying_start_date, drying_end_date, output_green_bean_kg (NULL atau ≥ 0), status VARCHAR(30), timestamps · idx cherry_lot_id, status, processing_method, start_date

## Usulan berikutnya (BELUM diputuskan — diskusikan dulu)

**V8 — green_bean_lots** (draft):
```
id, processing_batch_id → processing_batches (nullable bila nanti ada pembelian GB langsung),
lot_code VARCHAR(50) unik (mis. GB-2026-0001),
initial_weight_kg NUMERIC(15,3) > 0, remaining_weight_kg ≥ 0 dan ≤ initial,
hulling_date / produced_date DATE, resting_start_date DATE,
status VARCHAR(30)  -- mis. RESTING, READY_FOR_ROASTING, DEPLETED
timestamps
```
Pertanyaan desain yang perlu dijawab:
- Apakah GreenBeanLot dibuat otomatis saat `ProcessingBatch.complete()` (satu transaksi + inventory `IN GREEN_BEAN`)?
- Bagaimana memodelkan GB grade rendah hasil rimbang (lot terpisah? flag `source`?).
- Bagaimana menampung pembelian green bean langsung (Purchase jenis lain?).

Kemudian: `green_bean_sorting_results` (V9?), `roasting_batches`, `roasted_coffee_lots`.
