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
- Dokumentasi API (Swagger UI) mati secara default. Untuk development: `ROASTFLOW_API_DOCS_ENABLED=true`, lalu buka `http://localhost:8080/swagger-ui.html`; login dulu, lalu tempel `accessToken` di tombol *Authorize*. Jangan nyalakan di LAN tempat usaha atau server (ADR-025).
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

## 5. Menjalankan dengan Docker Compose (HTTPS, untuk LAN atau server)

`compose.yaml` menjalankan Caddy (HTTPS) → aplikasi → PostgreSQL 18. Hanya Caddy yang terbuka ke jaringan; aplikasi tidak punya port sendiri, database hanya di `127.0.0.1`.

```bash
cp .env.example .env        # isi DB_PASSWORD, ROASTFLOW_JWT_SECRET, password owner, ROASTFLOW_SITE_ADDRESS
docker compose up -d --build
docker compose logs -f app  # tunggu "Started RoastFlowApplication"
```

- Alamat: `https://<ROASTFLOW_SITE_ADDRESS>:8443` (port dari `HTTPS_PORT`; 443 di PC ini sudah dipakai program lain).
- Compose menolak start bila `DB_PASSWORD` atau `ROASTFLOW_JWT_SECRET` kosong. `.env` ada di `.gitignore`.
- Database compose **terpisah** dari PostgreSQL yang terpasang langsung di PC (volume `db-data`). Memindahkan data lama: `backup.sh` dari DB lama, lalu `restore.sh` ke DB compose (`PGPORT=5434`).
- Backup DB compose: `PGPORT=5434 PGPASSWORD=<DB_PASSWORD> ./scripts/backup.sh`.

### Di jaringan lokal (Wi-Fi tempat usaha)

1. Set `ROASTFLOW_SITE_ADDRESS` ke IP PC di LAN (mis. `192.168.1.10`; sebaiknya IP tetap dari router).
2. Caddy membuat sertifikat sendiri (`tls internal`). Agar HP/laptop lain percaya, pasang sertifikat root Caddy **sekali** di tiap perangkat:
   ```bash
   docker compose cp caddy:/data/caddy/pki/authorities/local/root.crt ./caddy-root.crt
   ```
   Android: Pengaturan → Keamanan → Enkripsi & kredensial → Instal sertifikat → CA. iPhone: kirim file, instal profil, lalu aktifkan di Pengaturan → Umum → Info → Pengaturan Kepercayaan Sertifikat.
3. Buka port `HTTPS_PORT` di firewall PC hanya untuk jaringan lokal.

### Di server/cloud dengan domain

Set `ROASTFLOW_SITE_ADDRESS=roastflow.domainanda.com`, hapus baris `tls internal` di `deploy/Caddyfile`, buka port 80 dan 443 (ubah `HTTPS_PORT=443` dan tambahkan `80:80`). Caddy mengambil sertifikat Let's Encrypt otomatis. Sebelum itu: backup otomatis ke luar server dan pemantauan (lihat ADR-023/024).

### IP asli di balik Caddy

`SERVER_FORWARD_HEADERS_STRATEGY=native` membuat aplikasi memakai `X-Forwarded-For` dari Caddy (jaringan privat Docker) sehingga batas percobaan login melihat IP pengguna. Caddy menimpa header yang dikirim client, jadi IP palsu tidak bisa dipakai untuk menghindari batas (diuji 2026-11-28: 5 percobaan dengan `X-Forwarded-For` berbeda tetap berujung 429).

## 6. Belum ada

- CORS untuk frontend web (saat frontend dibuat).
- Pemantauan (uptime, disk, error log) dan salinan backup otomatis ke luar PC.
