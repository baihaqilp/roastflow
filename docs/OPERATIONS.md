# RoastFlow — Operations runbook

Panduan menjalankan RoastFlow dengan data bisnis nyata. Keputusan di baliknya: ADR-021 (security), ADR-023 (backup).

## 1. Menjalankan aplikasi

```bash
export ROASTFLOW_JWT_SECRET='<hasil: openssl rand -base64 48>'   # wajib, ≥ 32 byte; simpan di password manager
export DB_PASSWORD='<password PostgreSQL>'
# Hanya saat pertama kali (tabel users masih kosong):
export ROASTFLOW_OWNER_USERNAME=owner
export ROASTFLOW_OWNER_PASSWORD='<≥ 12 karakter>'
./mvnw spring-boot:run
```

- Tanpa `ROASTFLOW_JWT_SECRET` aplikasi menolak start. Mengganti secret membuat semua access token lama tidak berlaku (semua user login ulang).
- Database lain (mis. hasil restore) bisa dipakai tanpa mengubah file: `SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/<nama_db>`.

## 2. Backup

```bash
./scripts/backup.sh
```

- Menulis `backups/roastflow-<waktu UTC>.dump` + `.sha256`. Hanya **membaca** database.
- Menyimpan 14 backup terakhir (`KEEP=30 ./scripts/backup.sh` untuk mengubah).
- Koneksi dari `PGHOST`/`PGPORT`/`PGUSER`/`PGPASSWORD` (atau `DB_PASSWORD`), default `localhost:5432`, user `postgres`, database `roastflow`.
- Folder `backups/` ada di `.gitignore`: isinya data bisnis (kontak supplier, harga). **Jangan pernah di-commit.**

### Jadwal (cron, tiap hari 21:00)

```cron
0 21 * * * cd /path/ke/RoastFlow && DB_PASSWORD='...' ./scripts/backup.sh >> backups/backup.log 2>&1
```

### Aturan 3-2-1

Backup di PC yang sama ikut hilang bila disk rusak atau PC dicuri. Minimal **satu salinan di luar PC**: hard disk eksternal yang tidak selalu tercolok, atau cloud storage. Salin file `.dump` **beserta** `.sha256`.

## 3. Uji backup (bulanan, dan setiap habis migration baru)

```bash
./scripts/verify-backup.sh backups/roastflow-<waktu>.dump
```

Me-restore di container `postgres:18` sementara (database asli tidak tersentuh), lalu menampilkan checksum, versi Flyway, jumlah baris per tabel, dan jumlah selisih ledger vs stok. Backup yang belum pernah berhasil di-restore **belum terbukti** sebagai backup.

## 4. Pemulihan saat bencana

1. Hentikan aplikasi.
2. Pilih backup terakhir yang lolos `verify-backup.sh`.
3. Restore ke database **baru** (script menolak menimpa database yang ada):
   ```bash
   ./scripts/restore.sh backups/roastflow-<waktu>.dump roastflow_restored
   ```
4. Jalankan aplikasi ke database itu dan periksa: `SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/roastflow_restored ./mvnw spring-boot:run`, login, cek `GET /api/v1/inventory/reconciliation` dan beberapa data terakhir.
5. Bila sudah benar, pilih salah satu:
   - tetap memakai `roastflow_restored` lewat `SPRING_DATASOURCE_URL`; atau
   - tukar nama secara manual (aplikasi berhenti dulu):
     ```sql
     ALTER DATABASE roastflow RENAME TO roastflow_broken_<tanggal>;
     ALTER DATABASE roastflow_restored RENAME TO roastflow;
     ```
   Database lama disimpan dulu, **jangan langsung dihapus**.

Dengan backup harian, data yang bisa hilang paling banyak sejak backup terakhir (≤ 24 jam). Catat ulang transaksi hari itu dari catatan kertas/nota.

## 5. Sebelum dibuka di jaringan lokal atau cloud

- HTTPS lewat reverse proxy (mis. Caddy); tanpa HTTPS token login bisa disadap di Wi-Fi yang sama.
- Set `server.forward-headers-strategy` agar batas percobaan login melihat IP asli, bukan IP proxy.
- CORS untuk alamat frontend web.
