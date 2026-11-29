# RoastFlow — Progress

> Update file ini setiap kali satu task selesai. Kode tetap sumber kebenaran; jika isi file ini berbeda dengan kode, percayai kode lalu perbaiki file ini.
> Urutan resmi phase: `AGENTS.md` §11 (penomoran Phase 0–7 di `CLAUDE.md` §11).

**Terakhir diperbarui:** 2026-11-28 (Phase 5 selesai, kecuali traceability maju)

## Posisi sekarang

**Phase 6 — Security & Production Readiness.** Phase 0–5 selesai 2026-11-28 (traceability maju ditunda).

**Task berikutnya:** frontend langkah 4b — rekonsiliasi, traceability, kelola user.

## Roadmap per phase

Item dengan kode (H1, M4, ...) merujuk ke temuan audit 2026-11-26. K1–K6 merujuk ke keputusan di `CLAUDE.md` §12.

### Phase 0 — Foundation & Test Safety (✅ selesai 2026-11-28)
- [x] Instruksi agent: `AGENTS.md` + `CLAUDE.md` (hierarki, roadmap, keputusan K1–K6)
- [x] **H3** Isolasi datasource test: `src/test/resources/config/application.yaml` mengosongkan datasource; `TestDatasourceIsolationTest` 2/2 (mutation check: tanpa guard kedua test gagal). `./mvnw clean verify` 159/159
- [x] **M8** Satu konfigurasi Testcontainers bersama: `TestcontainersConfiguration` (`postgres:18`) di-`@Import` 7 integration test; `@Container`/`@DynamicPropertySource`/`@ActiveProfiles("test")` dihapus. Container per run 8 → 2. Mutation check: tanpa `@Import` test gagal, 0 koneksi `localhost:5432`. `./mvnw clean verify` 159/159
- [x] **K1** Akses lintas modul lewat service contract (ADR-012): `CherryLotService.consumeForProcessing`, `GreenBeanLotService.createFromProcessingBatch`, `InventoryService.record` (baru, `MANDATORY`). 0 import repository lintas modul di `src/main`. `./mvnw clean verify` 168/168
- [x] **L1** `start-drying` wajib body `{ "dryingStartDate" }` (`StartDryingRequest`); entity menolak null dan tanggal sebelum `startDate` (422). 0 `LocalDate.now()` di `src/main`. `./mvnw clean verify` 174/174. Validasi tanggal masa depan menyusul di L8
- [x] **M7** `OUT_DRYING` → `OUT_ROASTING`. DB dev dicek read-only: 0 baris `inventory_transactions`, jadi tanpa migration. `InventoryEnumPersistenceTest` mengunci nama enum yang tersimpan. `./mvnw clean verify` 176/176
- [x] **M4** `@Size(max = 50)` kode lot/batch, `@Digits(12,3)` semua berat, `@Digits(13,2)` `pricePerKg`, `address` `@Size(max = 500)` (aturan baru, kolom `TEXT`, disetujui pemilik). Desimal berlebih → 400, bukan dibulatkan diam-diam oleh DB. +16 controller test; mutation check: tanpa constraint 12 test gagal. `./mvnw clean verify` 192/192
- [x] **M1** `health.show-details: never` (bukan `when-authorized`; akses detail diputuskan di Phase 6 bersama Security). `ActuatorHealthIntegrationTest` memastikan `/actuator/health` hanya `{"status":"UP"}`; mutation check: dengan `always` test gagal dan menampilkan vendor DB + path disk. `./mvnw clean verify` 193/193
- [x] Kebersihan kecil: **L3** `FarmServiceImpl.findById` `readOnly = true` (sama dengan method baca lain), **L6** placeholder kosong `roasting/model/entity.java` dihapus, **I4** typo diperbaiki di M4. `./mvnw clean verify` 193/193

### Phase 1 — Procurement & Inventory Integrity (✅ selesai 2026-11-28)
- [x] **H1** `CherryLotServiceImpl.create` mencatat `IN CHERRY` (reference `PURCHASE` + purchase id) lewat `InventoryService` di transaksi yang sama. `CherryLotServiceIntegrationTest` 2 (baris ledger + rollback bersama). Mutation check: tanpa `record` 2 test gagal; dengan `REQUIRES_NEW` test rollback gagal (ledger yatim). `./mvnw clean verify` 196/196
- [x] **H2** Total berat awal CherryLot per Purchase ≤ berat purchase: lock baris purchase (`findByIdForUpdate`) + `sumInitialWeightKgByPurchaseId` + `Purchase.ensureCanAllocate` (422 dengan angka sisa). Concurrency test pertama: dua lot 6 kg bersamaan pada purchase 10 kg → tepat 1 lolos; tanpa lock gagal 5/5 run. ADR-007 diperluas. `./mvnw clean verify` 204/204
- [x] **M5** `totalAmount` dibulatkan di `Purchase` (`HALF_UP`, 2 desimal, ADR-013); `0.00` atau > `NUMERIC(18,2)` → 422 (sebelumnya 409 dari DB). Bug yang tertutup: response create berisi 5 desimal, GET berisi 2. Mutation check: tanpa pembulatan 7 test gagal. `./mvnw clean verify` 211/211
- [x] **M6** V9: 6 unique index `lower(...)` (supplier/farm/varietas, kode cherry lot/batch/green bean lot). DB dev dicek read-only: 0 duplikat. `CaseInsensitiveUniqueIndexIntegrationTest` 6 (native insert melewati pre-check service); tanpa V9 6/6 gagal. `./mvnw clean verify` 230/230
- [x] Test concurrency pengurangan stok saat processing: dua batch 6 kg bersamaan pada CherryLot 10 kg → tepat 1 lolos, sisa 4 kg, 1 baris ledger. Mutation check: tanpa `findByIdForUpdate` gagal 5/5 (lost update, 2 batch lolos). `./mvnw clean verify` 212/212
- [x] **L2** Hint `jakarta.persistence.lock.timeout` 3000 ms di 3 `findByIdForUpdate`; `PessimisticLockingFailureException` → 409 (sebelumnya akan 500, dan request menunggu tanpa batas). Test: transaksi lain memegang lock → `create` gagal dalam 2,5–10 s; mutation check tanpa hint: test gagal. `./mvnw clean verify` 214/214
- [x] **L7** `CherryLotStatus` (`AVAILABLE`/`DEPLETED`, pola sama dengan `GreenBeanLot`); otomatis `DEPLETED` saat sisa 0. Entity `length = 20` = kolom DB (tanpa migration; DB dev: 1 lot `AVAILABLE` 10/10 kg). JSON response tidak berubah. Mutation check: tanpa transisi 2 test gagal. `./mvnw clean verify` 216/216
- [x] **L8** Tanggal: mulai proses ≥ tanggal beli cherry (`CherryLot.ensureProcessableOn`, dicek di `consumeForProcessing` setelah lock, 422); `@PastOrPresent` untuk tanggal beli, mulai/selesai jemur, hulling (400); mulai proses boleh di masa depan (`PLANNED`). Aturan disetujui pemilik. Mutation check: 6 test gagal. `./mvnw clean verify` 224/224
- [x] **L9** V10: CHECK `output_green_bean_kg IS NULL OR > 0` (DB dev: 0 batch). Test native update ke 0 ditolak; tanpa V10 gagal. `./mvnw clean verify` 231/231
- [x] **K3** V11 + `POST /green-bean-lots`: purchase `GREEN_BEAN` → GreenBeanLot (ledger `IN GREEN_BEAN` reference `PURCHASE`), batas alokasi dengan lock purchase, hulling penjual opsional (resting dari tanggal beli bila tidak diketahui), commodity salah → 422 di dua arah, CHECK tepat satu sumber. Mutation check: tanpa cek commodity gagal 3/3; tanpa lock concurrency test gagal 2/3 (race tidak deterministik). `./mvnw clean verify` 248/248

### Phase 2 — Processing Management (✅ selesai 2026-11-28)
- [x] **K2** V12 `processing_steps` + `POST/GET /processing-batches/{id}/steps` (ADR-014): urutan per metode di `ProcessingMethod`, wajib dan berurutan, `start-drying` setelah tahap terakhir, tanggal tidak mundur, berat opsional > 0, catatan ≤ 500. Mutation check: tanpa cek urutan/kelengkapan 3 test gagal. `./mvnw clean verify` 265/265
- [x] Aksi `cancel` (V13, ADR-015): `PLANNED` → cherry kembali + ledger `IN` reference `PROCESSING_BATCH_CANCELLATION`; `PROCESSING` → cherry susut; `DRYING`+ → 409; tanggal & alasan wajib. Mutation check: tanpa pengembalian 2 test gagal. `./mvnw clean verify` 278/278
- [x] **K4** Berat setelah rimbang dicatat di tahap `SORTING` (opsional); reject = input − berat itu, angka laporan tanpa stok (ADR-014)

### Phase 3 — Green Bean & Sorting (✅ selesai 2026-11-28)
- [x] Sorting di `greenbean/` (ADR-016)
- [x] Sorting (V14): `POST/GET /green-bean-lots/{id}/sortings`, sebagian lot, setelah resting, lot anak GOOD/DEFECT, GOOD + DEFECT ≤ input (domain + CHECK), unaccounted dilaporkan; disposisi DEFECT `POST /green-bean-lots/{id}/dispositions`. Ledger `OUT_SORTING`/`IN`/`OUT_DISPOSAL`. K6 siap sebagai kolom tambahan. Mutation check: 2 test gagal. `./mvnw clean verify` 295/295
- [ ] **K4** (ditunda) lot green bean dari reject rimbang — saat ini reject hanya angka laporan (ADR-014)
- [ ] (opsional) Kode lot green bean di-generate server (SEQUENCE)

### Phase 4 — Roasting Management (✅ selesai 2026-11-28)
- [x] RoastingBatch (V15, ADR-017): `POST/GET /roasting-batches`, satu lot GOOD, input/output aktual, loss kg & %, roast level, catatan profil; output < input (domain + CHECK). Mutation check: 4 test gagal. `./mvnw clean verify` 313/313
- [x] Resting ≥ 14 hari dan tanggal roasting ≥ tanggal sorting (`GreenBeanLot.consumeForRoasting`)
- [x] Inventory `OUT_ROASTING` (green bean) + `IN ROASTED_COFFEE`, reference `ROASTING_BATCH`, satu transaksi

### Phase 5 — End-to-End Business Workflow (✅ selesai 2026-11-28; traceability maju 2026-11-29)
- [x] `EndToEndWorkflowIntegrationTest`: supplier → purchase → cherry lot → batch NATURAL (tahap SORTING) → jemur → green bean → sorting GOOD/DEFECT → roasting, lewat service contract; saldo ledger (IN − OUT) = sisa stok di 5 lot. Mutation check: tanpa `OUT_SORTING` test gagal di lot sumber. `./mvnw clean verify` 314/314
- [x] Rekonsiliasi (ADR-018): `GET /api/v1/inventory/reconciliation` lewat `LotStockProvider` per modul; melaporkan lot tanpa ledger, ledger tanpa lot, dan selisih saldo. Mutation check: 2 test gagal. `./mvnw clean verify` 319/319
- [x] Traceability mundur (ADR-019): `GET /roasting-batches/{id}/traceability`, `GET /green-bean-lots/{id}/traceability` (lineage lot + origin batch/tahap/cherry/purchase atau purchase langsung). Mutation check: 2 test gagal. `./mvnw clean verify` 321/321
- [x] Traceability maju (ADR-028, 2026-11-29; modul baru + cakupan purchase & farm disetujui pemilik): `GET /traceability/purchases/{id}`, `/traceability/farms/{id}`; pohon sampai roasting/disposisi + total terukur; query per tingkat, bukan per node. `ForwardTraceabilityIntegrationTest` 7. Mutation check: 5 mutasi → test gagal. `./mvnw clean verify` 411/411
- [x] Tipe ledger berarah: `ADJUSTMENT` → `ADJUSTMENT_IN`/`ADJUSTMENT_OUT` + `isInbound()` (ADR-018). Test arah semua tipe; mutation check: tanpa `ADJUSTMENT_IN` di query test gagal. `./mvnw clean verify` 322/322
- [x] Penimbangan ulang (V16, ADR-020): `POST/GET /green-bean-lots/{id}/weighings`, `POST/GET /roasted-coffee-lots/{id}/weighings`; selisih → `ADJUSTMENT_IN`/`OUT`, rekonsiliasi tetap cocok; berat timbang ≤ berat awal. Mutation check: 2 test gagal. `./mvnw clean verify` 332/332

### Phase 6 — Security & Production Readiness (🔄 aktif)
- [x] **C1** Spring Security (V17, ADR-021): login/refresh/logout, JWT 15 menit, refresh token hash + rotasi + deteksi pemakaian ulang, BCrypt, Owner pertama dari env, deny-by-default per peran (`docs/DOMAIN.md` §9). `SecurityIntegrationTest` 12, `OwnerBootstrapTest` 4, `JwtConfigurationTest` 3. Mutation check: tanpa `noRollbackFor` dan dengan aturan longgar, test gagal. `./mvnw clean verify` 351/351
- [x] Batas percobaan login (ADR-021): 5 gagal per username+IP, 20 per IP, jendela 15 menit → 429 + `Retry-After`; tidak bisa dipakai mengunci Owner dari mesin lain. Mutation check: kunci tanpa IP dan tanpa pengecekan → test gagal. `./mvnw clean verify` 358/358
- [x] Manajemen user (ADR-021): `POST/GET /users`, `/users/{id}/disable|enable|reset-password` (Owner, hanya operator), `POST /auth/change-password` (semua user); sesi dicabut saat nonaktif/reset/ganti; `PasswordPolicy` 12 karakter–72 byte. Mutation check: 3 aturan, satu awalnya lolos lalu test diperkuat. `./mvnw clean verify` 365/365
- [x] Jejak "siapa" (V18, ADR-022): `created_by` otomatis via JPA Auditing di 15 tabel termasuk ledger, + aktor per transisi batch. Mutation check: tanpa `@EnableJpaAuditing` dan tanpa aktor transisi → test gagal. `./mvnw clean verify` 367/367
- [ ] Tinjau actuator, CORS, CSRF, rate limiting, resource ownership (IDOR)
- [x] Secrets & konfigurasi per environment; **L5** `compose.yaml` (ADR-024): Caddy HTTPS → app (Dockerfile, non-root) → PostgreSQL 18; `.env` gitignored, `.env.example`; forward headers. Diuji nyata dalam project terpisah lalu dihapus
- [x] Backup & restore teruji (ADR-023, `docs/OPERATIONS.md`): `scripts/backup.sh`, `verify-backup.sh` (restore di container sementara), `restore.sh` (hanya ke DB baru). Diuji pada DB dev nyata; `BackupRestoreIntegrationTest` 2. Mutation check: "Restore OK" tanpa restore → gagal. `./mvnw clean verify` 369/369
- [x] HTTPS lewat Caddy (`tls internal` untuk LAN, Let's Encrypt untuk domain) — runbook `docs/OPERATIONS.md` §5
- [x] Salinan backup terenkripsi ke luar PC + pemantauan + peringatan Telegram (ADR-027): `offsite-copy.sh`, `healthcheck.sh`, `notify.sh`, `nightly.sh`, systemd timer di `deploy/systemd/`. `OperationsScriptsTest` 11; test salinan rusak menemukan bug `.partial` tertinggal (diperbaiki). Mutation check: 4 mutasi → test gagal. **Aksi pemilik:** buat passphrase + bot Telegram, isi `~/.config/roastflow/ops.env`, aktifkan timer (`docs/OPERATIONS.md` §2, §6)
- [x] Frontend langkah 1 (ADR-029, desain disetujui pemilik): satu origin tanpa CORS (`.cors(disable)` + test), refresh token di cookie HttpOnly/Secure/SameSite=Strict untuk browser, `X-Refresh-Token-Transport: body` untuk client lain, refresh cookie ditolak 403 bila `Sec-Fetch-Site` bukan `same-origin`. `RefreshTokenCookieIntegrationTest` 8. Mutation check: 4 mutasi → test gagal. `./mvnw clean verify` 419/419
- [x] Frontend langkah 2 (ADR-029, tooling npm disetujui pemilik): `frontend/` React/TS/Vite/Mantine, login + pemulihan sesi dari cookie, ganti password, daftar/buat processing batch, detail batch dengan hanya aksi berikutnya yang sah; `GET /processing-batches/methods` (baru); Caddy menyajikan SPA + CSP; CI job frontend (audit, cek drift tipe API, typecheck, test, build). Frontend 14 test; mutation check 3 → test gagal. Uji stack nyata + Chrome headless: 0 pelanggaran CSP. `./mvnw clean verify` 421/421
- [x] Frontend langkah 3: alur roasting operator (siap roasting, catat roasting dengan perkiraan susut, daftar/detail roasting, timbang ulang roasted coffee, asal-usul). Backend: filter `?grade=&status=` di `GET /green-bean-lots` (PostgreSQL test untuk parameter enum null); nama record ganda `TracedPurchase` diperbaiki + `ApiSchemaNameUniquenessTest`. Bug input berat desimal ditemukan test komponen dan diperbaiki (`WeightInput`). Frontend 22 test; mutation check 4 → test gagal. `./mvnw clean verify` 425/425
- [x] Frontend langkah 4a: layar Owner — data master (supplier/farm/varietas), purchase + alokasi ke cherry lot / lot green bean, green bean (filter, sortir dengan pratinjau tak terhitung, disposisi DEFECT, timbang ulang). Frontend 31 test; mutation check 3 → test gagal. Tanpa perubahan backend
- [ ] Frontend langkah 4b: rekonsiliasi, pohon traceability maju, kelola user

### Phase 7 — Quality, Documentation & Portfolio (🔄 aktif)
- [x] **H4** GitHub Actions CI (`.github/workflows/ci.yml`): `./mvnw verify` di setiap push/PR ke master, Temurin 21 + cache Maven, token read-only, ringkasan jumlah test di halaman run, laporan Surefire diunggah bila gagal. Run pertama hijau (±1 menit, sama dengan lokal)
- [x] Coverage JaCoCo 0.8.16 (disetujui pemilik): laporan di `verify`, batas minimum 90% baris / 80% branch (aktual 94,0% / 86,3%), ringkasan + laporan HTML di CI. Mutation check: batas 99% → build gagal. Celah terbesar saat itu (controller sorting/disposisi/penimbangan) ditutup 2026-11-29
- [x] Dependency scanning: Dependabot (`.github/dependabot.yml`, disetujui pemilik) untuk Maven dan GitHub Actions, mingguan, maks 5 PR, minor/patch digabung, major terpisah; setiap PR diuji CI. **Aksi pemilik:** nyalakan Dependabot alerts di Settings → Code security
- [x] **M2** N+1 di list Purchase: `findAllWithDetails` (`@EntityGraph` supplier/farm/variety). `PurchaseQueryCountIntegrationTest` menghitung statement via Hibernate Statistics: 3 purchase = 10 query sebelum, 1 sesudah. List lain dicek: hanya membaca id relasi (proxy, tanpa query). `./mvnw clean verify` 389/389
- [x] **M3** pagination (ADR-026, disetujui pemilik): 9 list utama → `PageResponse`, `PageQuery` 0/20, size ≤ 100 → 400, urutan tetap per resource + `id`. Ditemukan sekalian: N+1 di list roasting (roasted lot per batch) → satu query `IN`. `PaginationIntegrationTest` 3, test jumlah statement 1 baris = 3 baris (purchase, roasting). Mutation check: 4 mutasi → test gagal. `./mvnw clean verify` 393/393
- [x] README (English): alur bisnis + diagram arsitektur (Mermaid), highlight berbasis ADR, testing, cara menjalankan, ringkasan API; dependency modul dicek dari import nyata
- [x] OpenAPI (ADR-025, springdoc 3.2.0 disetujui pemilik): spec + Swagger UI dari controller yang ada, skema bearer JWT, mati secara default (`ROASTFLOW_API_DOCS_ENABLED`); saat mati → 401. `ApiDocsDisabledIntegrationTest` 1, `ApiDocsEnabledIntegrationTest` 4. Mutation check: 2 test gagal. `./mvnw clean verify` 374/374
- [x] Controller test sorting/disposisi/penimbangan/traceability: `GreenBeanLotControllerTest` 10 → 19 (201 + `Location`, request sampai ke service, 422, 404), `RoastedCoffeeLotControllerTest` 5 (baru). Kedua controller 100% baris. Mutation check: 3 mutasi controller → 4 test gagal. `./mvnw clean verify` 388/388
- [x] ERD (Mermaid) di `docs/DATABASE.md`: dibuat dari katalog PostgreSQL setelah V1–V18 diterapkan ke container sementara; dicek otomatis 17/17 tabel dan semua FK non-aktor tergambar, sintaks lolos parser Mermaid. Bagian usang `DATABASE.md` diperbaiki (V19 berikutnya, status cherry lot, sumber/grade green bean lot, usulan yang sudah selesai)
- [x] **L4** Gaya controller: 5 create procurement kini 201 + `Location` ke item (sebelumnya `@ResponseStatus` tanpa header), `FarmController.creae` → `create`, pembungkus `ResponseEntity.ok` di processing dihapus; aturan dicatat di `CLAUDE.md` §6. Mutation check: path `Location` salah → 2 test gagal. `./mvnw clean verify` 393/393

## Ringkasan per modul (kondisi kode saat ini)

| Modul | Status | Isi |
| --- | --- | --- |
| Procurement | ✅ Scope awal | Supplier, Farm, CoffeeVariety, Purchase, CherryLot (create, list, detail) |
| Inventory | ✅ Ledger + rekonsiliasi + penimbangan ulang | Ledger untuk semua perpindahan stok (cherry, green bean, sorting, disposisi, roasting); `GET /inventory/reconciliation` (ADR-018) |
| Processing | ✅ Dasar | ProcessingBatch + lifecycle sementara (K2) + pengurangan stok cherry |
| Green Bean | ✅ Dasar | GreenBeanLot dari `complete` batch atau dari pembelian langsung (`POST`), endpoint baca |
| Sorting | ✅ Dasar | Lot anak GOOD/DEFECT, disposisi DEFECT (ADR-016) |
| Roasting | ✅ Dasar | RoastingBatch + RoastedCoffeeLot dari lot GOOD (ADR-017) |
| Traceability | ✅ Maju + mundur | Pohon purchase/farm → roasting (ADR-028); mundur dari roasting/green bean lot (ADR-019) |
| Security | ✅ Dasar | JWT + refresh token, peran OWNER/PROCESSING_OPERATOR/ROASTING_OPERATOR (ADR-021) |
| CI / docs portfolio | ⬜ Belum | — |

### Procurement
- **Supplier** — `/api/v1/suppliers`: nama unik case-insensitive di service dan DB (V9) → 409 bila duplikat.
- **Farm** — `/api/v1/farms`: name, origin.
- **CoffeeVariety** — `/api/v1/coffee-varieties`: nama unik case-insensitive (service + V9).
- **Purchase** — `/api/v1/purchases`: Supplier + Farm + CoffeeVariety; purchaseDate, pricePerKg, totalWeightKg, `commodity` (`CHERRY` default / `GREEN_BEAN`); `totalAmount` dihitung server, 2 desimal `HALF_UP` (ADR-013).
- **CherryLot** — `/api/v1/cherry-lots`: dari Purchase; lotCode unik, initialWeightKg, remainingWeightKg, status `CherryLotStatus` (`AVAILABLE` → `DEPLETED` saat sisa 0).
  - Aturan: initial > 0, remaining ≥ 0, remaining ≤ initial, total initial semua lot per purchase ≤ berat purchase (H2, purchase di-lock).
  - `decreaseRemainingWeight(quantity)`; `findByIdForUpdate(UUID)` pessimistic lock.

### Inventory
- `InventoryLotType`: `CHERRY`, `GREEN_BEAN`, `ROASTED_COFFEE`.
- `InventoryTransactionType` (kode): masuk `IN`, `ADJUSTMENT_IN`; keluar `OUT_PROCESSING`, `OUT_SORTING`, `OUT_DISPOSAL`, `OUT_ROASTING`, `ADJUSTMENT_OUT`. Arah di `isInbound()`; berat selalu positif (nama dikunci `InventoryEnumPersistenceTest`).
- Repository: cari berdasarkan lot dan berdasarkan reference.
- `InventoryService.record(...)` — satu-satunya jalan modul lain mencatat ledger; `Propagation.MANDATORY` (wajib di transaksi pemanggil).

### Processing — ProcessingBatch
- Enum (`processing/common`): `ProcessingMethod` = NATURAL, HONEY, WASHED, ANAEROBIC_NATURAL; `ProcessingStatus` = PLANNED, PROCESSING, DRYING, COMPLETED, CANCELED (ejaan US, nama tersimpan).
- Lifecycle: `PLANNED --start--> PROCESSING --(tahap per metode: /steps)--> --start-drying--> DRYING --complete--> COMPLETED` (ADR-014).
- Create (satu transaksi): cek batchCode unik → `CherryLotService.consumeForProcessing` (lock, cek mulai ≥ tanggal beli, cek berat ≤ remaining, kurangi) → simpan batch → `InventoryService.record(OUT_PROCESSING)`.
- Complete (satu transaksi): lock batch → `batch.complete()` → `GreenBeanLotService.createFromProcessingBatch` (cek kode lot unik, buat lot) → `InventoryService.record(IN GREEN_BEAN)` (ADR-010, ADR-012).

| Method | Path | Fungsi |
| --- | --- | --- |
| POST | `/api/v1/processing-batches` | Buat batch |
| GET | `/api/v1/processing-batches` | List batch |
| GET | `/api/v1/processing-batches/{id}` | Detail |
| POST | `/api/v1/processing-batches/{id}/start` | Mulai proses |
| POST | `/api/v1/processing-batches/{id}/steps` | Catat tahap berikutnya (`stepType`, `startDate`, `endDate`?, `weightKg`?, `notes`?) |
| GET | `/api/v1/processing-batches/{id}/steps` | Daftar tahap berurutan |
| POST | `/api/v1/processing-batches/{id}/cancel` | Body `canceledDate`, `reason` → batal (ADR-015) |
| POST | `/api/v1/processing-batches/{id}/start-drying` | Body `dryingStartDate` (wajib, ≥ `startDate`) → mulai jemur |
| POST | `/api/v1/processing-batches/{id}/complete` | Body `outputGreenBeanKg`, `dryingEndDate`, `hullingDate`, `greenBeanLotCode` → buat GreenBeanLot + `IN GREEN_BEAN` |

### Green Bean — GreenBeanLot
- Keputusan desain: ADR-010 di `docs/DECISIONS.md`, skema di `docs/DATABASE.md`.
- `hullingDate ≥ dryingEndDate`; resting 14 hari dari `hullingDate` (`getRestingEndDate`, `isReadyForRoasting(today)`), tidak disimpan sebagai status.
- Status `AVAILABLE`/`DEPLETED`. `lotCode` diisi client. `UNIQUE(processing_batch_id)` → 1 batch = 1 lot (lihat K4).
- Reject rimbang tidak masuk inventory green bean untuk sementara (K4).

| Method | Path | Fungsi |
| --- | --- | --- |
| POST | `/api/v1/green-bean-lots` | Lot dari pembelian green bean langsung (`purchaseId`, `lotCode`, `initialWeightKg`, `processingMethod`, `hullingDate` opsional) |
| GET | `/api/v1/green-bean-lots` | List lot |
| GET | `/api/v1/green-bean-lots/{id}` | Detail (berisi `restingEndDate`, `grade`) |
| POST/GET | `/api/v1/green-bean-lots/{id}/sortings` | Sortir sebagian lot → lot GOOD/DEFECT |
| POST | `/api/v1/green-bean-lots/{id}/dispositions` | DEFECT dibagikan/dijual |

### Error response
- `BusinessRuleViolationException` → 422, `InvalidStateTransitionException` → 409, lock timeout → 409, error framework → 400/404/405/415, `DataIntegrityViolationException` → 409, sisanya 500 + log (ADR-011, tabel lengkap di `CLAUDE.md` §6).

## Status test

Hasil terakhir yang benar-benar dijalankan: `./mvnw clean verify` 2026-11-29 setelah frontend langkah 3 → **425/425 lulus** (JDK 21); frontend 31/31 (Vitest). Coverage JaCoCo: baris 95,8%, branch 86,5% (laporan: `target/site/jacoco/index.html`).

| Area | Test |
| --- | --- |
| Domain | `PurchaseTest` 10, `CherryLotTest` 4, `ProcessingBatchTest` 13, `ProcessingStepRulesTest` 10, `GreenBeanLotTest` 18, `GreenBeanSortingTest` 14, `RoastingBatchTest` 4 |
| Service unit | `LoginAttemptLimiterTest` 6, `OwnerBootstrapTest` 4, `JwtConfigurationTest` 3, `StockAdjustmentTest` 3, procurement 5 class (`CherryLotServiceImplTest` 15), `ProcessingBatchServiceTest` 14, `GreenBeanLotServiceImplTest` 8, `InventoryServiceImplTest` 1 |
| Controller | procurement 5 class (`PurchaseControllerTest` 14, `CherryLotControllerTest` 12, `SupplierControllerTest` 9), `ProcessingBatchControllerTest` 28, `GreenBeanLotControllerTest` 19, `RoastedCoffeeLotControllerTest` 5, `GlobalExceptionHandlerTest` 9, `RoastingBatchControllerTest` 5, `InventoryReconciliationControllerTest` 1 |
| Repository integration | `CaseInsensitiveUniqueIndexIntegrationTest` 6, procurement 4 class (`PurchaseRepositoryIntegrationTest` 4), `ProcessingBatchRepositoryIntegrationTest` 6, `GreenBeanLotRepositoryIntegrationTest` 7 |
| Service integration | `ApiSchemaNameUniquenessTest` 1 (nama record unik untuk schema OpenAPI), `ForwardTraceabilityIntegrationTest` 7 (pohon cherry + batch belum selesai, beli langsung, farm tanpa farm lain, farm kosong, statement tetap, 404, hanya OWNER), `OperationsScriptsTest` 11 (salinan terenkripsi + dekripsi ulang, tujuan hilang, checksum salah, salinan rusak, retensi, peringatan hanya saat berubah, Telegram palsu, nightly gagal), `PaginationIntegrationTest` 3 (9 list di skema nyata, parameter tidak sah, telusur halaman), `PurchaseQueryCountIntegrationTest` 1 (statement 1 baris = 3 baris), `ApiDocsEnabledIntegrationTest` 4 + `ApiDocsDisabledIntegrationTest` 1 (spec, bearer, endpoint publik, mati → 401), `BackupRestoreIntegrationTest` 2 (dump V1–V18 → `verify-backup.sh`; dump palsu ditolak), `AuditIntegrationTest` 2 (pelaku tiap baris, transisi, dan ledger lewat HTTP; tanpa login → null), `UserManagementIntegrationTest` 7 (buat operator, tolak OWNER/duplikat/password lemah/80 byte, nonaktif + aktif kembali, owner tak bisa dikelola, reset, ganti sendiri, wajib login), `RefreshTokenCookieIntegrationTest` 8 (cookie keras, rotasi, replay, logout menghapus, cross-site/same-site 403, header body diabaikan, tanpa token 401, tanpa CORS), `SecurityIntegrationTest` 13 (tanpa token, login gagal sama, peran, token palsu/kunci lain/kedaluwarsa, rotasi + replay, logout, throttle login), `StockWeighingIntegrationTest` 5 (susut sebelum roasting, cocok tanpa ledger, koreksi naik, habis → DEPLETED, roasted sesudah roasting), `InventoryReconciliationIntegrationTest` 5 (cocok, stok tanpa ledger, ledger yatim, IN−OUT, arah tiap tipe), `EndToEndWorkflowIntegrationTest` 1 (purchase → roasting, ledger = stok, traceability penuh), `RoastingBatchServiceIntegrationTest` 7 (list tanpa N+1, roasting + 2 ledger, lot belum disortir, rollback, sisa kurang, kode duplikat, CHECK output), `GreenBeanSortingIntegrationTest` 5 (split + ledger seimbang, hanya GOOD, kode wajib, disposisi DEFECT, trace ke purchase), `GreenBeanLotServiceIntegrationTest` 5 (lot beli + ledger, commodity salah dua arah, concurrency, filter grade/status di PostgreSQL), `CherryLotServiceIntegrationTest` 6 (ledger `IN`, rollback bersama, batas alokasi, concurrency, lock timeout), `ProcessingBatchServiceIntegrationTest` 10 (alur WASHED lengkap, jemur sebelum tahap lengkap, create atomik, rollback, complete + rollback, kode lot duplikat, concurrency, mulai sebelum tanggal beli), `InventoryServiceIntegrationTest` 1 (`MANDATORY`), `ActuatorHealthIntegrationTest` 1 (tanpa detail health) |

Semua integration test terverifikasi memakai DB container (`localhost:327xx/test`). Concurrency test: alokasi purchase (H2) dan pengurangan stok cherry saat processing.

## Log sesi

- 2026-11-29 — Frontend langkah 4a, tanpa perubahan backend (`./mvnw verify` tidak dijalankan ulang; terakhir 425/425 di `f3cacc5`). Pemeriksaan frontend seperti CI: audit 0 kerentanan, typecheck, 31/31 test, build. Field harga purchase dibiarkan uncontrolled agar tidak mengulang bug desimal langkah 3.
- 2026-11-29 — Frontend langkah 3. **API (aditif):** `GET /green-bean-lots?grade=&status=` (tanpa parameter = perilaku lama; nilai tidak dikenal → 400). **Perbaikan spec:** schema `TracedPurchase` sebelumnya tertimpa versi traceability maju (tanpa `farmOrigin`); JSON endpoint tidak berubah. **Temuan saat implementasi:** default method di interface service tidak tercakup `@Transactional` class impl (proxy) → `LazyInitializationException`; overload dipindah ke impl. Hasil: `./mvnw clean verify` 425/425, frontend 22/22, coverage baris 95,8% / branch 86,5%, 0 `localhost:5432`.
- 2026-11-29 — Frontend langkah 2. **API baru:** `GET /api/v1/processing-batches/methods` (tahap per metode; di bawah aturan akses processing yang sudah ada, tanpa ubah peran). **Deploy:** image Caddy kini dibangun dengan frontend (`deploy/caddy.Dockerfile`), Caddyfile tidak lagi di-mount. Uji nyata (project `roastflow-check`, dihapus setelahnya): CSP + cache header, rute SPA, `/actuator/info` tidak sampai ke app, cookie lewat proxy, cross-site 403, tanpa CORS, Chrome headless merender login tanpa pelanggaran CSP. **Bug lama ditemukan:** `verify-backup.sh` kadang gagal (`database system is starting up`) karena `pg_isready` lewat socket lolos saat server init sementara; dibuktikan dengan mengukur socket vs TCP, diperbaiki dengan cek lewat TCP; test lulus 3/3. Hasil: `./mvnw clean verify` 421/421, frontend 14/14, coverage baris 95,8% / branch 86,5%, 0 `localhost:5432`.
- 2026-11-29 — Frontend langkah 1 (rencana auth disetujui di plan mode), tanpa migration/dependency. **Perubahan API (breaking):** `POST /auth/login` tanpa header kini mengirim refresh token di cookie `roastflow_refresh`, `refreshToken` di body `null`; client lama menambah `X-Refresh-Token-Transport: body`. Refresh/logout menerima cookie atau body; tanpa keduanya → 401; cookie dari origin lain → 403. Service auth tidak berubah. Hasil: `./mvnw clean verify` 419/419, coverage baris 95,8% / branch 86,5%, 0 `localhost:5432`.
- 2026-11-29 — Phase 5 / traceability maju, tanpa migration/dependency. **API baru:** 2 endpoint `/api/v1/traceability/*` (OWNER). **Contract internal baru (read-only):** `PurchaseService.findByFarmId`, `CherryLotService.findByPurchaseIds`, `ProcessingBatchService.findByCherryLotIds`, `GreenBeanLotService.traceForward`, `RoastingBatchService.findByGreenBeanLotIds`. Versi pertama menelusuri sorting berulang; diganti satu tingkat karena domain hanya mengizinkan lot UNSORTED disortir (perulangan tak pernah bisa diuji). Hasil: `./mvnw clean verify` 411/411, coverage baris 95,7% / branch 86,4%, 0 `localhost:5432`.
- 2026-11-29 — Phase 6 / backup luar PC + pemantauan (pilihan pemilik: folder umum, Telegram). Tanpa perubahan kode Java/migration/dependency. Uji nyata di PC ini: unit systemd lolos `systemd-analyze verify`; `healthcheck.sh` terhadap folder backup asli melaporkan app tidak jalan (benar) dan backup lokal segar. Timer **belum** diaktifkan (butuh passphrase dan token milik pemilik).
- 2026-11-29 — Phase 7 / Dependabot, tanpa perubahan kode. Catatan: PR untuk springdoc 3.2.1 akan gagal/berisiko karena butuh Spring Boot 4.2 — naikkan bersama parent Boot, jangan sendiri.
- 2026-11-29 — Phase 7 / L4, tanpa migration. **Perubahan API (aditif):** create supplier/farm/varietas/purchase/cherry lot kini menyertakan header `Location`; status dan body tidak berubah. Hasil: `./mvnw clean verify` 393/393, coverage baris 95,5%, 0 `localhost:5432`.
- 2026-11-29 — Phase 7 / M3, tanpa migration. **Perubahan API (breaking):** 9 endpoint list mengembalikan objek halaman, bukan array; `?page`/`?size` baru, nilai tidak sah → 400. **Perubahan contract internal:** `findAll(PageQuery)` → `PageResponse` di 9 service. Test list lama disesuaikan ke bentuk baru tanpa mengurangi asersi. Hasil: `./mvnw clean verify` 393/393, coverage baris 95,4% / branch 86,4%, 0 `localhost:5432`.
- 2026-11-29 — Phase 7 / M2, tanpa migration dan tanpa perubahan API (urutan list tetap tidak ditentukan; diputuskan di M3). Test ditulis dulu dan gagal (10 query), baru diperbaiki. Hasil: `./mvnw clean verify` 389/389, 0 `localhost:5432`.
- 2026-11-29 — Phase 7 / ERD, hanya dokumentasi. DB dev tidak disentuh; skema dibaca dari container `postgres:18` sementara (dihapus setelahnya).
- 2026-11-29 — Phase 7 / controller test, tanpa perubahan kode produksi. Test validasi untuk endpoint ini sudah ada; yang belum diuji adalah jalur sukses dan pemetaan error. Hasil: `./mvnw clean verify` 388/388, coverage baris 95,2% / branch 86,5%, 0 `localhost:5432`.
- 2026-11-29 — Phase 7 / OpenAPI, dependency baru springdoc 3.2.0 (disetujui pemilik), tanpa migration. **Perubahan konfigurasi:** env `ROASTFLOW_API_DOCS_ENABLED` (default `false`). Aplikasi tidak dijalankan ke DB dev karena akan memigrasikannya dari V7 ke V18; perilaku dibuktikan lewat integration test. Container test per run 3 → 4 (context dengan docs aktif). Hasil: `./mvnw clean verify` 374/374, coverage baris 94,1% / branch 86,5%, 0 `localhost:5432`.
- 2026-11-29 — Phase 7 / JaCoCo (plugin baru disetujui pemilik). Diukur dulu, lalu batas ditetapkan di bawah angka nyata supaya berfungsi sebagai pengaman penurunan, bukan target. Hasil: `./mvnw clean verify` 369/369, coverage baris 94,0%, branch 86,3%.
- 2026-11-28 — Phase 7 / README. Klaim dicek terhadap kode: 24 ADR, 369 test, V1–V18, dan dependency modul dari import (menemukan panah `greenbean → processing` yang hampir terlewat; siklus processing ↔ greenbean disebut terbuka).
- 2026-11-28 — Phase 7 / CI. Run pertama `ec4aaa6` sukses; durasi ±63 detik dicek terhadap lokal (66 detik) agar hijau bukan karena test dilewati, lalu ditambah ringkasan jumlah test di halaman run.
- 2026-11-28 — Phase 6 / compose + HTTPS. Uji stack nyata (`roastflow-check`, port 18443/15434, dihapus setelahnya; container lain tidak disentuh): health 200 via HTTPS/HTTP2, 401 + HSTS tanpa token, login + token 200, spoof `X-Forwarded-For` tetap 429, backup DB compose V18 lolos verifikasi (0 selisih). Tanpa perubahan kode Java.
- 2026-11-28 — Phase 6 / backup & restore. Backup DB dev (read-only) + verifikasi di container `postgres:18` sementara: lolos (V7, 7 tabel berisi). `restore.sh` tidak dijalankan ke server dev (membuat database baru). `backups/` di `.gitignore`. Hasil: `./mvnw clean verify` 369/369, 0 `localhost:5432`.
- 2026-11-28 — Phase 6 / jejak siapa, migration **V18** (disetujui pemilik). API tidak berubah; data audit tersimpan di DB. Hasil: `./mvnw clean verify` 367/367, 0 `localhost:5432`.
- 2026-11-28 — Phase 6 / manajemen user, tanpa migration. Dua temuan: (1) probe BCrypt — password > 72 byte membuat `encode` melempar exception (akan jadi 500), maka batas dalam byte; (2) mutation check "tanpa cabut sesi saat nonaktif" awalnya lolos karena refresh sudah menolak user nonaktif; test diperkuat dengan skenario aktif kembali, dan mutasi itu kini tertangkap. Hasil: `./mvnw clean verify` 365/365, 0 `localhost:5432`.
- 2026-11-28 — Phase 6 / batas login. **Perubahan API:** login bisa menjawab 429 dengan `Retry-After`. **Perubahan contract internal:** `AuthService.login(request, clientAddress)`. Tanpa migration/dependency. Hasil: `./mvnw clean verify` 358/358, 0 `localhost:5432`.
- 2026-11-28 — Phase 6 / C1: Spring Security, migration **V17**, dependency baru (`spring-boot-starter-security`, `spring-boot-starter-oauth2-resource-server`, `spring-boot-starter-security-test`) — semua disetujui pemilik. **Perubahan perilaku API:** semua endpoint kecuali `/actuator/health` dan `/api/v1/auth/*` → 401 tanpa token; `/actuator/info` tidak lagi terbuka. **Cara menjalankan:** wajib `ROASTFLOW_JWT_SECRET`, dan `ROASTFLOW_OWNER_USERNAME`/`PASSWORD` saat DB belum punya user. Controller slice test memakai `addFilters = false`. Hasil: `./mvnw clean verify` 351/351, 0 `localhost:5432`.
- 2026-11-28 — Penimbangan ulang stok, migration **V16** (rancangan disetujui pemilik: green bean GOOD sebelum roasting, roasted coffee sesudah roasting, alasan pilihan tetap + catatan). **API baru:** `/green-bean-lots/{id}/weighings`, `/roasted-coffee-lots/{id}/weighings`. Hasil: `./mvnw clean verify` 332/332, 0 `localhost:5432`.
- 2026-11-28 — Tipe ledger berarah (opsi A disetujui pemilik). DB dev dicek read-only: 0 baris `ADJUSTMENT` (0 baris ledger). Tanpa migration (kolom VARCHAR). Hasil: `./mvnw clean verify` 322/322, 0 `localhost:5432`.
- 2026-11-28 — Phase 5 / traceability mundur (rancangan disetujui pemilik, tanpa migration). Catatan mutation check: mutasi pertama (`if (true) break`) membuat kode tak terjangkau sehingga gagal compile — bukan bukti; diulang dengan mutasi yang compile, 2 test gagal di assertion. Hasil: `./mvnw clean verify` 321/321, 0 `localhost:5432`.
- 2026-11-28 — Phase 5 / rekonsiliasi (rancangan disetujui pemilik, tanpa migration). Di DB dev, endpoint ini akan langsung melaporkan CherryLot lama yang dibuat sebelum H1. Hasil: `./mvnw clean verify` 319/319, 0 `localhost:5432`.
- 2026-11-28 — Phase 5 / E2E: test alur penuh tanpa kode produksi baru; langsung hijau, lalu dibuktikan bisa gagal dengan mutation check. Catatan: perhitungan saldo di test memperlakukan semua tipe selain `IN` sebagai keluar (belum ada `ADJUSTMENT`). Hasil: `./mvnw clean verify` 314/314, 0 `localhost:5432`.
- 2026-11-28 — Phase 4 / roasting: migration **V15**, modul `roasting` baru (roast level tetap disetujui pemilik). **Phase 4 selesai.** Hasil: `./mvnw clean verify` 313/313, 0 `localhost:5432`.
- 2026-11-28 — Phase 3 / sorting: migration **V14** (model split lot disetujui pemilik). **Phase 3 selesai.** **Perubahan API:** response green bean lot punya `sourceSortingId` dan `grade`. Hasil: `./mvnw clean verify` 295/295, 0 `localhost:5432`.
- 2026-11-28 — Phase 2 / cancel: migration **V13**. Ditemukan saat coding: enum tersimpan adalah `CANCELED`, bukan `CANCELLED` seperti di dokumen — kode dipertahankan, dokumen diperbaiki. **Phase 2 selesai.** **Perubahan API:** response batch punya `canceledDate` & `cancellationReason`. Hasil: `./mvnw clean verify` 278/278, 0 `localhost:5432`.
- 2026-11-28 — Phase 2 / K2: tahap proses per metode, migration **V12** (rancangan disetujui pemilik). **Perubahan perilaku:** `start-drying` sekarang 422 bila tahap metode belum lengkap; batch di-lock saat mulai jemur. Test lama disesuaikan dengan mencatat tahap metode sebelum jemur (tidak ada test yang dihapus). Hasil: `./mvnw clean verify` 265/265, 0 `localhost:5432`.
- 2026-11-28 — Phase 1 / K3: pembelian green bean langsung, migration **V11** (disetujui pemilik). **Perubahan API:** `commodity` opsional di request & response purchase, `purchaseId`/`processingMethod` di response green bean lot, `processingBatchId` bisa `null`; pesan alokasi menjadi `"Lot weight X kg exceeds unallocated purchase weight Y kg"`. **Phase 1 selesai.** Hasil: `./mvnw clean verify` 248/248, 0 `localhost:5432`.
- 2026-11-28 — Phase 1 / L9: migration **V10** (disetujui pemilik), CHECK output sama dengan domain. Hasil: `./mvnw clean verify` 231/231, 0 `localhost:5432`.
- 2026-11-28 — Phase 1 / M6: migration **V9** (disetujui pemilik). Constraint `UNIQUE` lama yang case-sensitive dibiarkan (redundan tapi aman; tidak menghapus apa pun). DB dev masih di V7: V8 dan V9 diterapkan saat aplikasi berikutnya jalan. Hasil: `./mvnw clean verify` 230/230, 0 `localhost:5432`.
- 2026-11-28 — Phase 1 / L8: validasi tanggal. **Perubahan contract internal:** `CherryLotService.consumeForProcessing(id, qty, processingStartDate)`. **Perubahan API:** tanggal masa depan pada purchase/start-drying/complete → 400. Hasil: `./mvnw clean verify` 224/224, 0 `localhost:5432`.
- 2026-11-28 — Phase 1 / L7: status CherryLot jadi enum dan berubah ke `DEPLETED` saat habis; nama enum yang tersimpan dikunci lewat native query di `CherryLotRepositoryIntegrationTest`. Hasil: `./mvnw clean verify` 216/216, 0 `localhost:5432`.
- 2026-11-28 — Phase 1 / L2: lock timeout 3 s. Dibuktikan dulu dengan probe bahwa hint JPA benar-benar diterapkan Hibernate 7.4 di PostgreSQL sebelum dipakai. **Penambahan kontrak error:** lock timeout/deadlock → 409 `"Resource is being modified by another request; retry later"`. Hasil: `./mvnw clean verify` 214/214, 0 `localhost:5432`.
- 2026-11-28 — Phase 1 / concurrency processing: ADR-007 akhirnya dibuktikan test. Tanpa lock terjadi lost update (dua transaksi membaca sisa 10 kg, keduanya menulis 4 kg). Hasil: `./mvnw clean verify` 212/212, 0 `localhost:5432`.
- 2026-11-28 — Phase 1 / M5: pembulatan uang eksplisit (ADR-013, `HALF_UP` dipilih pemilik). Contoh: 35000.55 × 10.123 = 354310.56765 → 354310.57 baik di response maupun DB. Hasil: `./mvnw clean verify` 211/211, 0 `localhost:5432`.
- 2026-11-28 — Phase 1 / H2: batas alokasi purchase. Sebelumnya tiap lot hanya dibandingkan dengan berat purchase, jadi 3 × 20 kg dari purchase 25 kg lolos. Sekarang purchase di-lock dan total lot dijumlah. **Perubahan pesan 422** (disetujui): `"Cherry lot weight X kg exceeds unallocated purchase weight Y kg"`. Mutation check: tanpa lock concurrency test gagal 5/5; dengan lock lulus 3/3. Hasil: `./mvnw clean verify` 204/204, 0 `localhost:5432`.
- 2026-11-28 — Phase 1 / H1: CherryLot baru mencatat `IN CHERRY` di ledger dalam transaksi yang sama, sehingga saldo ledger cherry tidak lagi minus setelah `OUT_PROCESSING`. Reference `PURCHASE` karena purchase adalah aktivitas bisnis yang memasukkan stok. **Data dev lama:** 1 `cherry_lots` dibuat sebelum H1 tanpa baris `IN` — dibiarkan (keputusan pemilik, data dev); rekonsiliasi Phase 5 akan menandainya. Hasil: `./mvnw clean verify` 196/196, 0 `localhost:5432`.
- 2026-11-28 — Phase 0 / L3 + L6: `FarmServiceImpl.findById` read-only, placeholder `roasting/model/entity.java` dihapus (tidak direferensikan). **Phase 0 selesai.** Hasil: `./mvnw clean verify` 193/193, 0 `localhost:5432`.
- 2026-11-28 — Phase 0 / M1: actuator health tidak lagi membocorkan detail (`db` vendor, validation query, `diskSpace` path). Test baru butuh context MockMvc sendiri, jadi container per run 2 → 3. Hasil: `./mvnw clean verify` 193/193, 0 `localhost:5432`.
- 2026-11-26 — Phase 0 / M4: validasi request DTO sesuai kolom. Sebelumnya berat `1.2345` kg dibulatkan diam-diam oleh PostgreSQL menjadi `1.235`, dan kode > 50 karakter menjadi 409 generik dari DB; sekarang keduanya 400 dengan pesan field. Catatan: Hibernate Validator 9.1 memeriksa `scale()` `BigDecimal` apa adanya, jadi `10.5000` (nol di belakang) juga ditolak; dikunci test. `totalAmount` (overflow/skala hasil kali) tetap di M5. Hasil: `./mvnw clean verify` 192/192, 0 `localhost:5432`.
- 2026-11-26 — Phase 0 / M7: `OUT_DRYING` → `OUT_ROASTING`. Query read-only ke DB dev (`default_transaction_read_only=on`): `inventory_transactions` 0 baris, Flyway dev di V7 (V8 akan diterapkan saat app jalan). Tidak perlu migration. Hasil: `./mvnw clean verify` 176/176, 0 `localhost:5432`.
- 2026-11-26 — Phase 0 / L1: tanggal mulai jemur dari operator. **Perubahan kontrak API:** `POST /processing-batches/{id}/start-drying` sekarang wajib body `{ "dryingStartDate": "YYYY-MM-DD" }` (tanpa body → 400). Aturan baru (disetujui pemilik): `dryingStartDate ≥ startDate` → 422. Hasil: `./mvnw clean verify` 174/174, 0 `localhost:5432`.
- 2026-11-26 — Phase 0 / K1: service contract antar modul (ADR-012). `ProcessingBatchServiceImpl` tidak lagi memakai repository procurement/greenbean/inventory; modul `inventory` mendapat `InventoryService` (`MANDATORY`). Unit test processing di-mock ke contract (14 skenario dipertahankan), +9 test di modul pemilik. Mutation check: tanpa `MANDATORY`, `InventoryServiceIntegrationTest` gagal. Hasil: `./mvnw clean verify` 168/168, 0 `localhost:5432`. Catatan: cek kode lot green bean duplikat kini terjadi setelah batch di-lock (hasil client sama: 409 + rollback).
- 2026-11-26 — Phase 0 / M8: container test dipusatkan di `TestcontainersConfiguration` (`postgres:18`, `org.testcontainers.postgresql.PostgreSQLContainer`), semua integration test memakai `@Import`. Hasil: `./mvnw clean verify` 159/159, 0 `postgres:latest`, 0 `localhost:5432`, 2 container (satu per context `@DataJpaTest` dan `@SpringBootTest`).
<!-- Tambahkan entri terbaru di atas. Format: tanggal — apa yang dikerjakan — hasil test — catatan -->
- 2026-11-26 — Phase 0 / H3: guard datasource test di `src/test/resources/config/application.yaml` + `TestDatasourceIsolationTest`. Hasil: `./mvnw clean verify` 159/159, 0 koneksi ke `localhost:5432`. Catatan: `config/` dipakai karena `src/test/resources/application.yaml` akan menggantikan seluruh config utama.
- 2026-11-26 — Audit read-only (temuan C1, H1–H4, M1–M8, L1–L9, I1–I5). `AGENTS.md` ditambahkan; `CLAUDE.md` diperbarui (hierarki instruksi, roadmap Phase 0–7, keputusan K1–K6); `PROGRESS.md` disusun ulang per phase. Tidak ada perubahan kode, jadi test tidak dijalankan ulang.
- 2026-11-26 — Green Bean Lot (V8, entity, repository, dibuat otomatis saat `complete`, endpoint baca) + standardisasi error response (ADR-010, ADR-011). Hasil: 157/157 hijau. Catatan: versi pertama `GlobalExceptionHandlerTest` lulus palsu karena controller dummy tanpa `@RestController`.
- 2026-11-26 — Tutup dasar ProcessingBatch. Perbaikan: syntax error `CoffeeVariety.id`, `@ServiceConnection` di `ProcessingBatchServiceIntegrationTest`. Hasil: 115/115 hijau. Catatan: (1) Maven sebelumnya memakai Java 8 (default Arch) → wajib JDK 21; (2) setelah upgrade kernel Arch, reboot dulu — tanpa itu Docker gagal (`veth ... operation not supported`); (3) sebelum fix, `ProcessingBatchServiceIntegrationTest` terhubung ke DB development dan `deleteAll()` menghapus datanya — container dibuat tapi tidak di-wire ke Spring; (4) error `.class does not exist` sekali muncul, flaky karena bentrok dengan auto-build VS Code di `target/`.
- 2026-11-26 — Migrasi konteks dari ChatGPT ke Claude Code. Belum ada perubahan kode.
