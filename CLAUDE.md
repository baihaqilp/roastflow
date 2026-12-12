# CLAUDE.md — RoastFlow

File ini dibaca otomatis oleh Claude Code di setiap sesi. Isinya: konteks proyek, cara kerja yang diharapkan, dan konvensi kode yang **sudah disepakati**. Detail lain ada di folder `docs/`.

@AGENTS.md
@docs/PROGRESS.md

---

## 0. Hierarki instruksi

Urutan baca sebelum mengerjakan task:
1. `AGENTS.md` — engineering guideline lengkap (arsitektur, integritas domain, migration, test, API, security, workflow, DoD, roadmap). Dimuat otomatis lewat `@AGENTS.md` di atas.
2. `docs/DOMAIN.md` — business rules dan istilah. Jangan mengarang aturan bisnis yang tidak ada di sini.
3. `docs/DECISIONS.md` — ADR. Baca ADR terkait sebelum mengubah arsitektur atau perilaku domain.
4. File ini — konteks spesifik proyek, konvensi kode yang sudah disepakati, dan cara kerja dengan pemilik repo.

Aturan konflik:
- Jika dua sumber bertentangan (antar dokumen, atau dokumen vs kode), **sebutkan konfliknya dan minta klarifikasi** sebelum mengambil keputusan yang berisiko (data, stok, uang, lifecycle, migration, kontrak API).
- Jika satu aturan lebih ketat dari yang lain, ikuti yang lebih ketat. Contoh: file ini meminta izin untuk *setiap* migration, bukan hanya yang berisiko.
- Kode aktual tetap sumber kebenaran untuk perilaku saat ini; dokumen menunjukkan perilaku yang diinginkan.

## 1. Tentang proyek

**RoastFlow** — Coffee Processing & Roastery Management System (backend).
Domain nyata dari bisnis pemilik: membeli cherry kopi → diolah (natural/honey/washed/anaerobic) → green bean → resting → sorting → roasting.

Java Spring Boot **modular monolith** yang dipakai sebagai portfolio Backend Developer sekaligus aplikasi operasional bisnis kopi pemilik (lihat `AGENTS.md` §1).
Target workflow: Procurement, Processing, Green Bean, Inventory, Sorting, Roasting.

**Prioritas tertinggi:** data integrity, inventory accuracy, traceability, dan operational safety — di atas kecepatan atau jumlah endpoint.

Tujuan proyek:
1. Sistem inventory + traceability untuk bisnis kopi pemilik (Cherry Lot → Processing Batch → Green Bean Lot → Sorting → Roasting Batch → Roasted Coffee).
2. **Portfolio utama** untuk melamar posisi Java Backend Engineer remote / APAC. Jadi kualitas harus "production-style", bukan CRUD tutorial: domain model yang benar, transaksi konsisten, audit trail inventory, test yang kuat, dokumentasi keputusan.

Dokumen pendukung:
- `docs/PROGRESS.md` — status terkini & task berikutnya (**baca dulu setiap sesi**)
- `docs/DOMAIN.md` — proses bisnis, istilah, business rules
- `docs/DATABASE.md` — riwayat migration & skema tabel
- `docs/DECISIONS.md` — keputusan arsitektur (ADR)
- `docs/OPERATIONS.md` — runbook: menjalankan aplikasi, backup, uji restore, pemulihan
- `AGENTS.md` — engineering guideline & urutan roadmap resmi (§11)
- `docs/ROADMAP.md` — target karier pribadi (di-gitignore; **bukan** acuan urutan pengembangan)

## 2. Cara kerja dengan saya (penting)

Saya (pemilik repo) belajar dengan **learning by doing**. Saya punya 3 tahun pengalaman Java, sedang menyiapkan diri untuk interview backend luar negeri. Jadi:

- **Workflow per task mengikuti `AGENTS.md` §9**: inspect → identifikasi modul/file terdampak → cek domain rules & ADR → rencana sebelum edit → implementasi bertahap + test → jalankan test → review diff → laporkan file, hasil test, dan risiko tersisa.
- **Satu task kecil per langkah.** Pecah pekerjaan menjadi vertical slice: Migration → Entity → Repository → DTO → Service (+impl) → Controller → Unit test → Integration test.
- **Jelaskan "kenapa"** secara singkat untuk setiap keputusan desain yang tidak trivial (transaksi, locking, constraint, pola test). Saya ingin bisa menjelaskannya saat interview.
- **Kode aktual adalah sumber kebenaran.** Dokumen di `docs/` bisa tertinggal. Sebelum mengubah sesuatu, baca file yang bersangkutan; jangan berasumsi dari dokumen.
- **Selesaikan satu alur bisnis sampai test hijau** sebelum pindah ke modul berikutnya.
- **Jangan belajar/menambah teknologi tanpa task.** Redis, Kafka, Security, dll. hanya masuk jika ada task konkret yang membutuhkannya.
- **Setelah mengubah kode, jalankan test yang relevan** dan laporkan hasilnya. Jangan bilang "selesai" sebelum test benar-benar dijalankan.
- **Tanya dulu sebelum**: membuat/mengubah migration, mengubah struktur package, menambah dependency di `pom.xml`, menjalankan `flyway repair`, atau menghapus data di database development.
- Setelah task selesai, **update `docs/PROGRESS.md`** (centang task, tambah catatan singkat) dan usulkan commit message.
- Bahasa: penjelasan dalam **Bahasa Indonesia**; kode, nama class, commit message, README dalam **English**.

## 3. Tech stack

| Komponen | Versi / Tool |
| --- | --- |
| Java | 21 |
| Spring Boot | 4.1.1 (Spring Framework 7, Hibernate 7.4) |
| Build | Maven (`./mvnw`) |
| Database | PostgreSQL 18 |
| Persistence | Spring Data JPA / Hibernate |
| Migration | Flyway (`src/main/resources/db/migration`) |
| Validation | Jakarta Validation |
| Test | JUnit 5, Mockito, AssertJ, MockMvc, Testcontainers (PostgreSQL) |
| Security | Spring Security 7, JWT HS256 via `spring-boot-starter-oauth2-resource-server` (ADR-021) |
| Frontend | React 19 + TypeScript 5.9 + Vite 8, Mantine 9, TanStack Query, React Router 8, Vitest (folder `frontend/`, ADR-029) |
| Lainnya | Spring Boot Actuator (health), Docker, springdoc-openapi 3.2.0 (mati default, ADR-025), JaCoCo |

Belum dipakai (kandidat nanti, sesuai phase di `AGENTS.md` §11): Redis, Kafka, cloud. CI (GitHub Actions), JaCoCo, dan OpenAPI sudah dipakai.

## 4. Perintah

```bash
ROASTFLOW_JWT_SECRET=<32+ byte> ROASTFLOW_OWNER_USERNAME=owner ROASTFLOW_OWNER_PASSWORD=<12+ karakter> \
  ./mvnw spring-boot:run                     # jalankan aplikasi (port 8080); tanpa secret aplikasi menolak start
./mvnw test                                  # semua test
./mvnw -Dtest=ProcessingBatchServiceIntegrationTest test   # satu test class
./mvnw -Dtest=ClassA,ClassB test             # beberapa class
./mvnw clean test                            # bersihkan lalu test
./mvnw verify                                # verifikasi penuh + coverage JaCoCo (gagal bila < 90% baris / 80% branch)
./scripts/backup.sh                          # backup DB (read-only); uji dengan ./scripts/verify-backup.sh <file> (docs/OPERATIONS.md)
./scripts/offsite-copy.sh <folder>           # salinan terenkripsi gpg ke luar PC; healthcheck.sh / notify.sh / nightly.sh + systemd timer (ADR-027)
docker compose up -d --build                 # stack HTTPS: Caddy (frontend + proxy /api) → app → PostgreSQL 18; secret dari .env
cd frontend && npm ci && npm run dev         # frontend dev di :5173 (proxy /api → :8080); npm test, npm run typecheck
npm run gen:api                              # (di frontend/) tipe API dari target/openapi/openapi.json — hasil ApiDocsEnabledIntegrationTest
./scripts/e2e.sh                             # E2E Playwright + axe di stack compose sementara (project roastflow-e2e, port 18443/15435, selalu dihapus)
```

Database development: `jdbc:postgresql://localhost:5432/roastflow` (user `postgres`, password dari env `DB_PASSWORD`, default `postgres`).
Integration test memakai Testcontainers `postgres:18` → **Docker harus jalan**.

## 5. Struktur package

Root package: `com.flx.porto.roastflow` (lowercase). Modular monolith — per modul bisnis, lalu per layer:

```
com.flx.porto.roastflow
├── RoastFlowApplication.java
├── common/
│   └── exception/        # ApiErrorResponse, GlobalExceptionHandler, ResourceNotFoundException, DuplicateResourceException
├── procurement/          # Supplier, Farm, CoffeeVariety, Purchase, CherryLot
│   ├── controller/
│   ├── model/            # entity langsung di sini (Supplier.java, CherryLot.java, ...)
│   │   └── dto/          # request/response record
│   ├── repository/
│   └── service/          # interface (SupplierService)
│       └── impl/         # implementasi (SupplierServiceImpl)
├── processing/           # ProcessingBatch
│   ├── common/           # enum: ProcessingMethod, ProcessingStatus
│   ├── controller/  model/  model/dto/  repository/  service/  service/impl/
├── greenbean/            # GreenBeanLot
│   ├── common/           # enum: GreenBeanLotStatus
│   ├── controller/  model/  model/dto/  repository/  service/  service/impl/
├── inventory/            # InventoryTransaction
│   ├── common/           # enum: InventoryLotType, InventoryTransactionType
│   ├── model/  repository/  service/
├── roasting/             # RoastingBatch, RoastedCoffeeLot (ADR-017)
├── traceability/         # read-only, tanpa tabel: traceability maju purchase/farm → roasting (ADR-028)
├── codeformat/           # format kode lot/batch + nomor urut (ADR-030); dipakai procurement/processing/greenbean/roasting
├── sales/                # POS (ADR-031): produk, harga curah per lot, pengemasan, penjualan + nota + batal
├── costing/              # HPP & laba (ADR-033): biaya per batch + CostCalculator; membaca modul lain lewat contract
└── security/             # UserAccount, RefreshToken, login/refresh/logout, SecurityConfiguration (ADR-021)
    ├── config/           # SecurityConfiguration, JwtConfiguration, SecurityProperties
```

Aturan:
- Modul bisnis baru langsung dibuat dengan folder layer lengkap seperti `procurement/`: `controller/`, `model/`, `model/dto/`, `repository/`, `service/`, `service/impl/`, plus folder test yang sama. Enum tetap di `common/`.
- Entity berada **langsung di `model/`**, bukan `model/entity/`.
- DTO di `model/dto/`.
- Enum modul di `<modul>/common/` (bukan package `enum` — itu keyword Java).
- Service selalu **interface + `service/impl/XxxServiceImpl`**.
- Test mengikuti package yang sama di `src/test/java`.
- Sorting ada di `greenbean/` (ADR-016): sorting mengubah stok green bean, modul pemiliknya.

## 6. Konvensi kode

### Entity
- ID: `UUID` dengan `@GeneratedValue(strategy = GenerationType.UUID)`; DB default `gen_random_uuid()`.
- **Constructor no-arg harus `protected`** (bukan `private`) — Hibernate 7 butuh untuk proxy.
- Constructor publik berisi field wajib; status awal di-set di constructor (mis. `ProcessingStatus.PLANNED`).
- Tidak ada setter publik. Perubahan state lewat **method domain** yang memvalidasi aturan bisnis, contoh:
  - `CherryLot.decreaseRemainingWeight(BigDecimal quantity)`
  - `ProcessingBatch.startProcessing()`, `startDrying(LocalDate)`, `complete(LocalDate dryingEndDate, BigDecimal outputGreenBeanKg)`
  - Pelanggaran aturan bisnis → `BusinessRuleViolationException` (subclass `IllegalArgumentException`, 422); transisi status tidak valid → `InvalidStateTransitionException` (subclass `IllegalStateException`, 409).
  - `IllegalArgumentException`/`IllegalStateException` polos hanya untuk invariant yang seharusnya mustahil (bug) → tetap 500 dan di-log.
- `createdAt` / `updatedAt` (`OffsetDateTime`) diisi via `@PrePersist` / `@PreUpdate`.
- Entity bisnis baru wajib `@EntityListeners(AuditingEntityListener.class)` + `@CreatedBy UUID createdBy` (kolom `created_by → users`, ADR-022). Transisi status di satu baris butuh kolom aktor sendiri.
- Enum disimpan sebagai `@Enumerated(EnumType.STRING)`.
- Relasi `@ManyToOne(fetch = FetchType.LAZY, optional = false)`.
- Nama tabel plural snake_case (`coffee_varieties`, `cherry_lots`), kolom FK singular (`farm_id`, bukan `farms_id`).
- Gaya saat ini: getter & constructor ditulis manual. Ikuti gaya file yang sudah ada.

### Angka
- Berat: `BigDecimal`, kolom `NUMERIC(15,3)` (kg). Uang: `NUMERIC(15,2)` / `NUMERIC(18,2)`. **Jangan pakai double/float.**
- Bandingkan BigDecimal dengan `compareTo()`; di test pakai `isEqualByComparingTo(...)` (karena `350000` ≠ `350000.000` secara `equals`).
- Nilai turunan dihitung server (mis. `totalAmount = pricePerKg × totalWeightKg`), bukan dari client.

### DTO
- Nama record harus unik di seluruh proyek, termasuk record bersarang: schema OpenAPI memakai nama tanpa package (dijaga `ApiSchemaNameUniquenessTest`).
- Java `record`. Request: `CreateXxxRequest` dengan anotasi validasi (`@NotNull`, `@NotBlank`, `@Positive`, ...). Response: `XxxResponse` dengan factory `static XxxResponse from(Xxx entity)`.

### Repository
- `JpaRepository<Xxx, UUID>`.
- Cek duplikat: `existsByNameIgnoreCase`, `existsByLotCodeIgnoreCase`, `existsByBatchCodeIgnoreCase`.
- Lock untuk pengurangan stok/alokasi: `findByIdForUpdate(UUID id)` dengan `@Lock(LockModeType.PESSIMISTIC_WRITE)` + hint `jakarta.persistence.lock.timeout` = 3000 ms (ada di `CherryLotRepository`, `PurchaseRepository`, `ProcessingBatchRepository`, `GreenBeanLotRepository`, `RoastedCoffeeLotRepository`). Lock baru wajib ikut pola ini.
- Repository hanya dipakai oleh service **di modulnya sendiri** (lihat bagian 12, K1).

### Service
- `@Service` + `@Transactional` di level class; query pakai `@Transactional(readOnly = true)` (dari `org.springframework.transaction.annotation`).
- Constructor injection, field `private final`.
- Operasi yang menyentuh beberapa entity (contoh: buat ProcessingBatch + kurangi CherryLot + catat InventoryTransaction) **wajib dalam satu transaksi**.
- **Setiap perubahan stok dicatat di `InventoryTransaction`** (lot_id, lot_type, transaction_type, quantity_kg, reference_type, reference_id). Jangan hanya mengubah angka stok.
- Interaksi lintas modul lewat **service contract** modul pemilik data, bukan repository modul lain dan bukan memanggil method domain entity modul lain (bagian 12, K1; ADR-012). Contract internal boleh menerima/mengembalikan entity; method yang mengubah stok/ledger memakai `@Transactional(propagation = Propagation.MANDATORY)`.

### Komentar kode
- Semua kode yang ditulis/diubah harus lolos aturan `/antislop:antislop-code` sebelum dilaporkan selesai.
- Komentar hanya untuk *why*: aturan bisnis, constraint, edge case, alasan desain. Satu baris, maksimal dua.
- Hindari: label kosong (`// getters`), banner section, komentar yang mengulang kode, narasi langkah (`// Step 1`), TODO tanpa task jelas.

### Controller & error
- Base path: `/api/v1/<resource-kebab-case-plural>` (mis. `/api/v1/processing-batches`).
- Aksi lifecycle: `POST /api/v1/<resource>/{id}/<action>` (mis. `/start`, `/start-drying`, `/complete`).
- `POST` create → `201 Created` + header `Location` lewat `ResponseEntity.created(...)`: ke item (`/api/v1/<resource>/{id}`) bila ada `GET /{id}`, selain itu ke koleksinya (mis. `/{id}/sortings`).
- `ResponseEntity` hanya bila status/header bukan 200 biasa (201, 204); respons 200 mengembalikan DTO langsung. Tanpa `@ResponseStatus`.
- List utama → `PageResponse<XxxResponse>` lewat `@Valid PageQuery` (`?page=&size=`, size 1–100, default 20); urutan tetap per resource di service, diakhiri `id` (ADR-026). List per induk (steps, sortings, weighings) tetap array.
- Error via `GlobalExceptionHandler` (`@RestControllerAdvice`) → `ApiErrorResponse(timestamp, status, error, message, path)`:

| Exception | Status |
| --- | --- |
| `MethodArgumentNotValidException`, `HttpMessageNotReadableException`, `MethodArgumentTypeMismatchException`, `MissingServletRequestParameterException` | 400 |
| `AuthenticationFailedException`, token tidak ada/tidak valid/kedaluwarsa (filter security) | 401 |
| Peran tidak berhak (filter security), `CrossSiteRequestException` (refresh/logout dengan cookie dari origin lain, ADR-029) | 403 |
| `ResourceNotFoundException`, `NoResourceFoundException`, `NoHandlerFoundException` | 404 |
| `HttpRequestMethodNotSupportedException` | 405 |
| `DuplicateResourceException`, `InvalidStateTransitionException`, `DataIntegrityViolationException`, `PessimisticLockingFailureException` (lock timeout 3 s / deadlock) | 409 |
| `HttpMediaTypeNotSupportedException` | 415 |
| `TooManyLoginAttemptsException` (login dan ganti password, jatah bersama; + header `Retry-After`, ADR-032) | 429 |
| `BusinessRuleViolationException` | 422 |
| Lainnya (termasuk `IllegalArgumentException`/`IllegalStateException` polos) | 500 + `log.error` |

- **Jangan** memetakan exception JDK generik ke 4xx — itu menyembunyikan bug sebagai kesalahan client.
- Pesan 500 dan 409 dari DB generik (tidak membocorkan SQL/stack trace).

## 7. Database & Flyway — aturan keras

- `spring.jpa.hibernate.ddl-auto=validate` dan `open-in-view=false`. **Jangan ubah ke `update`/`create`.** Skema hanya diubah lewat Flyway.
- Migration terakhir: **V23** (`V23__create_cost_entries.sql`). Migration berikutnya **V24**.
- **Jangan edit migration yang sudah pernah diterapkan** (V1–V23). Perubahan skema = migration baru.
- **Jangan jalankan `flyway repair`** tanpa persetujuan saya.
- Format nama: `V<n>__<verb>_<object>.sql` (mis. `V8__create_green_bean_lots.sql`).
- Nama constraint: `uk_<table>_<col>`, `fk_<table>_<ref>`, `chk_<table>_<rule>`, index `idx_<table>_<col>`; unique index case-insensitive `uk_<table>_<col>_ci` pada `lower(col)`.
- Tambahkan CHECK constraint untuk aturan berat (`> 0`, `>= 0`, remaining `<=` initial).

## 8. Konvensi test

Jenis test & penamaan:
| Jenis | Nama | Tool |
| --- | --- | --- |
| Domain/entity | `CherryLotTest`, `ProcessingBatchTest` | JUnit + AssertJ, objek asli |
| Service unit | `XxxServiceImplTest` / `ProcessingBatchServiceTest` | Mockito (`@ExtendWith(MockitoExtension.class)`) |
| Controller | `XxxControllerTest` | `@WebMvcTest` + `@MockitoBean` + MockMvc |
| Repository | `XxxRepositoryIntegrationTest` | `@DataJpaTest` + Testcontainers |
| Service integration | `XxxServiceIntegrationTest` | `@SpringBootTest` + Testcontainers |

Nama method: `shouldXxxWhenYyy()`.

**Import Spring Boot 4 (jangan pakai path lama Boot 3):**
```java
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;          // butuh spring-boot-starter-webmvc-test
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;    // pengganti @MockBean (sudah dihapus)
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
```

Testcontainers:
- Image **selalu** `postgres:18`, tidak pernah `latest` (`AGENTS.md` §5).
- Pola standar: `@Import(TestcontainersConfiguration.class)` di setiap `@DataJpaTest`/`@SpringBootTest`. Container (`postgres:18`) hanya didefinisikan di `TestcontainersConfiguration` sebagai bean `@ServiceConnection`; test dengan context yang sama memakai satu container (context caching). Jangan menambah `@Container`/`@DynamicPropertySource` per class. Pelajaran: `@Container` saja **tidak** menghubungkan container ke Spring — ini pernah menghapus data development lewat `deleteAll()` (2026-11-26).
- Integration test **tidak boleh** bisa terhubung ke `localhost:5432/roastflow`. Guard: `src/test/resources/config/application.yaml` mengosongkan datasource, sehingga test tanpa `@Import(TestcontainersConfiguration.class)` langsung gagal (`@SpringBootTest`: "Failed to determine a suitable driver class"; `@DataJpaTest`: "Failed to replace DataSource with an embedded database"). Dijaga oleh `TestDatasourceIsolationTest`. Jangan pindahkan file ini ke `src/test/resources/application.yaml` — itu akan menggantikan seluruh config utama, bukan menimpa sebagian.
- Verifikasi DB yang dipakai: cek log Flyway `Database: jdbc:postgresql://localhost:<port container>/test`.
- Sebelum menulis integration test baru, salin pola dari test integration yang sudah hijau.

Tips Mockito:
- Strict stubs aktif → hapus stubbing yang tidak dipakai (`UnnecessaryStubbingException`).
- Untuk menguji perubahan state (mis. remaining weight), pakai **entity asli**, bukan mock. Mock entity hanya bila perlu ID (ID di-generate JPA, tidak ada setter).
- Hati-hati variabel lokal yang menutupi field test (penyebab NPE sebelumnya).

## 9. Masalah lingkungan yang pernah terjadi (lokal)

- Docker kadang gagal pull image karena DNS (`lookup registry-1.docker.io on [::1]:53 ... connection refused`). Ini masalah DNS host/Docker daemon, bukan kode. Jangan ubah konfigurasi Spring untuk "memperbaikinya".
- Jika muncul `Migration checksum mismatch`, berarti ada migration yang diedit **atau** test terhubung ke DB yang salah. Cek datasource test dulu sebelum apa pun.

## 10. Definition of Done (per fitur)

- [ ] Migration Flyway (jika ada perubahan skema)
- [ ] Entity + method domain dengan business rules
- [ ] DTO request/response + validasi
- [ ] Service (interface + impl) transaksional, mencatat InventoryTransaction bila stok berubah
- [ ] Controller REST + error yang sesuai
- [ ] Unit test domain & service, controller test, integration test (repository / transaksi)
- [ ] `./mvnw verify` hijau (jumlah test dilaporkan apa adanya)
- [ ] `docs/PROGRESS.md` diperbarui
- [ ] Syarat tambahan di `AGENTS.md` §10 terpenuhi (tidak ada test yang bisa menyentuh DB development, tidak ada perubahan tak terkait, ADR/dokumen diperbarui bila aturan berubah)

## 11. Roadmap & prinsip pengembangan

Urutan resmi ada di `AGENTS.md` §11. Penomoran yang dipakai di percakapan dan `docs/PROGRESS.md`:

| Phase | Isi |
| --- | --- |
| 0 | Foundation & Test Safety |
| 1 | Procurement & Inventory Integrity (termasuk pembelian green bean langsung) |
| 2 | Processing Management |
| 3 | Green Bean & Sorting |
| 4 | Roasting Management |
| 5 | End-to-End Business Workflow |
| 6 | Security & Production Readiness |
| 7 | Quality, Documentation & Portfolio |

**Posisi saat ini: Phase 6** (Phase 0–5 selesai 2026-11-28, traceability maju ditunda).
Jangan mengerjakan beberapa phase sekaligus. Kerjakan satu task yang disetujui sampai selesai dan terverifikasi.

Prinsip:
- Pertahankan implementasi yang sudah bekerja.
- Perbaiki temuan audit sebelum membangun fitur yang bergantung padanya.
- Hindari refactor yang tidak perlu; refactor hanya bila ada task atau temuan yang memintanya.
- Utamakan perubahan kecil yang mudah di-review.
- Jangan mengklaim production-ready tanpa bukti.

## 12. Keputusan dari review AGENTS.md (2026-11-26)

- **K1 — Akses lintas modul:** ✅ selesai di Phase 0. `ProcessingBatchServiceImpl` memakai `CherryLotService`, `GreenBeanLotService`, dan `InventoryService` (baru), bukan repository-nya (ADR-012). Kode baru langsung mengikuti aturan ini.
- **K2 — Lifecycle processing:** ✅ Phase 2 (ADR-014, V12). Status batch tetap 4 fase; tahap sebelum jemur per metode dicatat di `processing_steps` (tanggal, berat opsional, catatan), wajib dan berurutan.
- **K3 — Pembelian green bean langsung:** ✅ selesai di Phase 1 (V11, ADR-010 diperbarui). `purchases.commodity` menentukan jenis lot; green bean lot punya tepat satu sumber (batch atau purchase).
- **K4 — Reject hasil rimbang:** untuk sementara **tidak** masuk inventory green bean; `outputGreenBeanKg` = green bean utama saja. Ke depan kemungkinan menjadi lot green bean **grade rendah**. Ini pengecualian sadar terhadap `AGENTS.md` §4 (mass balance): jangan membuat stok reject tanpa task yang disetujui. Catatan: `UNIQUE(green_bean_lots.processing_batch_id)` (V8, ADR-010) mengasumsikan 1 batch = 1 lot; bila lot grade rendah masuk, constraint itu diganti lewat migration baru (mis. unik per `processing_batch_id` + grade). Desain baru jangan menambah asumsi serupa. Pertanyaan terbuka untuk Phase 2: apakah berat reject dicatat sebagai angka laporan di processing batch (tanpa stok)?
- **K5 — Sumber roadmap:** `AGENTS.md` §11 satu-satunya urutan resmi. `docs/PROGRESS.md` disusun mengikuti Phase 0–7.
- **K6 — Sortasi ukuran green bean:** kemungkinan ada di masa depan (screen size; di luar scope V1 menurut `docs/DOMAIN.md` §11). Desain Sorting di Phase 3 harus bisa menampung dimensi hasil sortir selain GOOD/DEFECT tanpa migration yang membongkar tabel.
