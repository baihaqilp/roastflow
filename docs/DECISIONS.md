# RoastFlow — Architecture Decision Records

Format singkat: konteks → keputusan → konsekuensi. Tambahkan ADR baru saat ada keputusan penting (ini juga bahan cerita saat interview).

## ADR-001 — Modular monolith, bukan microservices
- **Konteks:** domain masih berkembang, skala operasional kecil, satu developer.
- **Keputusan:** satu aplikasi Spring Boot dengan modul `procurement`, `processing`, `inventory`, `roasting`, dan `common`.
- **Konsekuensi:** deploy & transaksi sederhana (satu DB, satu transaksi lintas modul). Batas modul dijaga agar nanti bisa diekstrak.
- *Kalimat interview:* "I started with a modular monolith because the domain was still evolving and the scale did not justify distributed services. Module boundaries were designed so they could be extracted later."

## ADR-002 — UUID sebagai primary key
- **Keputusan:** semua tabel memakai `UUID` (`gen_random_uuid()` / `GenerationType.UUID`).
- **Alasan:** ID tidak bisa ditebak di API publik, aman untuk merge data/ekstraksi modul di masa depan.

## ADR-003 — Flyway sebagai pemilik skema, Hibernate `validate`
- **Keputusan:** skema hanya diubah lewat migration versioned; `ddl-auto=validate`; migration yang sudah jalan tidak diedit.
- **Konsekuensi:** skema reproducible dan ter-review; mismatch entity↔DB terdeteksi saat startup.

## ADR-004 — Inventory berbasis transaksi
- **Keputusan:** setiap perubahan stok dicatat sebagai `InventoryTransaction` (dengan reference ke aktivitas bisnis), bukan hanya mengubah angka stok.
- **Konsekuensi:** audit trail & rekonsiliasi berat; dasar untuk traceability. Biaya: lebih banyak baris dan logika.

## ADR-005 — Purchase dipisah dari CherryLot
- **Keputusan:** Purchase = transaksi komersial; CherryLot = stok fisik yang bisa dibagi ke beberapa ProcessingBatch.
- **Konsekuensi:** mendukung lot splitting dan traceability tanpa mengubah data pembelian.

## ADR-006 — Business rules di entity (rich domain model)
- **Keputusan:** perubahan state lewat method domain (`decreaseRemainingWeight`, `startProcessing`, `startDrying`, `complete`), tanpa setter publik.
- **Konsekuensi:** aturan teruji di unit test domain tanpa Spring; service fokus pada orkestrasi & transaksi.

## ADR-007 — Pessimistic lock saat mengurangi stok
- **Keputusan:** `CherryLotRepository.findByIdForUpdate` dengan `PESSIMISTIC_WRITE` saat membuat ProcessingBatch.
- **Alasan:** mencegah dua transaksi bersamaan mengambil berat dari lot yang sama melebihi sisa.
- **Perluasan (H2, 2026-11-28):** pembuatan CherryLot mengunci baris induk lewat `PurchaseRepository.findByIdForUpdate`, lalu menjumlahkan `initial_weight_kg` lot yang sudah ada (`Purchase.ensureCanAllocate`). Batas agregat lintas baris tidak bisa dijaga CHECK constraint; kolom `allocated_weight_kg` butuh migration dan menyimpan nilai turunan; `SERIALIZABLE` memindahkan beban ke retry. Dibuktikan `CherryLotServiceIntegrationTest` (dua lot 6 kg bersamaan pada purchase 10 kg → tepat satu lolos; tanpa lock test gagal 5/5 run).
- **Timeout (L2, 2026-11-28):** semua `findByIdForUpdate` memakai hint `jakarta.persistence.lock.timeout` = 3000 ms; Hibernate 7.4 menerapkannya di PostgreSQL (`canceling statement due to lock timeout`). `PessimisticLockingFailureException` → 409 dengan pesan generik, karena tidak ada yang tertulis dan client boleh retry. Tanpa timeout, satu transaksi lambat menahan thread dan koneksi pool tanpa batas.
- **Alternatif nanti:** optimistic locking (`@Version`) — bisa dibandingkan sebagai bahan belajar.

## ADR-008 — Struktur package: modul → layer, entity di `model/`
- **Keputusan:** `<modul>/{controller, model, model/dto, repository, service, service/impl, common}`; entity langsung di `model/`; enum di `common/`; service = interface + impl.
- **Alasan:** mengikuti kebiasaan pemilik sambil tetap memisahkan domain per modul.

## ADR-009 — Testcontainers untuk integration test
- **Keputusan:** repository & transaksi diuji terhadap PostgreSQL 18 asli via Testcontainers, bukan H2.
- **Alasan:** constraint, lock, dan tipe NUMERIC/TIMESTAMPTZ berperilaku sama dengan produksi.

## ADR-010 — GreenBeanLot dibuat otomatis saat ProcessingBatch selesai
- **Konteks:** setiap batch yang selesai pasti menghasilkan green bean; endpoint terpisah membuka kemungkinan batch COMPLETED tanpa stok tercatat.
- **Keputusan:** `complete` mengubah status batch, membuat `GreenBeanLot`, dan mencatat `IN GREEN_BEAN` dalam satu transaksi. Baris batch di-lock (`PESSIMISTIC_WRITE`); `UNIQUE(processing_batch_id)` sebagai pengaman terakhir.
- **Konsekuensi:** invariant "1 batch selesai = 1 lot" dijaga di domain *dan* DB. Berat awal lot diambil dari output batch, jadi tidak bisa berbeda. Status siap roasting dihitung dari `hulling_date`, bukan disimpan (tidak basi, tanpa scheduler).
- *Kalimat interview:* "Completing a batch and creating its green bean lot are one business event, so they share one transaction. The row lock handles the normal concurrent case cleanly; the unique constraint is the last line of defence."
- **Pembaruan (K3, V11, 2026-11-28):** green bean juga bisa dibeli langsung. `purchases.commodity` (`CHERRY`/`GREEN_BEAN`) menentukan jenis lot yang boleh dibuat dari purchase itu. `green_bean_lots` punya tepat satu sumber (`processing_batch_id` **atau** `purchase_id`, `chk_green_bean_lots_single_source`) dan selalu menyimpan `processing_method`. Lot hasil pembelian: `POST /green-bean-lots`, alokasi dibatasi berat purchase dengan lock purchase lewat `PurchaseService.lockGreenBeanPurchaseForAllocation` (`MANDATORY`), ledger `IN GREEN_BEAN` reference `PURCHASE`. Tanggal hulling penjual opsional dan tidak boleh setelah tanggal beli; resting dihitung dari hulling bila diketahui, kalau tidak dari tanggal beli — disimpan apa adanya (`NULL`), tidak diisi tebakan.

## ADR-011 — Exception domain eksplisit untuk error 4xx
- **Konteks:** `IllegalArgumentException`/`IllegalStateException` juga dilempar JDK dan library; memetakannya global ke 4xx menyembunyikan bug sebagai kesalahan client.
- **Keputusan:** domain melempar `BusinessRuleViolationException` (→ 422) dan `InvalidStateTransitionException` (→ 409), subclass dari exception standar. Exception lain → 500 + log. Error framework (JSON rusak, UUID salah, path/method salah) dipetakan ke 400/404/405/415.
- **Konsekuensi:** client bisa membedakan input salah format (400), aturan bisnis (422), dan konflik status (409). Test domain lama tetap valid karena subclass.

## ADR-012 — Service contract antar modul; entity boleh lewat contract
- **Konteks:** `ProcessingBatchServiceImpl` memakai `CherryLotRepository`, `GreenBeanLotRepository`, dan `InventoryTransactionRepository` langsung, sehingga lock, validasi stok, dan ledger modul lain tersebar di processing (K1). Relasi JPA lintas modul (`ProcessingBatch → CherryLot`, `GreenBeanLot → ProcessingBatch`) tetap dibutuhkan untuk FK dan traceability.
- **Keputusan:** repository hanya dipakai modulnya sendiri. Modul lain memanggil service contract: `CherryLotService.consumeForProcessing`, `GreenBeanLotService.createFromProcessingBatch`, `InventoryService.record`. Contract internal (bukan REST) boleh menerima/mengembalikan entity; lock, validasi, dan perubahan state tetap di modul pemilik. Method yang mengubah stok/ledger memakai `Propagation.MANDATORY` agar wajib berjalan di transaksi pemanggil.
- **Konsekuensi:** satu transaksi tetap atomik (dibuktikan `ProcessingBatchServiceIntegrationTest`), dan pemanggilan tanpa transaksi gagal (`IllegalTransactionStateException`, `InventoryServiceIntegrationTest`). Cek kode lot green bean duplikat sekarang terjadi setelah batch di-lock; hasil ke client sama (409 + rollback). Mengganti relasi entity lintas modul dengan ID polos ditunda sampai ada kebutuhan nyata.

## ADR-013 — Pembulatan uang di domain: `HALF_UP`, 2 desimal
- **Konteks:** `totalAmount = pricePerKg × totalWeightKg` menghasilkan 5 desimal, kolom `NUMERIC(18,2)`. PostgreSQL membulatkan diam-diam saat menyimpan, sehingga response create (nilai di memori) berbeda dari hasil GET (nilai di DB). Hasil di luar presisi kolom atau `0.00` setelah dibulatkan menjadi 409 dari DB.
- **Keputusan:** `Purchase` membulatkan sendiri dengan `setScale(2, RoundingMode.HALF_UP)` (dipilih pemilik: pembulatan yang dipahami supplier; sama dengan perilaku PostgreSQL untuk nilai positif). Hasil `0.00` atau di atas `9999999999999999.99` → `BusinessRuleViolationException` (422).
- **Konsekuensi:** response dan DB selalu sama (`PurchaseRepositoryIntegrationTest` membaca ulang setelah `flush`/`clear`). Perhitungan uang baru (mis. biaya roasting, HPP) memakai aturan yang sama; `HALF_EVEN` hanya dipertimbangkan bila ada agregasi besar yang butuh bebas bias.

## ADR-014 — Tahap proses per metode sebagai baris `processing_steps`
- **Konteks:** lifecycle sementara (K2) memaksa semua metode lewat `PLANNED → PROCESSING → DRYING → COMPLETED` tanpa mencatat tahap nyata (rimbang, depulping, cuci, rendam, fermentasi), padahal tiap metode berbeda (`AGENTS.md` §4).
- **Keputusan:** status batch tetap empat fase besar; tahap sebelum jemur dicatat sebagai baris `processing_steps` (tanggal mulai, tanggal selesai opsional, berat opsional, catatan) — dipilih pemilik. Urutan tahap per metode didefinisikan di `ProcessingMethod.stepsBeforeDrying()`; semua tahap wajib dan berurutan, `start-drying` ditolak sebelum lengkap. Jemur dan hulling tetap di batch (`start-drying`, `complete`). Batch di-lock saat mencatat tahap dan saat mulai jemur; `UNIQUE(batch, sequence_no)` dan `UNIQUE(batch, step_type)` sebagai pengaman terakhir.
- **Alternatif ditolak:** state machine per metode di `status` (enum meledak, tiap metode baru = migration enum + transisi baru); kolom tanggal per tahap di `processing_batches` (kolom kosong untuk metode yang tidak memakainya, tidak bisa menambah berat/catatan per tahap).
- **Konsekuensi:** metode eksperimen baru cukup satu entri enum. Berat tidak dipaksa turun (rendam menambah berat). Berat setelah rimbang memberi angka reject sebagai **laporan saja** (K4), tanpa stok. Durasi fermentasi tidak dipaksa 4–5 hari, hanya dicatat.

## ADR-015 — Cancel batch: stok cherry kembali hanya sebelum diproses
- **Keputusan (pemilik):** `POST /processing-batches/{id}/cancel` dengan tanggal dan alasan wajib (V13, CHECK: batch `CANCELED` selalu punya keduanya). Dari `PLANNED`: berat input kembali ke CherryLot (`CherryLotService.returnFromCanceledProcessing`, lock lot) dan ledger mencatat `IN CHERRY` reference `PROCESSING_BATCH_CANCELLATION`. Dari `PROCESSING`: cherry sudah dikupas/difermentasi, jadi tidak kembali; `OUT_PROCESSING` tanpa output adalah susutnya. Dari `DRYING`/`COMPLETED`/`CANCELED`: 409.
- **Alasan:** ledger tidak diedit atau dihapus; pembatalan adalah transaksi baru yang bisa diaudit (`AGENTS.md` §4).
- **Catatan:** nama enum yang tersimpan adalah `CANCELED` (ejaan US, sejak modul processing dibuat); kolom baru mengikuti ejaan itu (`canceled_date`).

## ADR-016 — Sorting memecah lot menjadi lot anak GOOD/DEFECT
- **Konteks:** sorting wajib sebelum roasting, dilakukan setelah resting 14 hari, dan bisa untuk sebagian lot (keputusan pemilik). DEFECT kadang dibagikan, kadang dijual, dan perginya perlu dicatat.
- **Keputusan:** sorting tetap di modul `greenbean` (yang memiliki stok green bean; tidak ada modul baru hanya demi nama). `POST /green-bean-lots/{id}/sortings` mengurangi lot sumber (`OUT_SORTING`), membuat lot anak `GOOD` dan/atau `DEFECT` (`IN`, reference `GREEN_BEAN_SORTING`), dan menyimpan event di `green_bean_sortings`. Selisih input − GOOD − DEFECT adalah susut yang dilaporkan (*unaccounted*), bukan stok. `grade` ada di lot (`UNSORTED`/`GOOD`/`DEFECT`); lot anak mewarisi metode proses dan tanggal resting dari induk. DEFECT keluar lewat `POST /green-bean-lots/{id}/dispositions` (`GIVEN_AWAY`/`SOLD`, `OUT_DISPOSAL`). Roasting nanti hanya dari lot `GOOD`.
- **Alternatif ditolak:** hasil sortir sebagai baris di lot yang sama tanpa lot anak — roasting dan disposisi tidak punya stok terpisah untuk dikurangi, dan rekonsiliasi per grade menjadi query, bukan ledger.
- **Konsekuensi:** traceability lot anak → sorting → lot induk. Screen size (K6) bisa menjadi kolom tambahan di lot anak tanpa membongkar tabel. Ledger enum baru ditambahkan di akhir (`OUT_SORTING`, `OUT_DISPOSAL`); nama lama tetap.

## ADR-017 — Roasting: satu lot GOOD → satu roasting batch → satu roasted coffee lot
- **Keputusan (pemilik):** roasting hanya dari lot `GOOD` hasil sorting (sorting wajib), satu lot sumber per batch (belum ada blend). Dicatat: kode batch, tanggal, berat input & output aktual, roast level (`LIGHT`…`DARK`), catatan profil. Modul baru `roasting` memanggil `GreenBeanLotService.consumeForRoasting` (`MANDATORY`, lock lot, cek grade/resting/tanggal sorting) lalu membuat `RoastingBatch` + `RoastedCoffeeLot` dan mencatat `OUT_ROASTING` (green bean) + `IN ROASTED_COFFEE`, reference `ROASTING_BATCH`, dalam satu transaksi.
- **Aturan berat:** output > 0 dan < input (domain + CHECK). Loss aktual = input − output; persen loss hanya angka laporan (`HALF_UP`, 2 desimal). Estimasi ±20% tidak pernah dipakai untuk mengisi data.
- **Konsekuensi:** event (`roasting_batches`) dipisah dari stok (`roasted_coffee_lots`), sama seperti processing batch vs green bean lot, sehingga penjualan/alokasi order nanti cukup mengurangi roasted lot. Blend di masa depan butuh tabel input terpisah (batch ↔ banyak lot), bukan kolom tambahan.

## ADR-018 — Rekonsiliasi ledger vs stok lewat `LotStockProvider`
- **Keputusan:** `GET /api/v1/inventory/reconciliation` membandingkan saldo ledger per lot (`IN` dikurangi semua tipe lain, satu query `GROUP BY`) dengan sisa berat di entity pemilik stok, dan hanya melaporkan selisih — tidak pernah mengoreksi otomatis. Modul `inventory` mendefinisikan `LotStockProvider`; procurement, greenbean, dan roasting mengimplementasikannya, sehingga inventory tidak membaca repository modul lain (ADR-012) dan arah dependency tetap modul pemilik → inventory. Ledger tanpa lot pemilik juga dilaporkan (`stockRemainingKg = null`).
- **Arah tipe (2026-11-28, opsi A disetujui pemilik):** `ADJUSTMENT` tanpa arah diganti `ADJUSTMENT_IN` / `ADJUSTMENT_OUT` (0 baris memakai nama lama di DB mana pun). Berat tetap selalu positif; arah hanya dari tipe, dideklarasikan di `InventoryTransactionType.isInbound()`. Query saldo memakai daftar tipe masuk yang sama, dan test memeriksa setiap tipe terhadap enum. Opsi berat negatif (melonggarkan CHECK) dan kolom `direction` (dua sumber kebenaran) ditolak.
- **Batasan:** belum ada workflow koreksi stok yang menulis `ADJUSTMENT_*`; saat dibuat, wajib dengan alasan (`AGENTS.md` §4). Laporan memuat semua lot sekaligus (N+1 pada roasted lot) — cukup untuk skala sekarang, pagination masuk M3.

## ADR-019 — Traceability mundur per titik awal, dibangun di transaksi read-only
- **Keputusan (pemilik):** `GET /api/v1/roasting-batches/{id}/traceability` dan `GET /api/v1/green-bean-lots/{id}/traceability`, bukan satu `GET /lots/{id}/traceability` generik, karena tiap jenis lot punya bentuk rantai berbeda. Modul `greenbean` membangun lineage (lot → sorting → lot induk, sampai lot yang masuk stok) dan origin (processing batch + tahap → cherry lot → purchase, atau purchase green bean langsung); `roasting` menyusunnya di bawah batch.
- **Kenapa read-only service:** `open-in-view=false`, jadi relasi lazy hanya bisa dinavigasi di dalam transaksi service; DTO dibangun di sana, tidak pernah mengirim entity ke controller.
- **Ditunda:** traceability maju (farm/purchase → semua roasting) — hasilnya pohon, pola sama bisa dipakai saat dibutuhkan.

## ADR-020 — Penimbangan ulang stok sebagai koreksi yang bisa diaudit
- **Konteks:** pemilik menimbang ulang lot green bean GOOD sebelum roasting dan stok roasted coffee sesudah roasting (setelah dingin/degassing/dikemas). Berat nyata bisa berbeda dari catatan; ledger tidak boleh diedit (`AGENTS.md` §4).
- **Keputusan (pemilik):** `POST/GET /green-bean-lots/{id}/weighings` dan `POST/GET /roasted-coffee-lots/{id}/weighings`, terpisah dari roasting dan bisa kapan saja. Operator mengirim berat timbang, tanggal, alasan (`MOISTURE_LOSS`, `SPILLAGE`, `INPUT_ERROR`, `OTHER`) dan catatan opsional. Riwayat menyimpan berat catatan dan berat timbang (V16); sisa lot menjadi berat timbang; selisih ditulis sebagai `ADJUSTMENT_OUT`/`ADJUSTMENT_IN` (reference `*_WEIGHING`). Berat cocok tetap dicatat sebagai bukti tanpa baris ledger. `StockAdjustment.typeFor` dipakai kedua modul agar arahnya selalu sama.
- **Batasan:** berat timbang tidak boleh melebihi berat awal lot, karena `remaining_weight_kg <= initial_weight_kg` adalah invariant DB. Bila berat awal yang salah input, itu butuh alur koreksi berat awal tersendiri (belum ada). Siapa yang menimbang dicatat setelah Security (Phase 6).

## ADR-021 — Autentikasi JWT stateless + refresh token yang bisa dicabut
- **Konteks:** sekarang hanya Owner; nanti ada operator processing dan roasting. Aplikasi jalan di PC/LAN, nanti di server/cloud; frontend web dulu (bisa dibuka dari HP), mobile mungkin nanti (keputusan pemilik).
- **Keputusan:** Spring Security + `spring-boot-starter-oauth2-resource-server` (tanpa library JWT pihak ketiga). Login `POST /api/v1/auth/login` → access token JWT HS256 15 menit (`roles` claim) + refresh token acak 32 byte, 14 hari, disimpan sebagai hash SHA-256 (V17). Refresh **dirotasi**: tiap token sekali pakai; token bekas yang dipakai lagi dianggap bocor dan semua sesi user itu dicabut (`noRollbackFor` agar pencabutan tetap tersimpan walau 401). Logout mencabut refresh token. Password `{bcrypt}` lewat delegating encoder (algoritma bisa diganti tanpa migration). Username tidak dikenal tetap menjalankan `matches` terhadap hash dummy (waktu respons sama). Tidak ada pendaftaran publik: Owner pertama dari env `ROASTFLOW_OWNER_USERNAME`/`ROASTFLOW_OWNER_PASSWORD` (≥ 12 karakter) saat tabel users kosong. Secret dari `ROASTFLOW_JWT_SECRET` (≥ 32 byte), tanpa default: aplikasi gagal start bila kosong.
- **Otorisasi deny-by-default** (`docs/DOMAIN.md` §9): `/actuator/health` dan endpoint auth publik; `/processing-batches/**` OWNER + PROCESSING_OPERATOR; `GET /cherry-lots/**` OWNER + PROCESSING_OPERATOR; `/roasting-batches/**`, `/roasted-coffee-lots/**`, `GET /green-bean-lots/**` OWNER + ROASTING_OPERATOR; sisa `/api/v1/**` (harga, supplier, sorting, penimbangan, rekonsiliasi) OWNER; selain itu ditolak. 401/403 memakai `ApiErrorResponse`; route tak dikenal tanpa token → 401 (tidak membocorkan route).
- **Alternatif ditolak:** session cookie (perlu CSRF, kurang cocok untuk mobile); JWT tanpa refresh token tersimpan (tidak bisa dicabut); identity provider eksternal (Keycloak) — terlalu berat untuk satu pengguna, bisa menggantikan `JwtConfiguration` nanti.
- **Test:** controller slice test memakai `addFilters = false` (fokus MVC); aturan security diuji dengan token asli di `SecurityIntegrationTest`.
- **Batas percobaan login (2026-11-28):** `LoginAttemptLimiter` menghitung gagal per (username + IP) — maks 5 / 15 menit — dan per IP — maks 20 / 15 menit; lewat batas → 429 + `Retry-After`, bahkan bila password akhirnya benar. Kunci per akun saja ditolak karena siapa pun bisa mengunci Owner dengan sengaja (lockout attack). Login sukses menghapus hitungan akun, bukan hitungan IP. Disimpan di memori: hilang saat restart, cukup untuk satu instance; beberapa instance butuh store bersama (DB/Redis). Di balik reverse proxy, IP asli butuh `server.forward-headers-strategy`.
- **Manajemen user (2026-11-28):** Owner menambah operator (`POST /api/v1/users`), melihat daftar, menonaktifkan/mengaktifkan, dan reset password operator; setiap user mengganti password sendiri lewat `POST /api/v1/auth/change-password` dengan password lama (id user dari token, bukan dari body). Akun OWNER tidak bisa dibuat, dinonaktifkan, atau di-reset lewat API, sehingga Owner tidak bisa terkunci. Nonaktif, reset, dan ganti password mencabut semua refresh token user — termasuk agar token di perangkat hilang tidak hidup lagi saat akun diaktifkan kembali. Access token yang sudah terbit tetap berlaku sampai habis (≤ 15 menit), konsekuensi JWT stateless.
- **Password:** `PasswordPolicy` — minimal 12 karakter, maksimal **72 byte UTF-8**. BCrypt hanya memakai 72 byte pertama dan Spring Security 7 melempar `IllegalArgumentException` saat meng-encode yang lebih panjang (dibuktikan dengan probe); tanpa cek ini password panjang atau beraksen menjadi 500.
- **Belum:** CORS untuk frontend, kolom "siapa" di aksi bisnis, HTTPS. (Diperbarui: HTTPS ADR-024, "siapa" ADR-022, frontend tanpa CORS dan refresh token di cookie ADR-029.)

## ADR-022 — Jejak "siapa" dengan Spring Data JPA Auditing
- **Keputusan (pemilik):** setiap aksi bisnis tercatat pelakunya sejak sekarang, walau saat ini semua aksi oleh Owner. 15 tabel bisnis (procurement, processing, green bean, roasting, dan **setiap baris ledger**) mendapat `created_by` (V18), diisi otomatis oleh `@CreatedBy` dari `AuditorAware<UUID>` yang membaca subject JWT. Transisi batch terjadi di satu baris, jadi `processing_batches` punya `started_by`, `drying_started_by`, `completed_by`, `canceled_by`, diisi `recordTransitionActor` sesuai status yang baru dicapai.
- **Kenapa UUID, bukan relasi ke `UserAccount`:** modul bisnis cukup tahu "id pelaku" dan tidak bergantung pada modul security; integritas tetap dijaga FK di DB. Kolom nullable: baris sebelum V18 dan pekerjaan tanpa user login (startup, pemanggilan service langsung) memang tidak punya pelaku.
- **Konfigurasi:** `@EnableJpaAuditing` ada di `AuditingConfiguration`, bukan di kelas aplikasi, agar `@WebMvcTest` tidak butuh context JPA.
- **Belum:** pelaku belum ditampilkan di response API maupun traceability.

## ADR-023 — Backup dengan `pg_dump`, dibuktikan dengan restore di container sementara
- **Keputusan:** tool resmi PostgreSQL, bukan kode aplikasi. `scripts/backup.sh` (format custom, file sementara lalu rename agar dump gagal tidak terlihat valid, SHA-256, simpan 14), `scripts/verify-backup.sh` (restore ke `postgres:18` sementara via Docker: checksum, Flyway, jumlah baris pasti, selisih ledger vs stok), `scripts/restore.sh` (hanya ke database **baru**; menimpa database asli adalah langkah manual yang disengaja). Runbook di `docs/OPERATIONS.md`.
- **Kenapa verifikasi di container:** backup baru terbukti bila bisa di-restore, dan pengujian itu tidak boleh menyentuh server yang menyimpan data asli.
- **Test:** `BackupRestoreIntegrationTest` membuat dump dari skema V1–V18 di Testcontainers lalu menjalankan `verify-backup.sh` yang sama; dump palsu ditolak. Mutation: script yang mencetak "Restore OK" tanpa restore → test gagal.
- **Uji nyata 2026-11-28:** backup DB dev (V7, 8 MB) berhasil dan lolos verifikasi.
- **Belum:** salinan otomatis ke luar PC, enkripsi file backup, point-in-time recovery (WAL archiving) — dipertimbangkan saat pindah ke server/cloud.

## ADR-024 — Docker Compose dengan Caddy sebagai satu-satunya pintu HTTPS
- **Keputusan:** `compose.yaml` (menggantikan template bawaan `postgres:latest`, L5): `db` PostgreSQL 18 dengan volume, port hanya `127.0.0.1` untuk backup; `app` dari `Dockerfile` multi-stage (JDK 21 build, JRE 21 runtime, user non-root), tanpa port publik; `caddy:2` sebagai reverse proxy HTTPS dengan header keamanan (HSTS, nosniff, frame deny, tanpa `Server`). LAN: `tls internal` (CA lokal Caddy, dipasang sekali di tiap perangkat); cloud: domain + Let's Encrypt otomatis. Secret dari `.env` (gitignored), compose gagal start bila kosong. `SERVER_FORWARD_HEADERS_STRATEGY=native` agar throttle login melihat IP asli.
- **Alternatif ditolak:** HTTPS langsung di Spring Boot (keystore manual, perpanjangan sertifikat sendiri); Nginx + certbot (lebih banyak bagian bergerak dibanding Caddy yang mengurus sertifikat otomatis); Spring Boot buildpacks (`build-image`) — butuh builder besar dari internet, Dockerfile lebih transparan untuk ditinjau.
- **Uji nyata 2026-11-28** (project terpisah `roastflow-check`, lalu dihapus): build image, Flyway V1–V18 di DB baru, Owner dari env, HTTPS/HTTP2, 401 tanpa token, login + token, `X-Forwarded-For` palsu tidak bisa melewati throttle (429), backup DB compose lolos `verify-backup.sh` dengan 0 selisih ledger.
- **Catatan:** dependency `spring-boot-docker-compose` tetap ada tapi `spring.docker.compose.enabled=false`, jadi menjalankan aplikasi dari IDE tidak ikut menyalakan seluruh stack.

## ADR-025 — Dokumentasi OpenAPI dengan springdoc, mati secara default
- **Keputusan (disetujui pemilik):** `springdoc-openapi-starter-webmvc-ui` 3.2.0 (rilis terakhir yang dibangun terhadap Spring Boot 4.1; 3.2.1 sudah Boot 4.2). Spec dibuat dari controller dan anotasi validasi yang sudah ada, tanpa anotasi Swagger di controller. `OpenApiConfiguration` menambah skema `bearer-jwt` untuk semua operasi; login, refresh, dan logout ditandai tanpa token lewat `OpenApiCustomizer` (daftar path sama dengan aturan `permitAll`).
- **Mati secara default:** `/v3/api-docs` dan Swagger UI hanya aktif bila `ROASTFLOW_API_DOCS_ENABLED=true`. Path itu baru di-`permitAll` bila aktif, jadi saat mati jawabannya 401 seperti route tak dikenal lain (deny-by-default tetap utuh). Dibuka tanpa token karena browser tidak bisa mengirim bearer token saat membuka halaman; endpoint bisnis yang dicoba dari Swagger tetap butuh token lewat tombol *Authorize*.
- **Kenapa tidak dibuka di produksi:** peta API lengkap memudahkan penyerang memetakan endpoint; untuk satu bisnis tidak ada konsumen API pihak ketiga. `compose.yaml` sengaja tidak meneruskan variabel ini.
- **Test:** `ApiDocsDisabledIntegrationTest` (default → 401), `ApiDocsEnabledIntegrationTest` 4 (spec + skema bearer, endpoint publik tanpa token, Swagger UI terbuka, API tetap 401). Mutation: path selalu dibuka → test default gagal (404, bukan 401); customizer dimatikan → test endpoint publik gagal.

## ADR-026 — Pagination dengan urutan tetap per resource
- **Keputusan (disetujui pemilik, 2026-11-29):** 9 list utama (suppliers, farms, coffee-varieties, purchases, cherry-lots, processing-batches, green-bean-lots, roasting-batches, users) mengembalikan `PageResponse` `{content, page, size, totalElements, totalPages}`, bukan array. `?page=` (≥ 0, default 0) dan `?size=` (1–100, default 20) dibaca lewat `PageQuery` + `@Valid`; di luar batas → 400, tidak dikoreksi diam-diam. List per induk (steps, sortings, weighings) tetap array karena kecil per lot/batch.
- **Urutan tetap, ditentukan service:** master data per nama (users per username tanpa beda huruf besar/kecil, sama dengan sebelumnya), purchase per tanggal beli terbaru, processing per tanggal mulai terbaru, roasting per tanggal roasting terbaru, cherry/green bean lot per waktu dibuat terbaru; semua diakhiri `id` agar baris tidak berulang atau hilang di antara halaman. Urutan pilihan client ditunda: nama properti yang salah menjadi 500 (dibuktikan dengan mutation), jadi butuh daftar putih bila nanti dibutuhkan.
- **Kenapa record sendiri:** bentuk JSON `Page` milik Spring Data bukan kontrak yang stabil antar versi.
- **Breaking change** dilakukan sebelum frontend ada; satu-satunya client saat ini adalah pemilik.
- **N+1:** list purchase memakai `@EntityGraph` (M2); list roasting memuat roasted lot satu halaman dengan satu query `IN`, bukan satu per batch. Dibuktikan dengan test yang membandingkan jumlah statement halaman 1 baris dan 3 baris.
- **Test:** `PaginationIntegrationTest` (9 endpoint di skema nyata, parameter tidak sah, telusur semua halaman tanpa duplikat dan urut). Mutation: tanpa `@Valid`, urutan dibalik, nama kolom urutan salah, lookup per baris → masing-masing gagal.

## ADR-027 — Salinan backup terenkripsi di luar PC dan peringatan lewat Telegram
- **Keputusan (pemilik, 2026-11-29):** tujuan salinan berupa **folder umum** (hard disk eksternal atau folder sinkron cloud), peringatan lewat **Telegram bot**. Semua berupa script bash + systemd user timer; tidak ada dependency aplikasi baru dan tidak ada kode Java yang berubah.
- **Salinan (`offsite-copy.sh`):** gpg simetris AES-256 dengan passphrase dari file (bukan argumen), karena backup berisi kontak supplier dan harga. Folder tujuan harus sudah ada (disk tidak tercolok tidak boleh berarti salinan tertulis di PC sendiri). Salinan ditulis sebagai `.partial`, didekripsi ulang dari tujuan dan dibandingkan dengan checksum asli, baru di-rename; `trap` menghapus `.partial` di setiap jalur gagal.
- **Pemantauan (`healthcheck.sh`, tiap 15 menit):** aplikasi `UP`, umur backup lokal ≤ 26 jam, umur salinan luar ≤ 8 hari, disk < 90%. Status disimpan sebagai daftar *jenis* masalah; peringatan hanya saat daftar itu berubah, sehingga angka yang terus berubah (umur backup) tidak memicu pesan tiap jam.
- **Notifikasi (`notify.sh`):** token Telegram diberikan ke curl lewat config di stdin, tidak lewat argumen; tanpa token peringatan hanya dicatat di log.
- **Alternatif ditolak:** rclone ke cloud (alat baru + kredensial cloud di PC; folder sinkron sudah cukup), email (butuh server SMTP), cron (tidak terpasang; systemd timer `Persistent=true` juga menyusul run yang terlewat saat PC mati).
- **Test:** `OperationsScriptsTest` 11 (bash asli; health dari `file://`, Telegram dari server HTTP lokal, gpg dari home sementara, PostgreSQL ke port tertutup — tidak menyentuh DB mana pun). Test salinan rusak (gpg palsu yang merusak output) menemukan bug: `.partial` tertinggal di tujuan; diperbaiki dengan `trap`. Mutation: status per pesan, `mkdir -p` tujuan, tanpa dekripsi ulang, tanpa `trap` nightly → masing-masing gagal.
- **Batas:** pemantauan berjalan di PC yang sama; bila PC mati total tidak ada peringatan. Pemantauan dari luar dipertimbangkan saat pindah ke server.

## ADR-028 — Traceability maju di modul read-only `traceability`
- **Keputusan (pemilik, 2026-11-29):** modul baru `traceability` (tanpa tabel, tanpa repository) dengan `GET /api/v1/traceability/purchases/{id}` dan `GET /api/v1/traceability/farms/{id}`. Procurement tidak boleh bergantung ke modul hilir (akan menjadi siklus), dan menaruhnya di `roasting` akan menambah dependency roasting → processing/procurement; modul terpisah membuat arahnya satu: `traceability` → procurement, processing, greenbean, roasting, dan tidak ada modul bisnis yang mendapat dependency baru.
- **Bentuk:** pohon purchase → cherry lot → processing batch (lot green bean `null` bila belum selesai) → green bean lot → sorting → lot GOOD/DEFECT → roasting dan disposisi; pembelian green bean langsung muncul di `greenBeanLots`. Farm = daftar purchase-nya (tanggal beli terlama dulu) + total gabungan. Ringkasan hanya angka terukur: green bean yang masuk stok, jumlah dan kode roasting, total roasted output. Rantai selalu pohon karena satu cherry lot satu purchase dan roasting satu lot GOOD (tidak ada blend, dikonfirmasi pemilik).
- **Query:** tiap tingkat dimuat sekali untuk semua purchase lewat contract modul pemilik (`findByPurchaseIds`, `findByCherryLotIds`, `GreenBeanLotService.traceForward`, `findByGreenBeanLotIds`), lalu dirangkai lewat id. `greenbean` menelusuri strukturnya sendiri dan mengembalikan daftar datar; hanya satu tingkat sorting karena hanya lot `UNSORTED` yang bisa disortir — bila sortir ulang (mis. K6) diizinkan, `traceForward` yang berubah. Test membuktikan jumlah statement tidak bertambah saat roasting ditambah.
- **Akses:** OWNER saja (aturan default `/api/v1/**`), karena pohon memuat supplier dan data purchase.
- **Test:** `ForwardTraceabilityIntegrationTest` 7. Mutation: lot hasil sorting tidak dimuat, disposisi tidak dimuat, roasting per baris, ringkasan tanpa turun ke lot hasil sorting, operator roasting diberi akses → masing-masing gagal.

## ADR-029 — Frontend web satu origin dengan API; refresh token di cookie HttpOnly
- **Keputusan (pemilik, 2026-11-29):** frontend React + TypeScript + Vite dengan Mantine dan TanStack Query, di folder `frontend/` repo ini; tipe API digenerate dari OpenAPI (ADR-025). Frontend disajikan Caddy dari **alamat yang sama** dengan API (`/` → file SPA, `/api` → Spring Boot), dan saat development lewat proxy Vite. Karena satu origin, **CORS tidak dinyalakan** (`.cors(disable)`); test memastikan origin asing tidak mendapat `Access-Control-Allow-Origin`. PWA boleh dipasang di HP, tetapi **tanpa input offline**: perubahan stok yang diantrekan offline akan bentrok dengan lock dan batas alokasi.
- **Refresh token:**
  - Login dari browser: refresh token hanya dikirim sebagai cookie `roastflow_refresh` (`HttpOnly; Secure; SameSite=Strict; Path=/api/v1/auth`, umur sama dengan token), dan field refresh di body bernilai `null`. Access token (15 menit) hanya disimpan di memori frontend.
  - Client tanpa cookie (skrip, mobile nanti) memakai header `X-Refresh-Token-Transport: body` untuk perilaku lama.
  - **Token dibalas lewat jalur yang sama dengan asalnya:** refresh dengan cookie selalu dibalas cookie baru dan tidak pernah lewat body, walaupun header transport dikirim. Kalau tidak, script di halaman (XSS) bisa membaca token 14 hari dari body.
  - Rotasi, deteksi replay, dan pencabutan sesi tidak berubah (`AuthServiceImpl`); hanya controller yang memilih transport.
- **CSRF:** cookie dikirim otomatis, jadi refresh/logout lewat cookie ditolak 403 bila `Sec-Fetch-Site` ada dan bukan `same-origin`. `same-site` tidak cukup, karena halaman di port lain pada IP LAN yang sama dianggap same-site. Browser tanpa header itu tetap tertahan `SameSite=Strict`. Cara ini tidak butuh daftar origin dan tetap jalan di belakang Caddy maupun proxy Vite.
- **Alternatif ditolak:** `localStorage` (satu XSS mencuri token 14 hari); CORS dengan daftar origin (tidak dibutuhkan selama satu origin; ditambahkan bila frontend dipindah ke domain lain); prefix `__Host-` (mewajibkan `Path=/`, sehingga cookie ikut di setiap request API).
- **Test:** `RefreshTokenCookieIntegrationTest` 8; `SecurityIntegrationTest` dan `UserManagementIntegrationTest` tetap menguji jalur body lewat header. Mutation: token bocor ke body, cek `Sec-Fetch-Site` dihapus, `HttpOnly`/`SameSite` dilemahkan, cookie tidak dihapus saat logout → masing-masing gagal.
- **Langkah 2 (2026-11-29):** kerangka `frontend/` dengan versi persis (rilis ≥ 2 minggu, TypeScript 5.9 karena `openapi-typescript` belum mendukung 7), `ignore-scripts=true` dan `npm audit` di CI. Caddy menyajikan SPA (`try_files` ke `index.html`, aset ber-hash di-cache permanen) dengan CSP `script-src 'self'`; `style-src` memakai `'unsafe-inline'` karena Mantine menulis variabel CSS ke tag `<style>`. Hanya `/api/*` dan `/actuator/health` yang diteruskan ke aplikasi. Input tanggal memakai `<input type="date">` bawaan (picker native di HP, nilai `YYYY-MM-DD`), terisi hari ini tetapi selalu terlihat dan bisa diubah. Klien API: refresh sekali saat 401, dan beberapa 401 sekaligus berbagi satu refresh — refresh kedua dengan cookie yang sama akan dianggap replay dan mengakhiri semua sesi. Aturan tahap per metode dibaca dari `GET /processing-batches/methods`, tidak disalin ke frontend.
