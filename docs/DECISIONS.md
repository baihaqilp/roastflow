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
- **Alternatif nanti:** optimistic locking (`@Version`) — bisa dibandingkan sebagai bahan belajar.

## ADR-008 — Struktur package: modul → layer, entity di `model/`
- **Keputusan:** `<modul>/{controller, model, model/dto, repository, service, service/impl, common}`; entity langsung di `model/`; enum di `common/`; service = interface + impl.
- **Alasan:** mengikuti kebiasaan pemilik sambil tetap memisahkan domain per modul.

## ADR-009 — Testcontainers untuk integration test
- **Keputusan:** repository & transaksi diuji terhadap PostgreSQL 18 asli via Testcontainers, bukan H2.
- **Alasan:** constraint, lock, dan tipe NUMERIC/TIMESTAMPTZ berperilaku sama dengan produksi.
