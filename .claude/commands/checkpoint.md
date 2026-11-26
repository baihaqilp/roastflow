---
description: Simpan checkpoint progres RoastFlow (status, test, dokumen, commit)
---

Buat checkpoint progres RoastFlow:

1. Jalankan `./mvnw test` dan rangkum hasilnya (jumlah test, gagal, error).
2. Periksa `git status` dan `git diff --stat` untuk melihat apa yang berubah sejak commit terakhir.
3. Perbarui `docs/PROGRESS.md`:
   - tabel "Ringkasan per modul" dan "Status test" sesuai kondisi nyata,
   - centang task yang benar-benar selesai (test hijau),
   - tambahkan entri baru di paling atas "Log sesi": tanggal — apa yang dikerjakan — hasil test — catatan.
4. Jika ada keputusan arsitektur/desain baru, tambahkan ADR di `docs/DECISIONS.md`. Jika ada migration baru, perbarui `docs/DATABASE.md`. Jika ada business rule baru, perbarui `docs/DOMAIN.md`.
5. Tulis hanya yang berhasil dan sudah selesai; jangan catat riwayat error yang sudah diperbaiki.
6. Usulkan commit message (conventional commits, English). Jangan commit sebelum saya setuju.
