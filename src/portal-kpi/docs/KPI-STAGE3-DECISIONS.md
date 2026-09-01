# KPI Portal — STAGE 3 · Rekap Keputusan & Blocker (Decisions Log)

> Dokumen ini adalah **living log** hasil Stage 3 (§3.5 di `KPI-STAGE3-PLAN.md`).
> Tiap keputusan/blocker dari master plan §7 dicatat dengan status terkini
> (DIPUTUSKAN / MENUNGGU KONFIRMASI / DITOLAK). Update file ini ketika
> DBA/IT/legal memberi jawaban; jangan biarkan status `⛔` menumpuk ke Stage 4.

Format status: ✅ = diputuskan & siap dieksekusi; 🔶 = keputusan sebagian / menunggu;
⛔ = menunggu jawaban pihak eksternal (DBA/IT/legal); 🚫 = ditolak/tidak berlaku.

---

## 1. Konfigurasi env & kredensial (master plan §7 №1/6)

| No | Item | Status | Keputusan / Catatan |
|---|---|---|---|
| 1 | `KPI_DB_PASS` tidak punya default → fail-loud | 🔶 | Konsisten dengan kpi_db.py. WAR memakai JNDI `jdbc/kpi` (`application-prod.properties`) jadi kredensial disuntik di WebLogic DataSource, bukan di WAR. Nilai produksi dipegang DBA. |
| 6 | Rotasi password `admin`/`presdir` (seed `admin123`) | 🔶 | Wajib sebelum go-live. Tool tersedia: `tools/kpi_hashgen.py generate` (PBKDF2-HMAC-SHA256 200k, format `iters$salt_hex$hash_hex`). Prosedur: `UPDATE KPI_ACL_USER_T SET PASSWORD_HASH='<hash>', UPDATED_BY='<you>', UPDATED_DATE=SYSDATE WHERE USERNAME='admin'` (dan `presdir`). |

**Verifikasi Stage 3 yang sudah dilakukan (paritas format hash):**
- `tools/kpi_hashgen.py --self-test` → 4/4 PASS (format sama dengan `serve.py._hash_password`, `serve.py:85-88`; hex bukan base64).
- Hash seed `05_kpi_seed_acl.sql` diverifikasi **sama dengan** `admin123`:
  - `admin` → `200000$bed642…$f01648…` ✅
  - `presdir` → `200000$f308ac…$77061a…` ✅
- Hash seed H2 `kpi-h2-schema.sql` (hex, bukan base64 lama) juga valid `admin123`.

> Catatan: base64 legacy `200000$MkOqEOPgHBAW/WCmcFSDDQ==$…` **bukan** format yang
> diterima Java (`KpiAuthService.verifyPasswordHash`) → sudah dikonversi ke hex di
> seed H2 Stage 2.

## 2. Platform schema `app_*` di Oracle produksi (master plan §7 №2)

| Status | Keputusan |
|---|---|
| ⛔ **MENUNGGU DBA** | Perlu konfirmasi apakah tabel platform (`app_parameter`, `app_cat`, `app_user`, `app_menu`, `app_page`, dll.) ada di schema target produksi. Dampak: shell login platform & actuator `SYSADM`; **public KPI tidak terpengaruh** (fail-open). |

- Asumsi kerja sementara: aplikasi hanya dipakai untuk endpoint KPI, jadi blocker ini
  tidak menghalangi Stage 4. Saat Stage 4 dijalankan, verifikasi terlebih dahulu:
  `SELECT count(*) FROM app_parameter;` (0 → perlu seed platform, atau skip shell login).

## 3. WebLogic & deploy WAR (master plan §7 №4)

| Status | Keputusan |
|---|---|
| ⛔ **MENUNGGU INFO** | Versi WebLogic (11g/12c/14c), nama managed server, cara deploy (console / WLST / batch). Ini menentukan kebenaran `weblogic.xml` (context-root `/kpi` + prefer-application-packages sudah ada) dan JNDI `jdbc/kpi`. |

- Sudah siap: `src/main/webapp/WEB-INF/weblogic.xml` → context-root `/kpi`,
  prefer-application-packages (spring/hibernate/jackson/slf4j/logback/commons-logging/micrometer).
- Langkah deploy akan mengikuti jawaban IT (Stage 4).

## 4. Reverse-proxy routing `/kpi/**` (master plan §7 №5)

| Status | Keputusan |
|---|---|
| ⛔ **MENUNGGU INFO** | Rule saat ini di `portal.badaklng.home` meneruskan `/kpi/…` ke hybrid. Saat cutover (Stage 5), `/kpi/**` harus diarahkan ke WAR baru. Rule lama disalin untuk rollback. |

- Asumsi: `/kpi/2025/**` tetap di-serve oleh WAR baru (resource handler `file:${kpi.root}/`),
  `KPI_API_BASE` sudah dipatch (context-aware).

## 5. BLOB licencing BASICFILE vs SECUREFILE (master plan §7 №7)

| Status | Keputusan |
|---|---|
| ✅ **DIPUTUSKAN** | Pakai **BASICFILE** (default Oracle) untuk `KPI_DOC_T.DOC_FILE`. Tidak memerlukan lisensi tambahan (advanced compression / SecureFiles). Detail di `THIRD-PARTY-NOTES.md`. |

- Alasan: volume KPI kecil (141 PDF, rata-rata <1–2 MB), sekaligus menghindari
  keputusan lisensi yang bisa menahan go-live. Penggantian ke SECUREFILE adalah
  ALTER TABLE sederhana jika di masa depan volume membesar.

## 6. Admin UI `kpi-admin.html` (master plan §7 №3)

| Status | Keputusan |
|---|---|
| 🔶 **SEBAGIAN** | Endpoint `/api/kpi/audit` sudah ada (admin-only, session platform). Frontend `kpi-preview.js` hanya menampilkan data publik (docs), **tidak** ada UI untuk audit. |

- Keputusan sementara: TIDAK membuat `kpi-admin.html` pada stage ini (scope minim),
  audit tetap bisa diakses API untuk integrasi/ops. Bila user butuh UI, tambahkan
  sebagai task terpisah (bukan blocker cutover).
- Alternatif yang bisa dipilih di Stage 3: membuat halaman admin sederhana berbasis
  session platform (Thymeleaf) — diputuskan menunggu umpan balik user.

## 7. Throttle & multi-instance (master plan §7 №8/9/10)

| Status | Keputusan |
|---|---|
| ✅ **DITERIMA** | Throttle in-memory per-proses → pada WebLogic multi-instance throttle tidak shared. Sama dengan perilaku hybrid (per-proses). Dokumentasikan di runbook. |
| ✅ **DITERIMA** | Cache docs 30 detik in-process per instance → data stale sementara; sama dgn hybrid. Non-issue. |
| ✅ **DIPUTUSKAN** | `KPI_PERIODS` 2026 (6 label) vs 2025 (6 label) → dipilih via `kpi.year`. Default 2025. |

## 8. Ringkasan untuk Stage 4

Yang harus sudah beres sebelum deploy:
1. Jawaban DBA №2 (platform schema) & №4 (WebLogic) — atau asumsi eksplisit di runbook.
2. `KPI_DB_PASS` diset di WebLogic DataSource `jdbc/kpi`.
3. Rotasi password admin/presdir (hash dari `kpi_hashgen.py`).
4. Keputusan admin UI (default: skip).

> Update log ini setiap kali ada jawaban; kolom "Status" jadi pintu masuk Stage 4/5.
