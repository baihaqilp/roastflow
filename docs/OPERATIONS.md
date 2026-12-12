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

- Login dari browser menerima refresh token sebagai cookie HttpOnly, bukan di body (ADR-029). Skrip yang butuh refresh token di body mengirim header `X-Refresh-Token-Transport: body`.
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

### Salinan di luar PC (aturan 3-2-1)

Backup di PC yang sama ikut hilang bila disk rusak atau PC dicuri. `scripts/offsite-copy.sh <folder>` mengenkripsi backup terbaru (gpg AES-256) lalu menyalinnya ke folder di luar PC: hard disk eksternal atau folder sinkron Google Drive/Dropbox.

```bash
# Sekali: buat passphrase dan simpan JUGA di password manager. Tanpa passphrase ini backup tidak bisa dibuka.
mkdir -p ~/.config/roastflow && chmod 700 ~/.config/roastflow
openssl rand -base64 32 > ~/.config/roastflow/backup-passphrase && chmod 600 ~/.config/roastflow/backup-passphrase

ROASTFLOW_BACKUP_PASSPHRASE_FILE=~/.config/roastflow/backup-passphrase ./scripts/offsite-copy.sh /run/media/$USER/BACKUP/roastflow
```

- Folder tujuan harus sudah ada; bila tidak ada (disk belum dicolok) script menolak, agar salinan tidak diam-diam tertulis di disk PC sendiri.
- Salinan di tujuan langsung didekripsi ulang dan dibandingkan dengan checksum asli; hanya salinan yang lolos yang diberi nama final. Salinan yang gagal dihapus.
- Menyimpan 8 salinan terakhir di tujuan (`OFFSITE_KEEP`). File di tujuan tidak berisi data terbaca tanpa passphrase.

### Jadwal otomatis (systemd timer)

PC ini memakai systemd (cron tidak terpasang). Unit ada di `deploy/systemd/`:

| Timer | Kapan | Menjalankan |
| --- | --- | --- |
| `roastflow-backup.timer` | tiap hari 21:00 (menyusul saat boot bila PC mati) | `scripts/nightly.sh`: backup lokal, lalu salinan luar PC bila `OFFSITE_DIR` diisi; gagal → peringatan |
| `roastflow-healthcheck.timer` | tiap 15 menit | `scripts/healthcheck.sh` |

```bash
cp deploy/systemd/ops.env.example ~/.config/roastflow/ops.env && chmod 600 ~/.config/roastflow/ops.env   # lalu isi
mkdir -p ~/.config/systemd/user && cp deploy/systemd/roastflow-*.{service,timer} ~/.config/systemd/user/
systemctl --user daemon-reload
systemctl --user enable --now roastflow-backup.timer roastflow-healthcheck.timer
sudo loginctl enable-linger "$USER"   # agar timer tetap jalan walau belum login
systemctl --user list-timers          # cek jadwal; log: journalctl --user -u roastflow-backup
```

Untuk stack compose, isi juga `PGPORT=5434` dan `BACKUP_DIR=.../backups/production` di `ops.env`, agar dump produksi tidak tercampur dengan dump DB dev di `backups/`.

Path repo di file `.service` diasumsikan `~/Documents/porto/RoastFlow`; ubah `ExecStart` bila berbeda.

## 3. Uji backup (bulanan, dan setiap habis migration baru)

```bash
./scripts/verify-backup.sh backups/roastflow-<waktu>.dump
```

Me-restore di container `postgres:18` sementara (database asli tidak tersentuh), lalu menampilkan checksum, versi Flyway, jumlah baris per tabel, dan jumlah selisih ledger vs stok. Backup yang belum pernah berhasil di-restore **belum terbukti** sebagai backup.

## 4. Pemulihan saat bencana

1. Hentikan aplikasi.
2. Pilih backup terakhir yang lolos `verify-backup.sh`. Bila backup lokal ikut hilang, ambil dari salinan luar PC lalu dekripsi dulu:
   ```bash
   gpg --decrypt --output backups/roastflow-<waktu>.dump /path/salinan/roastflow-<waktu>.dump.gpg
   cp /path/salinan/roastflow-<waktu>.dump.sha256 backups/
   ./scripts/verify-backup.sh backups/roastflow-<waktu>.dump
   ```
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

- Image Caddy dibangun bersama frontend (`deploy/caddy.Dockerfile`), jadi `docker compose up -d --build` mengirim aplikasi web dan API sekaligus. Caddy hanya meneruskan `/api/*` dan `/actuator/health` ke aplikasi; jalur lain adalah aplikasi web.
- Alamat: `https://<ROASTFLOW_SITE_ADDRESS>:8443` — buka alamat ini di browser HP/laptop untuk memakai aplikasi web (port dari `HTTPS_PORT`; 443 di PC ini sudah dipakai program lain).
- Tanggal bisnis (validasi "tidak boleh di masa depan", tanggal di kode) mengikuti `ROASTFLOW_TIMEZONE` (default `Asia/Jakarta`). Tanpa ini container memakai UTC dan setiap pagi sebelum 07.00 WIB tanggal hari ini ditolak.
- Compose menolak start bila `DB_PASSWORD` atau `ROASTFLOW_JWT_SECRET` kosong. `.env` ada di `.gitignore`.
- Database compose **terpisah** dari PostgreSQL yang terpasang langsung di PC (volume `db-data`). Memindahkan data lama: `backup.sh` dari DB lama, lalu `restore.sh` ke DB compose (`PGPORT=5434`).
- Backup DB compose: `PGPORT=5434 PGPASSWORD=<DB_PASSWORD> ./scripts/backup.sh`.

### Di jaringan lokal (Wi-Fi tempat usaha)

1. Set `ROASTFLOW_SITE_ADDRESS` ke IP PC di LAN (mis. `192.168.1.10`). IP harus tetap (reservasi DHCP di router): sertifikat, alamat di HP, dan healthcheck terikat ke IP itu. Browser tidak mengirim SNI untuk alamat IP; `default_sni` di `deploy/Caddyfile` menangani itu.
2. Caddy membuat sertifikat sendiri (`tls internal`). Agar HP/laptop lain percaya, pasang sertifikat root Caddy **sekali** di tiap perangkat:
   ```bash
   docker compose cp caddy:/data/caddy/pki/authorities/local/root.crt ./caddy-root.crt
   ```
   Android: Pengaturan → Keamanan → Enkripsi & kredensial → Instal sertifikat → CA. iPhone: kirim file, instal profil, lalu aktifkan di Pengaturan → Umum → Info → Pengaturan Kepercayaan Sertifikat.
3. Buka port `HTTPS_PORT` di firewall PC hanya untuk jaringan lokal. Dengan firewalld (Wi-Fi di zona `public`):
   ```bash
   sudo firewall-cmd --zone=public --permanent \
     --add-rich-rule='rule family="ipv4" source address="192.168.1.0/24" port port="8443" protocol="tcp" accept'
   sudo firewall-cmd --reload
   ```
   Gejala bila lupa: dari PC aplikasi terbuka, dari HP "site can't be reached".
4. Pasang di layar utama HP (PWA: `frontend/public/manifest.json`, tanpa mode offline agar stok tidak pernah tampil basi). Pasang sertifikat root dulu (langkah 2); tanpa itu Chrome hanya membuat pintasan yang membuka tab browser. Android/Chrome: menu ⋮ → **Instal aplikasi** (atau Tambahkan ke layar utama). iPhone/Safari: tombol Bagikan → **Tambah ke Layar Utama**.

### Di server/cloud dengan domain

Set `ROASTFLOW_SITE_ADDRESS=roastflow.domainanda.com`, hapus baris `tls internal` di `deploy/Caddyfile`, buka port 80 dan 443 (ubah `HTTPS_PORT=443` dan tambahkan `80:80`). Caddy mengambil sertifikat Let's Encrypt otomatis. Sebelum itu: backup otomatis ke luar server dan pemantauan (lihat ADR-023/024).

### IP asli di balik Caddy

`SERVER_FORWARD_HEADERS_STRATEGY=native` membuat aplikasi memakai `X-Forwarded-For` dari Caddy (jaringan privat Docker) sehingga batas percobaan login melihat IP pengguna. Caddy menimpa header yang dikirim client, jadi IP palsu tidak bisa dipakai untuk menghindari batas (diuji 2026-11-28: 5 percobaan dengan `X-Forwarded-For` berbeda tetap berujung 429).

## 6. Pemantauan dan peringatan

`scripts/healthcheck.sh` memeriksa: aplikasi `UP` (`ROASTFLOW_HEALTH_URL`), backup lokal terbaru ≤ 26 jam, salinan luar PC terbaru ≤ 8 hari (bila `OFFSITE_DIR` diisi), dan disk folder backup < 90%. Peringatan dikirim **hanya saat status berubah** (masalah baru muncul, atau pulih), jadi tidak berulang tiap 15 menit; umur backup yang terus bertambah tidak memicu pesan baru.

Peringatan lewat Telegram (`scripts/notify.sh`):
1. Chat **@BotFather** di Telegram → `/newbot` → simpan token.
2. Kirim pesan apa saja ke bot itu, lalu buka `https://api.telegram.org/bot<TOKEN>/getUpdates` dan ambil `chat.id`.
3. Isi `TELEGRAM_BOT_TOKEN` dan `TELEGRAM_CHAT_ID` di `~/.config/roastflow/ops.env`, lalu uji: `set -a; . ~/.config/roastflow/ops.env; set +a; ./scripts/notify.sh "test"`.

Tanpa token, peringatan hanya masuk log (`journalctl --user -u roastflow-healthcheck`). Token dikirim ke curl lewat stdin, tidak muncul di daftar proses maupun log.

## 7. Belum ada

- CORS untuk frontend web (saat frontend dibuat).
- Pemantauan dari luar PC (bila PC mati total, healthcheck di PC itu juga mati); dipertimbangkan saat pindah ke server.
