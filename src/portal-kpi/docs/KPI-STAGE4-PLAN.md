# KPI Portal — STAGE 4 · Deployment Produksi & Verifikasi Parity (Perencanaan)

> Status: **PLANNING** (belum dieksekusi). Fase ini = master plan **Step G** bagian produksi:
> deploy WAR ke WebLogic, uji terhadap Oracle sungguhan, dan **bandingkan HTTP/JSON
> 1:1 dengan hybrid lama** yang masih berjalan. Prasyarat = Stage 3 selesai (keputusan
> env/WebLogic, DDL + seed ACL produksi, kredensial).

---

## 1. Tujuan

- WAR `kpi.war` berjalan di WebLogic context `/kpi` dengan Oracle produksi.
- Setiap `/api/kpi/*` mengembalikan JSON/status yang identik dengan `serve.py` hybrid
  (perbandingan side-by-side, bukan hanya asumsi).
- Data produksi lama ter-migrasi (backfill) ke `KPI_DOC_T`, diverifikasi.
- Siap untuk cutover (Stage 5): hybrid masih berfungsi untuk rollback.

## 2. Prasyarat

- [x] Stage 3: keputusan WebLogic (console/script, versi, server), DDL `KPI_*`+seed ACL,
      env JNDI/DB/LDAP/KPI_* valid, mirror statis ter-sinkron.
- [x] Hybrid `portal-hybrid-v3` masih jalan untuk perbandingan (port 8086 / nama rule lama).
- [ ] Akses: WebLogic admin, host produksi (untuk path `KPI_ROOT` & LDAP), terminal.

## 3. Item kerja & detail eksekusi

### 3.1 Build & deploy WAR

- [ ] Build produksi: `mvn -Pprod package -DskipTests` → `target/kpi.war`.
      (Profil `prod` memakai `application-prod.properties` = JNDI `jdbc/kpi`,
      `ddl-auto=none`, logging INFO.)
- [ ] Verifikasi isi WAR singkat: `lib/` berisi spring/hibernate/jackson dst,
      `WEB-INF/weblogic.xml` context-root `/kpi`, tidak ada kredensial.
- [ ] Deploy ke WebLogic sesuai metode di §7№4 (console upload / script `deploy.py` /
      WLST). Gunakan nama aplikasi `kpi`.
- [ ] Uji cepat setelah boot: header health endpoint 200, context path benar,
      `kpi.root` terbaca (log startup).

### 3.2 Regression E2E terhadap Oracle produksi

Ulangi paket verifikasi Stage 2 tetapi ke instance produksi:

- [ ] `GET /kpi/api/kpi/health` → `{db:{ok:true}, ldap:{ok:true,BOTH…}, docs:n}` —
      cek nilai `docs:n` = jumlah baris `STATUS='A'` aktual (harus sama dengan hybrid).
- [ ] `GET /kpi/api/kpi/docs?year=2025` → 200, `items[]` jumlah & isi sama hybrid,
      `generated_at` format sama.
- [ ] `GET /kpi/api/kpi/file?id=…&dl=1` → 200 PDF, `Content-Disposition` attachment,
      `Cache-Control: no-store`, audit `DOWNLOAD` tercatat.
- [ ] `POST upload` roundtrip: auth LDAP nyata (badge produksi) + ACL `target_name` valid
      → `{ok:true, doc_id, action}`; lalu `POST delete` → `{ok:true}`, slot kembali `A`.
- [ ] Abuse-path (parity): non-PDF → 400; file ~30.5MB → 413 `File melebihi 30 MB`;
      user tanpa grant → 403 `Akun ini tidak punya akses untuk bagian tersebut.`;
      password salah → 403 generik; throttle → 429.
- [ ] Administratif audit: `GET /kpi/api/kpi/audit` pakai session platform admin →
      `{ok:true, items[]}`; filter `from/to/user/target/result` bekerja, limit cap 500.

### 3.3 Perbandingan parity hybrid vs WAR (side-by-side)

Jalankan `docs/tools/compare_api.py` (baru, di tulis di stage ini) yang memanggil kedua
instance (hybrid `:8086`, WAR WebLogic) dengan request yang sama dan mengcompare
status + body (json-normalized, abaikan `generated_at`):

- [ ] `docs`, `file` (metadata-only), `targets`, `health`, `audit` (session admin),
      400/403/404/413/429/503 deny-messages — semua match.
- [ ] Jika ada mismatch → perbaiki di WAR (commit Stage-1/2 file terkait), ulang tunggu.
- [ ] Simpan laporan `docs/KPI-STAGE4-PARITY.log` (status per endpoint, diff jika ada).

### 3.4 Backfill data produksi (baru)

Update/tambah `tools/kpi_backfill.py` bila perlu, lalu jalankan **di host produksi**
(seperti keterbatasan di doc-nya: 141 PDF hanya ada di sana):

- [ ] `--check-paths` terhadap `KPI_ROOT` produksi → target/period yang bisa diisi.
- [ ] `--dry-run` → cek slot exist di `KPI_DOC_T`, tulis laporan ORPHAN; **tanpa tulis DB**.
- [ ] Setelah persetujuan DBA: `--commit` → migras `KPI_UPLOAD_SUBDIR` + anchor statis
      index.html ke `KPI_DOC_T` + history + audit `MIGRATE`. Verifikasi `docs` count
      bertambah sesuai jumlah file sukses; file yang gagal/ORPHAN tercatat di log.
- [ ] Periksa `KPI_DOC_HISTORY_T` untuk entry backfill; pastikan `STATUS='A'`.

### 3.5 Verifikasi kelistrikan lingkungan

- [ ] LDAP produksi benar-benar responsive dari host WAR (bukan stub): satu bind badge
      OK di log.
- [ ] `KPI_REQUIRE_VIEW_AUTH`/`KPI_LOG_VIEWS` sesuai pemutusan Stage 3 (default hybrid).
- [ ] Multi-concurrency upload: 2–4 request paralel (semaphore `KPI_MAX_CONCURRENT_UPLOAD`)
      → semua `{ok:true}`; 5+ berturut gagal timeout → 503 `Server sedang sibuk, coba lagi`.
- [ ] Aktuator health/info tidak membocorkan info sensitif di produksi (logging INFO).

## 4. Kriteria penerimaan (parity)

Checklist master plan §8 (baris 1–3) yang menjadi trigger cutover:

- [ ] Semua `/api/kpi/*` identik JSON/status hybrid (log parity hijau).
- [ ] Frontend `/kpi/2025/` render, upload/download/delete jalan dengan kredensial
      LDAP/ACL produksi.
- [ ] Backfill selesai; `KPI_DOC_T` berisi data aktual + audit `MIGRATE`.
- [ ] Tidak ada dependency pada `portal-hybrid-v3` di runtime (cek log startup).

## 5. Risiko & pendekatan

- **Mismatch parity** → selalu debat di sisi WAR (fix + re-deploy), bukan ganti hybrid
  behaviour; hybrid = orakel.
- **Backfill ID**: `KPI_DOC_T` pakai SEQ; run `--commit` sekali, jangan dijalankan ulang
  di slot yang sama (guard: slot exist → skip). Rollback via `99_kpi_drop_all.sql` tidak
  digunakan tanpa izin DBA.
- **LDAP dari host produksi** mungkin berbeda dari laptop dev (network/proxy) — jadikan
  verifikasi eksplisit di §3.5.
- **Throttle lokal** berarti percobaan test berulang bisa kena 429 — jeda & catat di log
  parity; jangan "fix" dengan menambah window produksi.

## 6. Definition of done

- [ ] WAR ter-deploy & health 200 di Oracle produksi.
- [ ] Log parity layer-1 (endpoint umum) + layer-2 (deny/error) hijau; laporan di docs/.
- [ ] Regresi E2E produksi lolos penuh (normal + abuse-path).
- [ ] Backfill `--commit` sukses + audit trail terekam; `docs` count sesuai.
- [ ] Rollback plan terdokumentasi (re-point proxy ke hybrid, kosongkan WB) — siap Stage 5.
- [ ] Master plan Step G → ✅; §8 baris 1–3 checklist tercentang.