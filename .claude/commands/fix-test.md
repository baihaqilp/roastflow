---
description: Diagnosa dan perbaiki test yang gagal berdasarkan root cause
argument-hint: "[nama test class, opsional]"
---

Ada test yang gagal. Target: $ARGUMENTS (jika kosong, jalankan `./mvnw test`).

1. Jalankan test tersebut (`./mvnw -Dtest=<Class> test`) dan baca output lengkapnya, termasuk file di `target/surefire-reports/` bila perlu.
2. Temukan root cause dari `Caused by:` **paling dalam**. Sebutkan dalam 1–2 kalimat apa penyebabnya dan apakah itu masalah kode produksi, kode test, konfigurasi, atau lingkungan (Docker/DNS).
3. Cek penyebab yang pernah terjadi di proyek ini:
   - entity tanpa constructor no-arg `protected`,
   - test terhubung ke `localhost:5432/roastflow` alih-alih Testcontainers,
   - nama tabel/kolom entity tidak sama dengan migration (`ddl-auto=validate`),
   - perbandingan `BigDecimal` dengan `equals` (pakai `isEqualByComparingTo`),
   - Mockito `UnnecessaryStubbingException` atau mock yang belum di-stub,
   - import Spring Boot 3 (`@MockBean`, `org.springframework.boot.test.autoconfigure...`) di proyek Spring Boot 4.
4. Usulkan perbaikan minimal, jelaskan kenapa, lalu terapkan. **Jangan** mengedit migration V1–V7 atau menjalankan `flyway repair` tanpa izin saya.
5. Jalankan ulang test yang gagal, lalu `./mvnw test` untuk memastikan tidak ada yang rusak.
