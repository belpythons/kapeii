# KPI Stage 6 — Struktur proyek, clone workspace, dan Spring best-practices

> Tahap penutup (analisis + hardening), sesuai permintaan: (1) jelaskan susunan
> folder proyek portal KPI baru, clone root workspace dan pindahkan portal
> standalone ke sana; (2) pastikan portal terpisah memakai Spring Java Framework
> best-practices. Tanggal: 2026-08-14.

## Ringkasan

| Item | Hasil |
|---|---|
| Analisis folder proyek | ✅ `docs/KPI-PROJECT-STRUCTURE.md` (dibuat) |
| Clone workspace root | ✅ `D:\KOD ING\KPI-CLONE` (salinan non-destruktif, git history semua repo utuh) |
| Spring hardening (aman, tanpa ubah kontrak API) | ✅ `java.version` 1.8→17; `KpiDocService` injeksi `PlatformTransactionManager`; tambah `README.md`; hapus `wget.log` dari tracking |
| Tes baru | ✅ 11 tes (5 unit + 6 smoke), semua lulus |
| Build & verifikasi live | ✅ `-Pdev` WAR 64,300,638 B; boot 8088; root redirect, 8 asset, upload/file/delete roundtrip OK |

## S1. Clone workspace root (non-destruktif)

- `robocopy D:\KOD ING\KPI D:\KOD ING\KPI-CLONE /E` dengan pengecualian folder
  ter-generate/artefak: `target/`, `logs/`, `__pycache__`, `kpi-portallama/`,
  `.opencode/`, `.vscode/`, `*.log`.
- `D:\KOD ING\KPI` (asli) tidak diubah; portal standalone `portal-kpi` tetap di
  lokasi semula. Kedua proyek (hybrid + portal) kini ada berdampingan di dalam
  `D:\KOD ING\KPI-CLONE\portal\`.
- Verifikasi paritas isi: 702 file asli vs 700 di clone — selisih hanya
  `serve.log` dan `wget.log` (keduanya sengaja dikecualikan oleh `*.log`).
  Git history semua repo (engineering-base, platform, hybrid, portal-kpi)
  terbawa utuh (`git log` bekerja di clone).

## S2. Spring best-practices — perubahan yang diterapkan

1. **`pom.xml`**: `<java.version>1.8</java.version>` → `17`. Kode sudah memakai
   `java.util.HexFormat` (API Java 17) di `KpiAuthService`; deklarasi lama tidak
   konsisten. Boot 2.7.18 mendukung Java 17. Build tetap berhasil.
2. **`KpiDocService`**: konstruktor kini menerima `PlatformTransactionManager`
   (bean Spring yang dikelola) lalu membungkusnya dalam `TransactionTemplate`,
   menggantikan `new DataSourceTransactionManager(dataSource)` yang membuat
   transaction-manager kedua. Semantik transaksi (satu commit, rollback, audit
   ERROR pada koneksi terpisah) tidak berubah — dipastikan oleh smoke test.
3. **`README.md`** (baru, root proyek): deskripsi produk, stack, cara menjalankan
   profil `dev`/`h2`/`prod`, variabel lingkungan, struktur, tautan operasional.
4. **`wget.log`** dihapus dari tracking git (`git rm --cached`) — artefak build
   yang tidak seharusnya masuk repo.
5. **Dokumentasi deviasi yang sengaja dipertahankan** (di `KPI-PROJECT-STRUCTURE.md`):
   `WebSecurityConfigurerAdapter` (idiom Boot 2.7), body `Map` mentah (parity
   byte-demi-byte `serve.py`), `JdbcTemplate` (port `kpi_db.py`), tanpa bean
   validation (urutan validasi meniru Python).

## S3. Tes baru (Safe + tests)

- `src/test/java/com/badaklng/kpi/service/KpiAuthServiceTest.java` (5 unit, tanpa
  Spring context): verifikasi PBKDF2 terhadap hash seed sungguhan (`admin`,
  `presdir`, h2-admin — semua `admin123`), tolak password salah, tolak format
  base64-legacy, tolak nilai malformed.
- `src/test/java/com/badaklng/kpi/KpiPortalSmokeTest.java` (6 smoke, `@SpringBootTest`
  RANDOM_PORT + profil h2): context loads, redirect `/kpi/` → grid 200, health
  `db.ok=true`, docs kosong, upload→docs 1 item→file→delete→docs kosong, delete
  doc tak dikenal → 404.
- Temuan tes: dengan `kpi.docs-cache-ttl-sec` default (30), asersi "docs kosong
  setelah delete" gagal karena cache belum kedaluwarsa — ini **parity yang benar**
  (`serve.py` juga tidak meng-invalidate `_kpi_docs_cache` pada upload/delete).
  Smoke test meng-set TTL 0 agar deterministik tanpa mengubah perilaku produksi.
- Hasil: **11/11 lulus** (`mvn test`).

## S4. Verifikasi live (profil dev, port 8088)

- `GET /kpi/` → 302 `Location /kpi/2025/index.html` → 200 (121,259 B, grid).
- Asset mirror: 8/8 `200` dengan ukuran/tipe benar (index.html 121,259 B,
  kpi-portal.js 10,451 B, kpi-upload.js 4,016 B, kpi-preview.js 10,210 B,
  kpi-preview.css 3,957 B, kpi-upload.css 1,868 B, kpi-modern.css 9,855 B,
  go_menu2020.js 1,166 B).
- `GET /api/kpi/health` → `{db:{ok:true}, ldap:{ok:false (off-jaringan)}, docs:0}`.
- Roundtrip: upload `stage6-sampel.pdf` (admin/admin123, IT Section) →
  `{ok:true, doc_id:3, action:UPLOAD}`; docs → 1 item; file inline → 200 PDF;
  delete → `{ok:true}`; docs tetap 1 hingga TTL 30 detik (parity), lalu 0.

## File yang berubah/ditambahkan (repo portal-kpi)

- `pom.xml` — `java.version` 17.
- `src/main/java/com/badaklng/kpi/service/KpiDocService.java` — injeksi
  `PlatformTransactionManager`.
- `README.md` — baru.
- `docs/KPI-PROJECT-STRUCTURE.md` — baru (analisis susunan folder).
- `src/test/java/com/badaklng/kpi/service/KpiAuthServiceTest.java` — baru.
- `src/test/java/com/badaklng/kpi/KpiPortalSmokeTest.java` — baru.
- `wget.log` — dihapus dari tracking (`git rm --cached`).

## Status git

Perubahan **belum di-commit** (menunggu keputusan). `git status` di
`D:\KOD ING\KPI\portal\portal-kpi`: `pom.xml`, `KpiDocService.java`,
`wget.log` (D), `README.md`, `docs/KPI-PROJECT-STRUCTURE.md`, kedua file tes.
