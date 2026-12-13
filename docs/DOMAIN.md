# RoastFlow — Domain Specification V1

Sumber: kebutuhan nyata bisnis pemilik (prosesor & roastery kopi). Dokumen ini adalah acuan business rules. Jika ada aturan baru dari pemilik, catat di sini.

## 1. Alur bisnis

```
PROCUREMENT          PROCESSING                    GREEN BEAN                     ROASTING
Supplier ─┐
Farm ─────┼─> Purchase ─> CherryLot ─> ProcessingBatch ─> GreenBeanLot ─> Resting ─> Sorting ─> RoastingBatch ─> Roasted Coffee
Variety ──┘                (rimbang, depulp, fermentasi, jemur, hulling)    (≥14 hari)  (GOOD/DEFECT)
```

Penjualan (ADR-031): Roasted Coffee → Pengemasan (pcs) → Penjualan; roasted curah dan green bean GOOD juga dijual per kg langsung dari lot. Harga ditetapkan Owner: per pcs untuk produk kemasan, per kg per lot untuk curah. Pengemasan mencatat berat aktual yang diambil dari roasted lot; selisih dengan pcs × berat bersih adalah susut kemasan (tidak boleh negatif). Saat dijual, kemasan diambil dari pengemasan paling awal (FIFO); total, diskon (wajib alasan), dan kembalian dihitung server; transaksi tidak pernah dihapus, hanya dibatalkan Owner dengan alasan, dan stok kembali ke asalnya. Pesanan WA (nama + HP wajib, ongkir opsional) menyisihkan stok saat dicatat: Dipesan → Dibayar → Selesai. Pesanan bisa dicetak sebagai invoice sebelum dibayar: jatuh tempo (opsional, tidak sebelum tanggal pesan), No. PO pembeli (opsional), serta kop dan rekening dari Data usaha milik Owner; setelah dibayar invoice bertanda lunas.

HPP (ADR-033): modal per kg = modal masuk ÷ berat aktual keluar di setiap tahap (cherry → green bean → GOOD → roasted → per pcs + kemasan); biaya tambahan per processing/roasting batch; DEFECT bermodal 0 (reject yang dijual di Kasir menjadi tambahan laba); diskon dibagi ke baris, ongkir bukan pendapatan; dihitung dari data terbaru dan hanya terlihat oleh Owner. Laba per purchase = penjualan yang stoknya berasal dari purchase itu (satu baris nota bisa dibagi ke beberapa purchase menurut pcs/kg); stok yang belum terjual tidak dihitung.

Kadang bisnis **membeli green bean langsung** (tanpa cherry): Purchase dengan `commodity = GREEN_BEAN` → GreenBeanLot (`POST /api/v1/green-bean-lots`). Dicatat: supplier, farm, varietas, metode proses, tanggal beli, harga/kg, berat, kode lot, dan tanggal hulling penjual bila diketahui. Purchase cherry hanya bisa menjadi CherryLot; purchase green bean hanya bisa menjadi GreenBeanLot.

## 2. Istilah

| Istilah | Arti |
| --- | --- |
| Cherry | Buah kopi segar yang dibeli dari petani/supplier |
| Rimbang | Sortir manual cherry untuk membuang defect |
| Depulping | Pengupasan kulit buah (honey & washed) |
| Drying / jemur | Penjemuran, biasanya 3–4 minggu, lebih lama di musim hujan |
| Hulling | Memisahkan biji dari kulit kering/sekam setelah kering |
| Green bean (GB) | Biji kopi mentah hasil hulling |
| Resting | Masa istirahat green bean sebelum roasting (minimal 14 hari) |
| Roasting loss | Penyusutan saat roasting (estimasi ±20%) |

## 3. Pembelian cherry

Dicatat: supplier, kebun (farm/origin), varietas, tanggal beli, harga per kg, total berat, total nilai (dihitung = harga/kg × berat, dibulatkan 2 desimal `HALF_UP`; hasil 0 setelah dibulatkan ditolak).
Skala: biasanya 5–50 kg per kedatangan.

**Purchase ≠ CherryLot.** Purchase adalah transaksi komersial; CherryLot adalah stok fisik yang bisa dipakai/dibagi.
Total berat awal semua CherryLot dari satu Purchase tidak boleh melebihi berat Purchase (dihitung dari berat awal, bukan sisa).
Status CherryLot: `AVAILABLE` → `DEPLETED` otomatis saat sisa berat 0.

## 4. Metode pengolahan

| Metode | Tahapan |
| --- | --- |
| NATURAL | rimbang → jemur |
| HONEY | depulping → rimbang → jemur |
| WASHED | depulping → rimbang → cuci → rendam 24 jam → jemur |
| ANAEROBIC_NATURAL | rimbang → fermentasi 4–5 hari → jemur |

Kategori: *classic* (natural, honey, washed) dan *experimental* (anaerobic, dan nanti bisa bertambah — desain harus extensible).

Batch bisa dibatalkan saat `PLANNED` (cherry kembali ke lot) atau `PROCESSING` (cherry dianggap susut, tidak kembali), dengan tanggal dan alasan; setelah mulai jemur tidak bisa dibatalkan (ADR-015).

Tahap sebelum jemur dicatat per batch (`POST /processing-batches/{id}/steps`): tanggal mulai, tanggal selesai (opsional), berat (opsional), catatan (opsional). Semua tahap metode wajib dan berurutan; jemur baru boleh dimulai setelah tahap terakhir. Tanggal tidak boleh mundur antar tahap. Berat tidak harus turun (rendam menambah berat). Detail: ADR-014.

Aturan:
- Tanggal penjemuran dicatat. Durasi dihitung dari tanggal nyata, **jangan diasumsikan 21 hari**.
- Tanggal mulai jemur diisi operator (tanggal nyata, bukan tanggal input) dan tidak boleh sebelum tanggal mulai proses: jemur selalu setelah proses.
- Tanggal mulai proses tidak boleh sebelum tanggal beli cherry. Tanggal mulai proses **boleh** di masa depan (batch `PLANNED`); tanggal beli, mulai jemur, selesai jemur, dan hulling **tidak boleh** di masa depan.
- Berat **tidak wajib dicatat di setiap tahap**. Yang dicatat: berat input cherry dan **berat green bean setelah jadi**.
- **Lot splitting didukung**: satu CherryLot boleh dipakai beberapa ProcessingBatch (walau saat ini biasanya 1 kedatangan = 1 batch).
- Cherry hasil rimbang (reject) tetap dijemur → menjadi **green bean grade rendah** (biasanya dibagikan ke tetangga). Ini berbeda asal-usulnya dengan defect hasil sorting green bean — jangan digabung jadi satu konsep.

## 5. Green bean, resting, sorting

- Setelah hulling → **GreenBeanLot** (berat, origin, varietas, metode proses, ProcessingBatch sumber, tanggal).
  Contoh kode lot: `GB-2026-0001`.
- **Resting minimal 14 hari** sebelum boleh di-roast, dihitung dari tanggal hulling; untuk green bean beli tanpa tanggal hulling penjual, dari tanggal beli. Ini **validasi domain** (di entity/service), bukan sekadar validasi controller.
  - Contoh: hulling 1 Sep, hari ini 10 Sep → umur 9 hari → ❌ tidak boleh roast.
- **Sorting** dilakukan setelah resting 14 hari, boleh sebagian lot, dan wajib sebelum roasting (roasting hanya dari lot GOOD). Hasilnya lot anak GOOD/DEFECT (ADR-016). DEFECT yang dibagikan atau dijual tanpa nota dicatat (`dispositions`); reject yang dijual murah dengan nota lewat Kasir memakai harga curah per lot DEFECT (ADR-031).
- **Sorting V1** hanya 2 kategori:
  - `GOOD` — warna bagus, tidak hitam, tidak terlalu putih, tidak pecah.
  - `DEFECT` (low grade) — sisanya.
- Satu lot menghasilkan beberapa kategori → jangan simpan `grade` sebagai satu field di GreenBeanLot. Gunakan hasil sorting terpisah:
  ```
  GreenBeanSortingResult: id, greenBeanLotId, category (GOOD|DEFECT), weightKg, sortedAt, notes
  ```
- **Rekonsiliasi berat:** `GOOD + DEFECT ≤ berat green bean sumber` → jika lebih, tolak. Selisih = *unaccounted weight* (boleh jadi warning).

## 6. Roasting

- Penyusutan ±20% hanya **estimasi**. Simpan **berat input & output aktual**, hitung loss aktual.
- Roasting hanya dari lot green bean **GOOD** (sudah disortir), satu lot per batch (belum ada blend). Dicatat: tanggal, berat input/output, roast level (`LIGHT`, `MEDIUM_LIGHT`, `MEDIUM`, `MEDIUM_DARK`, `DARK`), catatan profil. Output harus lebih ringan dari input (ADR-017).
- Estimasi kebutuhan: `requiredGreenBean = targetRoasted / expectedYield` (mis. 1 kg / 0.8 = 1.25 kg).
- Dua skenario:
  - Berdasarkan pesanan (biasanya target 1 kg roasted).
  - Untuk stok (mis. roast 2–3 kg, lalu dialokasikan ke beberapa pelanggan).
  → Roasting **tidak boleh wajib terikat ke Order**. `RoastingBatch → RoastedCoffee inventory → (alokasi order | stok)`.

## 7. Inventory — transaction-based

Setiap perubahan stok adalah baris `InventoryTransaction`, bukan sekadar `setWeight(...)`.

```
CHERRY:      +25 kg IN (purchase)     −25 kg OUT_PROCESSING   = 0
GREEN_BEAN:  +5 kg IN (processing)    −1 kg OUT_ROASTING      = 4
ROASTED:     +0.8 kg IN (roasting)    −0.5 kg (order)          = 0.3
```

Field: `lot_id, lot_type, transaction_type, quantity_kg (>0), reference_type, reference_id, created_at`.
Penimbangan ulang: lot green bean (biasanya GOOD sebelum roasting) dan roasted coffee (sesudah roasting) bisa ditimbang ulang dengan alasan; selisihnya menjadi `ADJUSTMENT_IN`/`ADJUSTMENT_OUT`, tidak mengedit ledger lama (ADR-020).

Rekonsiliasi (`GET /api/v1/inventory/reconciliation`): saldo ledger per lot harus sama dengan sisa berat lot; selisih dilaporkan untuk diperiksa, tidak dikoreksi otomatis (ADR-018).

`reference_type/id` menghubungkan ke aktivitas bisnis (mis. `PROCESSING_BATCH` + id batch). Cherry masuk stok saat CherryLot dibuat: `IN` dengan reference `PURCHASE` + id purchase.

## 8. Traceability (fitur unggulan)

- **Backward:** Roasted Coffee → Green Bean Lot → Processing Batch → Cherry Lot → Purchase → Supplier / Farm / Variety.
- **Forward:** Farm → Cherry Lot → Processing Batch → Green Bean Lot → Sorting (GOOD/DEFECT) → Roasting.
- Endpoint mundur (ADR-019): `GET /api/v1/roasting-batches/{id}/traceability`, `GET /api/v1/green-bean-lots/{id}/traceability`.
- Endpoint maju (ADR-028): `GET /api/v1/traceability/purchases/{id}`, `GET /api/v1/traceability/farms/{id}` — pohon sampai setiap roasting dan disposisi, plus total green bean masuk stok dan roasted output.

- **Kode lot/batch (ADR-030):** dibuat otomatis dari format Owner bila kolom kode dikosongkan, misalnya `CH-2026-0001`; tahun di kode adalah tahun kejadian (beli, mulai proses, hulling, sortir, roasting) dan nomor urut mulai dari 1 setiap tahun. Hasil sortir memakai kode lot induk (`GB-2026-0001-G1`). Kode manual tetap boleh, asal belum dipakai.

## 9. Aktor

- **Owner** — semua data, laporan, biaya.
- **Processing operator** — mencatat processing, jemur, hulling.
- **Roasting operator** — mencatat roasting (dan nanti pengemasan).
- **Kasir** — mencatat penjualan dan pesanan (ADR-031); tidak melihat harga beli, supplier, atau laporan.

Akses (ADR-021, deny-by-default):

| Area | OWNER | PROCESSING_OPERATOR | ROASTING_OPERATOR |
| --- | --- | --- | --- |
| Supplier, farm, varietas, purchase (harga, kontak) | ✅ | ❌ | ❌ |
| Cherry lot (baca) | ✅ | ✅ | ❌ |
| Processing batch (semua aksi) | ✅ | ✅ | ❌ |
| Green bean lot (baca, termasuk traceability) | ✅ | ❌ | ✅ |
| Green bean: beli, sortir, disposisi, timbang ulang | ✅ | ❌ | ❌ |
| Riwayat disposisi DEFECT (baca; catatan bisa memuat pembeli dan harga) | ✅ | ❌ | ❌ |
| Roasting batch, roasted coffee lot (termasuk timbang ulang) | ✅ | ❌ | ✅ |
| Rekonsiliasi inventory | ✅ | ❌ | ❌ |
| Traceability maju (purchase/farm → roasting) | ✅ | ❌ | ❌ |
| Kelola user (tambah operator, nonaktif, reset password) | ✅ | ❌ | ❌ |
| Atur format kode lot/batch (kode otomatis tetap dipakai semua peran) | ✅ | ❌ | ❌ |
| Produk kemasan, harga per pcs, harga curah per kg per lot (Kasir: ❌) | ✅ | ❌ | ❌ |
| Pengemasan roasted coffee (catat, lihat; tanpa harga jual) | ✅ | ❌ | ✅ |
| Kasir: jual, lihat barang yang bisa dijual, nota (Kasir: ✅) | ✅ | ❌ | ❌ |
| Batalkan transaksi, ringkasan penjualan harian (Kasir: ❌) | ✅ | ❌ | ❌ |
| Ganti password sendiri | ✅ | ✅ | ✅ |

## 10. Kandidat entity

V1 inti: Supplier, Farm, CoffeeVariety, Purchase, CherryLot, ProcessingBatch, GreenBeanLot, GreenBeanSortingResult, RoastingBatch, RoastedCoffeeLot, InventoryTransaction.
Nanti (bila dibutuhkan): DryingRecord, FermentationRecord, HullingRecord, RestingRecord, RoastProfile, Order, OrderItem.

## 11. Di luar scope V1

Screen size, moisture %, cupping score, specialty/SCA grade, defect count, data lab kualitas, multi-tenant, piutang/tempo, pajak, printer thermal, HPP detail. Penjualan (POS) masuk scope sejak 2026-11-29, bertahap (ADR-031). Bisa masuk V2/V3.
