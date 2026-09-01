# KPI Portal — STAGE 3 · Kesiapan Produksi (Perencanaan)

> Status: **PLANNING** (belum dieksekusi). Baseline: master plan `KPI-PORTAL-PLAN.md`
> Step E (konfigurasi/env, sebagian), Step F (arsip, sebagian), §7 blocker №1–7, checklist §8.
> Lingkup: menyelesaikan semua prasyarat ops/deploy **tanpa deploy ke WebLogic** terlebih
> dahulu. Output stage ini berupa keputusan, env, DDL Oracle, dan dokumen operasional —
> bukan WAR yang berjalan di produksi.

---

## 1. Tujuan

Menutup semua Blocker & Pertanyaan Terbuka master plan (§7) yang bisa diputuskan di sisi
konfigurasi/dokumentasi, dan meletakkan konfigurasi produksi yang benar sehingga Stage 4
(deploy + verifikasi) berjalan sekali tanpa kejutan. Bagian deploy & verifikasi ada di
`KPI-STAGE4-PLAN.md`.

## 2. Prasyarat masuk stage

- [x] Stage 1 & 2 selesai: `ae15de8` + `26a6256` (lihat `KPI-STAGE1-EXECUTION-RESULTS.md`).
- [x] Dua bug Stage 2 tertutup (413 multipart via `KpiUploadSizeFilter`, seed PBKDF2 H2 hex).
- [ ] Akses ke mesin/target produksi: host WebLogic, host Oracle (`10.10.1.187` / prod
      DB yang semestinya), reverse-proxy config, dan kontak DBA/IT (untuk blocker yang
      butuh keputusan mereka).

## 3. Item kerja & detail eksekusi

### 3.1 Memutuskan blocker yang butuh konfirmasi (baris §7 №2/4/5/7)

Satu per satu, dengan keterangan status yang diharapkan (belum ada jawaban = tulis `⛔`):

- **№2 — Platform schema `app_*` di Oracle produksi.**
  Cek via DBA/koneksi baca: tabel `app_parameter`, `app_cat`, `app_user`, `app_menu`,
  `app_page` dll. Jika tidak ada → keputusan: sediakan DDL platform untuk BADAK_UTIL
  (sumber `platform/sql/01_ddl.sql` + `02_seed_data.sql`, user dev `admin/admin123`
  BCrypt hanya utk shell login; **public KPI tetap jalan meski platform gagal** —
  dokumentasikan sebagai perilaku fail-open yang disengaja). Wajib setuju dengan DBA
  sebelum di-apply.
- **№4 — Versi WebLogic & cara deploy WAR.** Tanya: versi (11g/12c/14c) untuk mengunci
  `<prefer-application-packages>`, nama managed server, apakah deploy via console / batch
  / Docker. Hasil dipakai Stage 4. `weblogic.xml` saat ini: context-root `/kpi` +
  prefer-application-packages (spring/hibernate/jackson/slf4j/logback/commons-logging/
  micrometer).
- **№5 — Reverse-proxy `/kpi/**`.** Konfirmasi bahwa `/kpi/**` saat ini diteruskan ke
  hybrid dihapus dan diarahkan ke WAR baru. Catat rule (host/path → backend) untuk dipakai
  di Stage 5 saat cutover.
- **№7 — BLOB licencing BASICFILE vs SECUREFILE.** Putuskan (default: BASICFILE, <4KB
  inline, tidak butuh lisensi advanced compression). Catat hasil di `docs/THIRD-PARTY-NOTES.md`.

### 3.2 Konfigurasi env & kredensial produksi (bl ocker №1/6)

- [ ] `KPI_DB_PASS` (dan pasangan env DB lain: `KPI_DB_HOST/PORT/SID/USER`) ditetapkan
      dan disimpan di tempat aman (bukan di repo). `application-prod.properties` memakai
      JNDI `jdbc/kpi`, jadi kredensial disuntik via WebLogic DataSource, bukan di WAR —
      verifikasi nama JNDI sesuai blocker №4.
- [ ] Rotasi password local `admin`/`presdir` (seed `admin123` — **WAJIB ganti sebelum
      go-live**, blocking question 5 di `sql/00_README.md`). Buat `tools/kpi_hashgen.py`
      (PBKDF2-HMAC-SHA256, `iters$salt_hex$hash_hex`, 16B salt / 32B hash) untuk
      menghasilkan hash baru tanpa dekode ulang; sandingkan nilai `PASSWORD_HASH` di
      `05_kpi_seed_acl.sql` produksi. Perlakukan sebagai task DBA (eksekusi SQL set).
- [ ] Validasi daftar env `kpi.*` dari master plan Step E agar lengkap: `KPI_ROOT`,
      `KPI_YEAR`, `KPI_UPLOAD_SUBDIR`, `KPI_MAX_PDF_BYTES`, `KPI_REQUIRE_VIEW_AUTH`,
      `KPI_LOG_VIEWS`, `KPI_DOCS_CACHE_TTL`, `KPI_MAX_CONCURRENT_UPLOAD`,
      `KPI_UPLOAD_SEM_TIMEOUT`, `KPI_AUDIT_LIST_MAX`, `KPI_LDAP_*`, `KPI_DB_*`. Tulis
      nilai produksi yang diinginkan di runbook (tidak wajib di repositori).

### 3.3 Penerapan DDL Oracle (master plan Step E, bagian `sql/`)

- [ ] Terapkan skrip ke produksi sesuai urutan `00_README.md` → `01..06`:
      `01_kpi_sequences.sql`, `02_kpi_tables.sql`, `03_kpi_constraints_indexes.sql`,
      `04_kpi_seed_target.sql`, `05_kpi_seed_acl.sql` (dengan hash baru §3.2),
      `06_kpi_grants.sql`. Gunakan sqlplus sebagai user schema (BADAK_UTIL / prod).
      `99_kpi_drop_all.sql` **hanya** untuk rollback eksplisit yang disetujui DBA.
- [ ] Verifikasi hasil: `SELECT count(*) FROM KPI_TARGET_T` (44 baris org × periode),
      `KPI_DOC_T` (0 dokumen — masih kosong sampai backfill Stage 4), `KPI_ACL_*`
      (22 akun, 95 grant), `KPI_AUDIT_LOG_T` kosong.
- [ ] Pastikan `kpi.root` di env produksi menunjuk ke direktori mirror statis
      `portal-kpi/kpi/2025/` yang berisi index.html + JS (sesuai `kpi-portal.js?v=3`,
      `kpi-upload.js?v=4`, `kpi-preview.js?v=3`) — sinkronkan konten local → prod.

### 3.4 Penyelesaian Step F (arsip & dokumentasi operasional)

- [ ] Salin dari `portal-hybrid-v3` ke `portal-kpi/docs/`: `KPI-RUNBOOK.md`,
      `KPI-ORACLE-AUDIT.md`, `CHANGELOG-KPI.md`.
- [ ] Buat `portal-kpi/docs/CHANGELOG-KPI-PORT.md` (port maintenance log).
- [ ] Pastikan `docs/THIRD-PARTY-NOTES.md` terisi (hasil №7).
- [ ] `kpi-portallama/README.md` penanda arsip read-only (sudah ada di workspace; verifikasi).

### 3.5 Rekap keputusan

Hasil §3.1 dicatat di `docs/KPI-STAGE3-DECISIONS.md` (baru) agar Stage 4/5 bisa
menyelesaikan tanpa menebak keputusan yang tertunda.

## 4. Kriteria penerimaan / verifikasi

- Semua blocker §7 telah berstatus **diputuskan** atau **disetujui asumsi** (track di
  `KPI-STAGE3-DECISIONS.md`).
- `KPI_DB_PASS` + password ACL produksi tidak muncul di git; hash PBKDF2 baru sudah
  di-apply (≈rolling `05_kpi_seed_acl.sql`).
- Skema `KPI_*` ter-verify: jumlah tabel 6, `SELECT 1 FROM DUAL` OK.
- `docs/` product lengkap (runbook, audit, changelog port).
- Tidak ada WAR baru yang di-deploy di stage ini (baru Stage 4).

## 5. Risiko & pendekatan

- **Blocker №2** (platform `app_*`) tidak menghalangi KPI (fail-open pada shell login);
  di-stage ini cukup keputusan + dokumentasi. Perilaku autentikasi KPI sendiri tidak
  tergantung platform (LDAP/ACL Oracle).
- DDL produksi = perubahan skema → semua skrip butuh persetujuan DBA tertulis sebelum
  dieksekusi; `99_drop` tidak dipakai tanpa izin.
- Rotasi password mengubah `app_user`/`KPI_ACL_USER_T` → harus sinkron dengan shell
  loginjika ada. Koordinasi dengan pemilik aplikasi lain yang memakai BADAK_UTIL.
- Throttle in-memory per-proses (baris §7 №8): dokumentasi di runbook — multi-instance
  WebLogic berarti throttle tidak shared (diterima, paritas hybrid).

## 6. Definition of done

- [ ] Semua keputusan blocker tercatat lengkap (nilai/versi/ke mana routing).
- [ ] Env produksi (JNDI, DB, LDAP, KPI_*) terdokumentasi dan diverifikasi nilainya.
- [ ] DDL KPI_* ter-apply + ter-verify 6 tabel / grant / seed ACL baru.
- [ ] Hash PBKDF2 non-dev sudah aktif; `admin123` tidak menjadi password produksi.
- [ ] docs operasional product terisi; milestone tercatat di master plan Step E/F → ✅.