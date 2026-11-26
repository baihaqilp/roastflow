---
description: Lanjutkan ke task berikutnya RoastFlow (mode mentor, langkah kecil)
argument-hint: "[task tertentu, opsional]"
---

Kita lanjutkan pengembangan RoastFlow.

1. Baca `docs/PROGRESS.md` dan temukan task pertama yang belum dicentang di "Checklist berikutnya". Jika saya menyebut task tertentu, kerjakan itu: $ARGUMENTS
2. Baca kode aktual yang terkait (entity, service, test, migration) sebelum mengusulkan apa pun. Jika dokumen berbeda dengan kode, ikuti kode dan sebutkan perbedaannya.
3. Jelaskan singkat dalam Bahasa Indonesia:
   - tujuan task dan hubungannya dengan alur bisnis (lihat `docs/DOMAIN.md`),
   - rencana langkah (maksimal 5 langkah kecil),
   - konsep backend yang dilatih di task ini (1–3 poin, berguna untuk interview).
4. Jika task butuh migration baru, dependency baru, perubahan struktur package, atau keputusan desain domain yang belum ada di `docs/`, **berhenti dan tanya saya dulu**.
5. Kerjakan langkah demi langkah sesuai konvensi di `CLAUDE.md`. Setelah tiap perubahan berarti, jalankan test yang relevan (`./mvnw -Dtest=... test`) dan tunjukkan hasilnya.
6. Jika test gagal, cari root cause dari `Caused by:` paling dalam; jangan menebak, jangan mengubah migration lama, dan jangan menjalankan `flyway repair`.
7. Setelah selesai: jalankan `./mvnw test`, centang task di `docs/PROGRESS.md`, tambah entri di "Log sesi", dan usulkan commit message (conventional commits, English). Jangan commit sebelum saya setuju.
