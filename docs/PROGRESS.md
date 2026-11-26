# RoastFlow — Progress

> Update file ini setiap kali satu task selesai. Kode tetap sumber kebenaran; jika isi file ini berbeda dengan kode, percayai kode lalu perbaiki file ini.

**Terakhir diperbarui:** 2026-11-26 (checklist A selesai, full suite hijau)

## Posisi sekarang

Dasar ProcessingBatch **selesai** (checklist A). Full suite hijau: 115 test, 0 failure.

**Task berikutnya:** commit pekerjaan ProcessingBatch, lalu checklist B — diskusikan desain Green Bean Lot sebelum menulis migration V8.

## Ringkasan per modul

| Modul | Status | Isi |
| --- | --- | --- |
| Procurement | ✅ Selesai (scope awal) | Supplier, Farm, CoffeeVariety, Purchase, CherryLot |
| Inventory (dasar) | ✅ Dasar | Entity `InventoryTransaction`, enum, repository |
| Processing | ✅ Dasar selesai | ProcessingBatch + lifecycle + pengurangan stok cherry |
| Green Bean Lot | ✅ Dasar selesai | Dibuat otomatis saat `complete`, endpoint baca |
| Resting & Sorting | ⬜ Belum | — |
| Roasting | ⬜ Belum | — |
| Kualitas backend (security, OpenAPI, CI, README) | ⬜ Belum | — |

### Procurement
- **Supplier** — entity `new Supplier(name, phone, address)`, DTO, repository, service+impl, controller, test. Endpoint `POST/GET /api/v1/suppliers`, `GET /api/v1/suppliers/{id}`. Nama unik (case-insensitive) → 409 bila duplikat.
- **Farm** — `/api/v1/farms`: entity (name, origin), DTO, repository, service+impl, controller, test.
- **CoffeeVariety** — `/api/v1/coffee-varieties`: entity (name unik), DTO, repository, service+impl, controller, test.
- **Purchase** — `/api/v1/purchases`: relasi Supplier + Farm + CoffeeVariety; purchaseDate, pricePerKg, totalWeightKg; `totalAmount` dihitung server.
- **CherryLot** — `/api/v1/cherry-lots`: dari Purchase; lotCode unik, initialWeightKg, remainingWeightKg, status.
  - Aturan: initial > 0, remaining ≥ 0, remaining ≤ initial, initial ≤ berat purchase.
  - `decreaseRemainingWeight(quantity)` dengan validasi.
  - `findByIdForUpdate(UUID)` — pessimistic write lock.

### Inventory
- `InventoryLotType`: `CHERRY`, `GREEN_BEAN`, `ROASTED_COFFEE`.
- `InventoryTransactionType`: `IN`, `OUT_PROCESSING`, `OUT_ROASTING`, `ADJUSTMENT`.
- Repository: cari berdasarkan lot dan berdasarkan reference.
- Dipakai oleh ProcessingBatch (`OUT_PROCESSING`). Lifecycle green bean & roasted coffee belum.
- ❓ Perlu dicek di kode: apakah pembuatan CherryLot sudah mencatat transaksi `IN`?

### Processing — ProcessingBatch
- Enum (`processing/common`): `ProcessingMethod` = NATURAL, HONEY, WASHED, ANAEROBIC_NATURAL; `ProcessingStatus` = PLANNED, PROCESSING, DRYING, COMPLETED, CANCELLED.
- Lifecycle: `PLANNED --start--> PROCESSING --start-drying--> DRYING --complete--> COMPLETED`.
  - complete: dryingEndDate ≥ dryingStartDate; 0 < output ≤ input.
- Create (satu transaksi): cek batchCode unik → lock CherryLot → cek berat input ≤ remaining → simpan batch → kurangi remaining CherryLot → catat `InventoryTransaction OUT_PROCESSING` (reference ke batch) → response.
- Endpoint:

| Method | Path | Fungsi |
| --- | --- | --- |
| POST | `/api/v1/processing-batches` | Buat batch |
| GET | `/api/v1/processing-batches` | List batch |
| GET | `/api/v1/processing-batches/{id}` | Detail |
| POST | `/api/v1/processing-batches/{id}/start` | Mulai proses |
| POST | `/api/v1/processing-batches/{id}/start-drying` | Mulai jemur |
| POST | `/api/v1/processing-batches/{id}/complete` | Selesai: body `outputGreenBeanKg`, `dryingEndDate`, `hullingDate`, `greenBeanLotCode` → buat GreenBeanLot + `IN GREEN_BEAN` |

- Belum ada: aksi `cancel` (status CANCELLED ada di enum).
- `startDrying` masih memakai `LocalDate.now()`, bukan tanggal dari user (perlu task terpisah).

## Status test

| Test | Status terakhir yang tercatat |
| --- | --- |
Hasil `./mvnw clean test` 2026-11-26 (JDK 21):

| Test | Status |
| --- | --- |
| Procurement: controller (5 class), service impl (5 class), repository integration (4 class) | ✅ |
| `CherryLotTest` (domain) | ✅ 3/3 |
| `ProcessingBatchTest` (domain) | ✅ 10/10 |
| `ProcessingBatchControllerTest` | ✅ 5/5 |
| `ProcessingBatchServiceTest` (unit) | ✅ 12/12 |
| `ProcessingBatchRepositoryIntegrationTest` | ✅ 4/4 |
| `ProcessingBatchServiceIntegrationTest` (atomik) | ✅ 3/3 (Testcontainers via `@ServiceConnection`) |
| `RoastFlowApplicationTests` | ✅ 1/1 |
| **Full suite** | ✅ **115/115** |

Semua integration test terverifikasi memakai DB container (`localhost:327xx/test`), tidak ada yang memakai `localhost:5432/roastflow`.

Skenario `ProcessingBatchServiceIntegrationTest`:
1. Sukses → batch tersimpan, remaining CherryLot berkurang, ada `InventoryTransaction OUT_PROCESSING` ber-reference batch.
2. Input > remaining → ditolak, **tidak ada perubahan** di batch/CherryLot/inventory.
3. batchCode duplikat → ditolak, tidak ada perubahan.

## Checklist berikutnya

### A. Tutup ProcessingBatch
- [x] Jalankan `./mvnw clean test`, catat hasil nyata
- [x] `CoffeeVariety` no-arg constructor `protected` (semua 7 entity sudah `protected`)
- [x] Integration test service memakai DB Testcontainers (`@ServiceConnection`)
- [x] `ProcessingBatchServiceIntegrationTest` hijau (3 skenario)
- [x] `ProcessingBatchServiceTest` hijau
- [x] Full suite hijau
- [ ] Commit

### B. Green Bean Lot (lihat usulan di `docs/DATABASE.md` & `docs/DOMAIN.md`)
Keputusan desain (2026-11-26):
- Lot dibuat **otomatis saat `complete`** batch, satu transaksi + inventory `IN GREEN_BEAN`. `UNIQUE(processing_batch_id)` → 1 batch = 1 lot.
- `hullingDate` dicatat terpisah (bisa beda hari dari `dryingEndDate`, harus ≥). Resting 14 hari dihitung dari `hullingDate`.
- Status hanya `AVAILABLE`/`DEPLETED`; siap roasting **dihitung** (`isReadyForRoasting(today)`), tidak disimpan.
- `lotCode` diisi client (seperti `batchCode`); generate server via SEQUENCE = task nanti.
- GB grade rendah hasil rimbang: belum dicatat di V1.
- Modul baru `greenbean/`. `processing_batch_id NOT NULL` (pembelian GB langsung → migration baru nanti).

- [x] Diskusi & putuskan desain
- [x] Migration `V8__create_green_bean_lots.sql`
- [x] Entity `GreenBeanLot` + enum `GreenBeanLotStatus` + `GreenBeanLotTest` (11/11)
- [x] `GreenBeanLotRepository` + `GreenBeanLotRepositoryIntegrationTest` (5/5, termasuk dua constraint UNIQUE di PostgreSQL)
- [x] `complete` batch: terima `hullingDate` + `greenBeanLotCode`, buat lot + inventory `IN GREEN_BEAN` (atomik). Batch di-lock (`findByIdForUpdate`). Test: service unit 14/14, controller 7/7, integration 5/5 (sukses + rollback saat lot ditolak)
- [x] Endpoint `GET /api/v1/green-bean-lots`, `/{id}` (response berisi `restingEndDate`)
- [x] Update `docs/DATABASE.md` (V8) + ADR-010, ADR-011

### C. Resting & Sorting
- [ ] Resting minimal 14 hari sebelum boleh di-roast (aturan domain)
- [ ] Sorting GOOD / DEFECT, rekonsiliasi berat (GOOD + DEFECT ≤ berat sumber)

### D. Roasting
- [ ] RoastingBatch: input green bean & output roasted aktual, roasting loss
- [ ] Inventory `OUT_ROASTING` (green bean) + `IN` (roasted coffee)
- [ ] Traceability sampai supplier/farm

### E. Kualitas backend
- [x] Standardisasi error response: `BusinessRuleViolationException` (422), `InvalidStateTransitionException` (409), plus 400/404/405/415 untuk error framework, `DataIntegrityViolationException` → 409, 500 di-log. `GlobalExceptionHandlerTest` 8/8
- [ ] OpenAPI/Swagger
- [ ] Pagination & filtering list endpoint
- [ ] Samakan image test: `SupplierRepositoryIntegrationTest` masih `postgres:latest` → `postgres:18`
- [ ] (opsional) Satu base class / `@ServiceConnection` bersama untuk semua integration test
- [ ] Spring Security + JWT
- [ ] Docker Compose (postgres versi fix, bukan `latest`)
- [ ] GitHub Actions CI
- [ ] README portfolio + diagram + ADR

## Log sesi

<!-- Tambahkan entri terbaru di atas. Format: tanggal — apa yang dikerjakan — hasil test — catatan -->
- 2026-11-26 — Tutup checklist A. Perbaikan: syntax error `CoffeeVariety.id`, `@ServiceConnection` di `ProcessingBatchServiceIntegrationTest`. Hasil: 115/115 hijau. Catatan: (1) Maven sebelumnya memakai Java 8 (default Arch) → wajib JDK 21; (2) setelah upgrade kernel Arch, reboot dulu — tanpa itu Docker gagal (`veth ... operation not supported`); (3) sebelum fix, `ProcessingBatchServiceIntegrationTest` terhubung ke DB development dan `deleteAll()` menghapus datanya — container dibuat tapi tidak di-wire ke Spring; (4) error `.class does not exist` sekali muncul, flaky karena bentrok dengan auto-build VS Code di `target/`.
- 2026-11-26 — Migrasi konteks dari ChatGPT ke Claude Code. Belum ada perubahan kode.
