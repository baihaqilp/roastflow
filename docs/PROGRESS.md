# RoastFlow — Progress

> Update file ini setiap kali satu task selesai. Kode tetap sumber kebenaran; jika isi file ini berbeda dengan kode, percayai kode lalu perbaiki file ini.
> Urutan resmi phase: `AGENTS.md` §11 (penomoran Phase 0–7 di `CLAUDE.md` §11).

**Terakhir diperbarui:** 2026-11-26 (Phase 0 / M8 selesai)

## Posisi sekarang

**Phase 0 — Foundation & Test Safety.** Dasar Procurement, Processing, dan Green Bean Lot sudah ada, tapi audit 2026-11-26 menemukan masalah fondasi yang harus diperbaiki sebelum fitur yang bergantung padanya.

**Task berikutnya:** K1 — refactor akses lintas modul `ProcessingBatchServiceImpl` ke service contract procurement & greenbean.

## Roadmap per phase

Item dengan kode (H1, M4, ...) merujuk ke temuan audit 2026-11-26. K1–K6 merujuk ke keputusan di `CLAUDE.md` §12.

### Phase 0 — Foundation & Test Safety (🔄 aktif)
- [x] Instruksi agent: `AGENTS.md` + `CLAUDE.md` (hierarki, roadmap, keputusan K1–K6)
- [x] **H3** Isolasi datasource test: `src/test/resources/config/application.yaml` mengosongkan datasource; `TestDatasourceIsolationTest` 2/2 (mutation check: tanpa guard kedua test gagal). `./mvnw clean verify` 159/159
- [x] **M8** Satu konfigurasi Testcontainers bersama: `TestcontainersConfiguration` (`postgres:18`) di-`@Import` 7 integration test; `@Container`/`@DynamicPropertySource`/`@ActiveProfiles("test")` dihapus. Container per run 8 → 2. Mutation check: tanpa `@Import` test gagal, 0 koneksi `localhost:5432`. `./mvnw clean verify` 159/159
- [ ] **K1** Refactor akses lintas modul: `ProcessingBatchServiceImpl` → service contract procurement & greenbean, bukan repository-nya
- [ ] **L1** `startDrying` menerima tanggal dari operator, bukan `LocalDate.now()`
- [ ] **M7** `InventoryTransactionType.OUT_DRYING` → `OUT_ROASTING` (cek data yang ada dulu)
- [ ] **M4** `@Size`/`@Digits` di semua request DTO sesuai panjang & presisi kolom
- [ ] **M1** Actuator `health.show-details` tidak `always`
- [ ] Kebersihan kecil: **L3** `FarmServiceImpl.findById` readOnly, **L6** `roasting/model/entity.java` kosong, **I4** typo "charactees"

### Phase 1 — Procurement & Inventory Integrity
- [ ] **H1** Pembuatan CherryLot mencatat `IN CHERRY` dalam transaksi yang sama
- [ ] **H2** Total CherryLot per Purchase ≤ berat purchase (dengan lock, bukan hanya cek per lot)
- [ ] **M5** Aturan skala & rounding `totalAmount` (NUMERIC(18,2)) eksplisit + test
- [ ] **M6** Keunikan di DB: nama supplier/farm, kode lot/batch case-insensitive (migration baru)
- [ ] Test concurrency untuk lock stok (dua request bersamaan pada lot yang sama)
- [ ] **L2** Timeout untuk pessimistic lock
- [ ] **L7** `CherryLot.status` → enum + transisi (mis. DEPLETED), samakan panjang kolom
- [ ] **L8/L9** Validasi tanggal; CHECK output batch selaras dengan domain (> 0)
- [ ] **K3** Pembelian green bean langsung → GreenBeanLot tanpa ProcessingBatch (migration melonggarkan `processing_batch_id`, ADR-010 diperbarui)

### Phase 2 — Processing Management
- [ ] **K2** Lifecycle per metode (Natural, Honey, Washed, Anaerobic Natural) — butuh input bisnis pemilik
- [ ] Aksi `cancel` (status CANCELLED sudah ada di enum) — putuskan perlakuan stok cherry
- [ ] **K4** Putuskan: berat reject rimbang dicatat sebagai angka laporan di batch (tanpa stok)? — belum diputuskan

### Phase 3 — Green Bean & Sorting
- [ ] Putuskan letak Sorting (di `greenbean/` atau modul sendiri) berdasarkan domain model
- [ ] Sorting GOOD / DEFECT dengan rekonsiliasi berat (GOOD + DEFECT ≤ berat sumber); desain bisa ditambah dimensi lain (**K6** sortasi ukuran)
- [ ] **K4** Bila disetujui: lot green bean grade rendah dari reject (ganti `UNIQUE(processing_batch_id)`)
- [ ] (opsional) Kode lot green bean di-generate server (SEQUENCE)

### Phase 4 — Roasting Management
- [ ] RoastingBatch: input green bean & output roasted aktual, roasting loss aktual
- [ ] Validasi resting ≥ 14 hari (`GreenBeanLot.isReadyForRoasting`)
- [ ] Inventory `OUT_ROASTING` (green bean) + `IN ROASTED_COFFEE`

### Phase 5 — End-to-End Business Workflow
- [ ] Test end-to-end purchase → cherry → processing → green bean → sorting → roasting
- [ ] Rekonsiliasi saldo stok dari ledger
- [ ] Endpoint traceability (backward & forward)

### Phase 6 — Security & Production Readiness
- [ ] **C1** Spring Security + autentikasi + otorisasi deny-by-default sesuai aktor (`docs/DOMAIN.md` §9)
- [ ] Tinjau actuator, CORS, CSRF, rate limiting, resource ownership (IDOR)
- [ ] Secrets & konfigurasi per environment; **L5** `compose.yaml` (versi fix, kredensial cocok)
- [ ] Backup & restore teruji, HTTPS, deployment, monitoring

### Phase 7 — Quality, Documentation & Portfolio
- [ ] **H4** GitHub Actions CI (`./mvnw verify` + Testcontainers)
- [ ] Coverage (JaCoCo), dependency scanning
- [ ] **M2** Perbaiki N+1 di list Purchase; **M3** pagination list endpoint
- [ ] OpenAPI, README, ERD, diagram arsitektur & workflow, setup lokal yang reproducible
- [ ] **L4** Konsistensi gaya controller (`ResponseEntity`/`Location`)

## Ringkasan per modul (kondisi kode saat ini)

| Modul | Status | Isi |
| --- | --- | --- |
| Procurement | ✅ Scope awal | Supplier, Farm, CoffeeVariety, Purchase, CherryLot (create, list, detail) |
| Inventory | ⚠️ Sebagian | `InventoryTransaction` dicatat untuk `OUT_PROCESSING` (cherry) dan `IN` (green bean). **Belum** untuk `IN` cherry (H1) |
| Processing | ✅ Dasar | ProcessingBatch + lifecycle sementara (K2) + pengurangan stok cherry |
| Green Bean | ✅ Dasar | GreenBeanLot dibuat otomatis saat `complete`, endpoint baca |
| Sorting | ⬜ Belum | — |
| Roasting | ⬜ Belum | — |
| Security / CI / docs portfolio | ⬜ Belum | — |

### Procurement
- **Supplier** — `/api/v1/suppliers`: nama unik case-insensitive di service (belum di DB, M6) → 409 bila duplikat.
- **Farm** — `/api/v1/farms`: name, origin.
- **CoffeeVariety** — `/api/v1/coffee-varieties`: nama unik (DB UNIQUE case-sensitive).
- **Purchase** — `/api/v1/purchases`: Supplier + Farm + CoffeeVariety; purchaseDate, pricePerKg, totalWeightKg; `totalAmount` dihitung server (skala belum eksplisit, M5).
- **CherryLot** — `/api/v1/cherry-lots`: dari Purchase; lotCode unik, initialWeightKg, remainingWeightKg, status (String).
  - Aturan: initial > 0, remaining ≥ 0, remaining ≤ initial, initial ≤ berat purchase **per lot** (total per purchase belum dicek, H2).
  - `decreaseRemainingWeight(quantity)`; `findByIdForUpdate(UUID)` pessimistic lock.

### Inventory
- `InventoryLotType`: `CHERRY`, `GREEN_BEAN`, `ROASTED_COFFEE`.
- `InventoryTransactionType` (kode): `IN`, `OUT_PROCESSING`, `OUT_DRYING`, `ADJUSTMENT` — `OUT_DRYING` seharusnya `OUT_ROASTING` (M7).
- Repository: cari berdasarkan lot dan berdasarkan reference.

### Processing — ProcessingBatch
- Enum (`processing/common`): `ProcessingMethod` = NATURAL, HONEY, WASHED, ANAEROBIC_NATURAL; `ProcessingStatus` = PLANNED, PROCESSING, DRYING, COMPLETED, CANCELLED.
- Lifecycle (sementara, K2): `PLANNED --start--> PROCESSING --start-drying--> DRYING --complete--> COMPLETED`.
- Create (satu transaksi): cek batchCode unik → lock CherryLot → cek berat input ≤ remaining → simpan batch → kurangi CherryLot → `OUT_PROCESSING`.
- Complete (satu transaksi): cek kode lot unik → lock batch → `batch.complete()` → buat GreenBeanLot → `IN GREEN_BEAN` (ADR-010).

| Method | Path | Fungsi |
| --- | --- | --- |
| POST | `/api/v1/processing-batches` | Buat batch |
| GET | `/api/v1/processing-batches` | List batch |
| GET | `/api/v1/processing-batches/{id}` | Detail |
| POST | `/api/v1/processing-batches/{id}/start` | Mulai proses |
| POST | `/api/v1/processing-batches/{id}/start-drying` | Mulai jemur (tanggal masih `LocalDate.now()`, L1) |
| POST | `/api/v1/processing-batches/{id}/complete` | Body `outputGreenBeanKg`, `dryingEndDate`, `hullingDate`, `greenBeanLotCode` → buat GreenBeanLot + `IN GREEN_BEAN` |

### Green Bean — GreenBeanLot
- Keputusan desain: ADR-010 di `docs/DECISIONS.md`, skema di `docs/DATABASE.md`.
- `hullingDate ≥ dryingEndDate`; resting 14 hari dari `hullingDate` (`getRestingEndDate`, `isReadyForRoasting(today)`), tidak disimpan sebagai status.
- Status `AVAILABLE`/`DEPLETED`. `lotCode` diisi client. `UNIQUE(processing_batch_id)` → 1 batch = 1 lot (lihat K4).
- Reject rimbang tidak masuk inventory green bean untuk sementara (K4).

| Method | Path | Fungsi |
| --- | --- | --- |
| GET | `/api/v1/green-bean-lots` | List lot |
| GET | `/api/v1/green-bean-lots/{id}` | Detail (berisi `restingEndDate`) |

### Error response
- `BusinessRuleViolationException` → 422, `InvalidStateTransitionException` → 409, error framework → 400/404/405/415, `DataIntegrityViolationException` → 409, sisanya 500 + log (ADR-011, tabel lengkap di `CLAUDE.md` §6).

## Status test

Hasil terakhir yang benar-benar dijalankan: `./mvnw clean test` 2026-11-26 sebelum commit `9da372f` → **157/157 lulus** (JDK 21). Ini baseline historis, bukan bukti untuk perubahan sesudahnya. Coverage belum diukur (belum ada JaCoCo).

| Area | Test |
| --- | --- |
| Domain | `CherryLotTest` 3, `ProcessingBatchTest` 10, `GreenBeanLotTest` 12 |
| Service unit | procurement 5 class, `ProcessingBatchServiceTest` 14, `GreenBeanLotServiceImplTest` 3 |
| Controller | procurement 5 class, `ProcessingBatchControllerTest` 12, `GreenBeanLotControllerTest` 3, `GlobalExceptionHandlerTest` 8 |
| Repository integration | procurement 4 class, `ProcessingBatchRepositoryIntegrationTest` 4, `GreenBeanLotRepositoryIntegrationTest` 5 |
| Service integration | `ProcessingBatchServiceIntegrationTest` 5 (create atomik, rollback, complete + rollback) |

Semua integration test terverifikasi memakai DB container (`localhost:327xx/test`). Belum ada test concurrency (lihat Phase 1).

## Log sesi

- 2026-11-26 — Phase 0 / M8: container test dipusatkan di `TestcontainersConfiguration` (`postgres:18`, `org.testcontainers.postgresql.PostgreSQLContainer`), semua integration test memakai `@Import`. Hasil: `./mvnw clean verify` 159/159, 0 `postgres:latest`, 0 `localhost:5432`, 2 container (satu per context `@DataJpaTest` dan `@SpringBootTest`).
<!-- Tambahkan entri terbaru di atas. Format: tanggal — apa yang dikerjakan — hasil test — catatan -->
- 2026-11-26 — Phase 0 / H3: guard datasource test di `src/test/resources/config/application.yaml` + `TestDatasourceIsolationTest`. Hasil: `./mvnw clean verify` 159/159, 0 koneksi ke `localhost:5432`. Catatan: `config/` dipakai karena `src/test/resources/application.yaml` akan menggantikan seluruh config utama.
- 2026-11-26 — Audit read-only (temuan C1, H1–H4, M1–M8, L1–L9, I1–I5). `AGENTS.md` ditambahkan; `CLAUDE.md` diperbarui (hierarki instruksi, roadmap Phase 0–7, keputusan K1–K6); `PROGRESS.md` disusun ulang per phase. Tidak ada perubahan kode, jadi test tidak dijalankan ulang.
- 2026-11-26 — Green Bean Lot (V8, entity, repository, dibuat otomatis saat `complete`, endpoint baca) + standardisasi error response (ADR-010, ADR-011). Hasil: 157/157 hijau. Catatan: versi pertama `GlobalExceptionHandlerTest` lulus palsu karena controller dummy tanpa `@RestController`.
- 2026-11-26 — Tutup dasar ProcessingBatch. Perbaikan: syntax error `CoffeeVariety.id`, `@ServiceConnection` di `ProcessingBatchServiceIntegrationTest`. Hasil: 115/115 hijau. Catatan: (1) Maven sebelumnya memakai Java 8 (default Arch) → wajib JDK 21; (2) setelah upgrade kernel Arch, reboot dulu — tanpa itu Docker gagal (`veth ... operation not supported`); (3) sebelum fix, `ProcessingBatchServiceIntegrationTest` terhubung ke DB development dan `deleteAll()` menghapus datanya — container dibuat tapi tidak di-wire ke Spring; (4) error `.class does not exist` sekali muncul, flaky karena bentrok dengan auto-build VS Code di `target/`.
- 2026-11-26 — Migrasi konteks dari ChatGPT ke Claude Code. Belum ada perubahan kode.
