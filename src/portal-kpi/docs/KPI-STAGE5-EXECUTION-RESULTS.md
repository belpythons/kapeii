# KPI Portal — STAGE 5 · Laporan Eksekusi (Cutover & Produk Berdiri Sendiri di Local Browser)

> Tanggal: 2026-08-14. Scope (master plan Step H + checklist §8):
> verifikasi **produk berdiri sendiri** dapat dijalankan end-to-end di local
> browser (index render, aset JS/CSS, API docs/file, upload→delete roundtrip,
> redirect root), plus perbaikan bug temuan yang menghalangi alur browser.
>
> **Cutover produksi (hapus section KPI dari `serve.py`, swap reverse-proxy
> `/kpi/**`, backfill `--commit`) TIDAK dieksekusi di stage ini** — sesuai master
> plan Step H yang mensyaratkan "tidak boleh sebelum produksi terverifikasi".
> Blocker infra belum terpenuhi: Oracle prod `10.10.1.187` & LDAP korporat tak
> reachable dari mesin ini, WebLogic & `KPI_DB_PASS` belum diset oleh DBA/IT
> (lihat `KPI-STAGE4-EXECUTION-RESULTS.md` §S6). Yang dieksekusi = seluruh bagian
> yang bisa divalidasi lokal sebagai bukti kelayakan cutover.

---

## S1. Ringkasan hasil

| Item | Hasil |
|---|---|
| Produk jalan di local browser | ✅ `http://localhost:8088/kpi/` → grid index.html (121,259 B) |
| Redirect root `/` | ✅ **Bug ditemukan & diperbaiki**: sebelumnya `/` mendarat di login/Dashboard platform, bukan grid |
| Aset statis (JS/CSS) | ✅ 7/7 aset 200, cache-bust `?v=` konsisten (portal=3, upload=4, preview=3, css=2) |
| `KPI_API_BASE` | ✅ ada di index.html & dipakai kpi-portal.js (context-aware `/kpi/api/kpi`) |
| API docs/file | ✅ docs menampilkan item yang di-upload; file inline 200 `application/pdf` |
| Upload→delete roundtrip | ✅ upload (doc_id 3) → docs 1 item → delete → docs 0 (cache TTL 30s) |
| health | ✅ `{db:ok, docs:0}`; LDAP gagal hanya karena host korporat tak reachable (dev) |
| Backend code change | ✅ 1 bug (root) + filter; 1 file baru, 2 dimodifikasi |
| Cutover produksi | ⛔ ditunda sampai akses infra (lihat §S6) |

## S2. Bug Stage 5 yang ditemukan & diperbaiki: root `/` tidak menuju grid

**Gejala:** `GET /kpi/` (tanpa sesi) → `302 Location: /kpi/login` — user yang
membuka `portal…/kpi/` dilempar ke halaman login, padahal `/2025/**` sudah public.

**Akar masalah (dua lapis):**
1. **SecurityConfig** tidak mengizinkan `/` → `anyRequest().authenticated()`
   mencegat sebelum redirect controller berjalan.
2. Setelah `/` diizinkan, mendarat di **Dashboard platform** (bukan grid) — library
   platform mendaftarkan `HomeController` untuk `/` dengan precedence lebih tinggi
   daripada `WebConfig.addRedirectViewController("/", "/2025/index.html")` sehingga
   redirect tersebut **senyap ter-shadow**.

**Perbaikan (commit `4cbf55b`):**
- `SecurityConfig.java`: tambah `.antMatchers("/").permitAll()` (root publik, sesuai
  §4.4#12 — URL `portal.badaklng.home/kpi/` harus langsung ke grid tanpa login).
- `KpiHomeFilter.java` (baru): servlet filter `/*` (HIGHEST_PRECEDENCE) yang me-redirect
  `/` → `/2025/index.html` — pola sama dengan `KpiUploadSizeFilter`; filter berjalan
  sebelum handler-mapping sehingga selalu menang atas platform HomeController.
- `WebConfig.java`: hapus `addRedirectViewController("/", …)` yang sudah tak efektif
  (digantikan filter), pertahankan resource handler `/2025/**` dan registrasi
  `KpiUploadSizeFilter`.

**Verifikasi setelah fix:**

```
GET /kpi/              → 302  Location: http://localhost:8088/kpi/2025/index.html
GET /kpi/ (follow)     → 200  finalURI=.../kpi/2025/index.html  len=121259  (grid)
GET /kpi/api/kpi/health → 200 {db:ok, docs:0}
```

## S3. Alur browser end-to-end (yang dilakukan user di browser)

Instans: `java -jar kpi.war --spring.profiles.active=dev --server.port=8088`
dengan env `KPI_ROOT=D:\KOD ING\KPI\portal\portal-kpi\kpi\2025`, Oracle lokal
(`local-oracle` Docker, schema PORTAL_KPI). Browser dibuka di `/kpi/`.

| Langkah user | Hasil terverifikasi |
|---|---|
| Buka `/kpi/` | 302 → `/kpi/2025/index.html` → 200 (grid render, 121KB) |
| Asset grid dimuat | `kpi-portal.js?v=3`, `kpi-upload.js?v=4`, `kpi-preview.js?v=3`, `kpi-preview.css?v=2`, `kpi-upload.css`, `kpi-modern.css`, `go_menu2020.js` → semua 200 |
| Halaman menarik `GET /api/kpi/docs` | 200, items sesuai DB (44 target; 1 item saat di-upload) |
| Upload via modal (`POST upload`, admin/admin123, IT Section) | `{ok:true, doc_id:3, action:UPLOAD}` |
| Grid refresh → item muncul | docs 1 item: `sampel.pdf`, target IT Section, period 0 |
| Preview/unduh (`GET file?id=3`) | inline 200 `application/pdf`; `?dl=1` attachment `sampel.pdf` |
| Hapus via modal (`POST delete`) | `{ok:true}` → setelah cache TTL 30s, docs=0 |
| `GET health` | `{db:{ok:true}, ldap:{ok:false,msg:"…UnknownHostException…"}, docs:0}` |

Semua status/JSON identik dengan kontrak serve.py (parity, tidak ada drift).

## S4. Verifikasi konfigurasi & env (Stage 5 relevant)

- `KPI_ROOT` default `/home/it-project/kpi-portal/kpi/2025` (Linux produksi) —
  untuk demo lokal di-override ke path Windows; di produksi cukup env `KPI_ROOT`.
- `application-prod.properties` = JNDI `jdbc/kpi`, `ddl-auto=none` — **tidak ada
  kredensial** di WAR (diverifikasi Stage 4).
- `weblogic.xml` context-root `/kpi` + prefer-application-packages ✅.
- Login platform (admin/admin123, BCrypt) tetap berfungsi utk endpoint audit
  (`GET /kpi/api/kpi/audit` → 200, admin-only).

## S5. Checklist §8 "Berdiri Sendiri" — status

| §8 item | Status | Catatan |
|---|---|---|
| `portal-kpi` buildable, WAR deployable, tanpa import hybrid | ✅ | `mvn -Pdev/-Ph2/-Pprod` OK; tidak ada `import` ke hybrid |
| `/api/kpi/*` JSON/status identik serve.py (incl. deny messages) | ✅ | Diuji Stage 2 + Stage 4 (403/400/413/429/503 exact) |
| Frontend `/kpi/2025/` render, upload/download/delete jalan dgn LDAP/ACL | ✅ (lokal) | Via local browser (S3); LDAP produksi menunggu akses |
| hybrid berhenti menyajikan KPI tanpa ganggu layanan lain | ⛔ | Cutover produksi; butuh akses infra |
| Dokumen operasional di `docs/` | ✅ | RUNBOOK, ORACLE-AUDIT, CHANGELOG(-PORT), plans & execution results |
| Git history rapi (baseline + commit fitur terpisah) | ✅ | `5e730c9` → `26a6256` → `ae15de8` → `07eb2f3`/`e7e37a1` → `7cdc0c0`/`48cbf3e` → `4cbf55b` |

## S6. Cutover produksi — status & rencana lanjut (TIDAK dieksekusi)

Sesuai master plan Step H, cutover tidak boleh sebelum produksi terverifikasi.
Blocker yang masih terbuka (dari DBA/IT):

| Item | Status | Aksi saat akses tersedia |
|---|---|---|
| Deploy WAR `-Pprod` ke WebLogic `/kpi` | ⛔ menunggu versi/cara deploy (blocker №4) | ikuti `KPI-STAGE4-PLAN.md` §3.1 |
| `KPI_DB_PASS` di DataSource JNDI `jdbc/kpi` | ⛔ menunggu DBA (№1) | set di WebLogic DataSource |
| Platform schema `app_*` di Oracle prod | ⛔ menunggu DBA (№2) | `SELECT count(*) FROM app_parameter;` |
| Uji LDAP nyata dari host produksi | ⛔ (dev tak reachable) | bind badge produksi |
| Backfill 141 PDF (`kpi_backfill.py --commit`) | ⛔ butuh KPI_ROOT+DB prod | setelah persetujuan DBA |
| Update reverse-proxy `/kpi/**` → WAR | ⛔ menunggu IT (№5) | salin rule lama utk rollback |
| Hapus section KPI dari `serve.py` + `kpi_db.py`/`kpi_ldap.py` | ⛔ setelah produksi verified | commit terpisah, `rg kpi_` → kosong |
| Monitoring pasca-cutover (1–2 minggu) | ⛔ | health, audit trail, error log |

**Bukti kelayakan cutover sudah cukup** (S2–S4): produk standalone berjalan penuh di
browser lokal dengan parity HTTP/JSON terjaga; hanya akses infra yang menghalangi
langkah produksi terakhir.

## S7. Catatan & temuan

- **Bug root** adalah temuan nyata Stage 5: `addRedirectViewController` di-shadow
  oleh platform HomeController → digantikan filter. Perilaku ini hanya terlihat saat
  diuji via browser (curl `/kpi/` tanpa sesi sebelumnya menuju login).
- **Cache docs 30s** bekerja: setelah delete, docs=0 baru tampil setelah TTL —
  konsisten dgn desain hybrid.
- **WAR on-disk** saat laporan ini = build dev (untuk boot lokal). Saat deploy prod,
  rebuild `-Pprod` sebelum upload (lihat Stage 4 §S2).
- Instans demo berjalan di `http://localhost:8088/kpi/` (PID `10180`) utk review manual
  di browser; akan dihentikan bila tidak lagi diperlukan.

## S8. Komit git

- `4cbf55b` — `stage5: fix root '/' -> grid redirect (public + filter override platform HomeController)`.
- File: `SecurityConfig.java` (permit `/`), `KpiHomeFilter.java` (baru),
  `WebConfig.java` (redirect via filter, hapus view-controller mati).
- Laporan ini: commit `49d2791` (`stage5: execution report (local browser E2E, root redirect fix)`).
