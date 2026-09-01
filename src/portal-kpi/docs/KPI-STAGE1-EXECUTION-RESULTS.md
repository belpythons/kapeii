# KPI Portal — STAGE 1: Laporan Eksekusi

> Tanggal: 2026-08-14
> Proyek: Port 1:1 dari backend Python (`serve.py` + `kpi_db.py` + `kpi_ldap.py`)
> ke Spring Boot standalone `com.badaklng.kpi` (artifactId `kpi-portal`, context-root `/kpi`),
> berbasis template `engineering-base` + `com.badaklng:platform:1.2.1`.
> Rencana induk: `KPI-PORTAL-PLAN.md`; dokumen kerja Stage 1: `kpi-portal-stage1.md`.
> Baseline commit (pre-Stage-1): `5e730c9`.

---

## 1. Ringkasan

Stage 1 selesai: aplikasi berjalan mandiri sebagai `kpi.war`, terhubung ke Oracle
lokal Docker (`localhost:1521/FREEPDB1`, user `PORTAL_KPI`), skema `KPI_*` + platform
terinisialisasi, seluruh perbaikan kode (plan A.3 #1–#6) + 2 temuan tambahan hasil
E2E live diterapkan, dan perilaku terhadap Python terverifikasi 1:1 lewat uji HTTP
langsung. Commit: `26a6256`.

- Build: `mvn -Pdev package -DskipTests` → `target\kpi.war`
- Jalankan: `java -jar target\kpi.war --spring.profiles.active=dev --server.port=8088`
- Maven: `C:\Program Files\apache-maven\apache-maven-3.9.16`
- Boot terakhir: `Started KpiApplication` (±25–27 dtk), PID `2344`, port `8088`.

## 2. Konfigurasi (`src/main/resources/application-dev.properties`)

| Kunci | Nilai |
|---|---|
| URL JDBC | `jdbc:oracle:thin:@//${KPI_DB_HOST:${BI_DB_HOST:localhost}}:${KPI_DB_PORT:${BI_DB_PORT:1521}}/${KPI_DB_SID:${BI_DB_SID:FREEPDB1}}` |
| User / Pass | `${KPI_DB_USER:PORTAL_KPI}` / `${KPI_DB_PASS:password}` |
| `kpi.root` | `${KPI_ROOT:${user.dir}/kpi/2025}` (dev → mirror lokal repo) |
| `ddl-auto` | `none` (Hikari/JPA/Quartz sudah akses Oracle dengan benar) |

Halaman depan disajikan dari `file:${kpi.root}` (`/2025/**`) + redirect `/ → /2025/index.html`.

## 3. Artefak yang disalin dari `portal-hybrid-v3`

- `sql/` — `00_README.md`, `01_kpi_sequences.sql` .. `06_kpi_grants.sql`, `99_kpi_drop_all.sql`
- `docs/` — `KPI-RUNBOOK.md`, `KPI-ORACLE-AUDIT.md`, `CHANGELOG-KPI.md`
- `tools/kpi_backfill.py`
- Frontend mirror `kpi/2025/` (+ `kpi-portal.js`, `kpi-preview.js`, `kpi-preview.css` dengan
  `KPI_API_BASE` terpasang di `index.html:264` dan di ketiga JS).

## 4. Inisialisasi skema Oracle lokal

Urutan eksekusi via sqlplus di container `local-oracle` (sqlplus
`/opt/oracle/product/26ai/dbhomeFree/bin/sqlplus`):

1. `platform/sql/01_ddl.sql` — drop+create `app_*` (re-runnable).
2. `src/main/resources/db/seed-data.sql` — seed platform "KPI Portal"
   (`admin`/`admin123` BCrypt); fix `ALTER SEQUENCE ... RESTART START WITH` diterapkan.
3. `sql/01_kpi_sequences.sql` .. `05_kpi_seed_acl.sql` (SQL non-ASCII pakai `-e NLS_LANG=.AL32UTF8`).

Validasi setelah init:

| Objek | Jumlah |
|---|---|
| `KPI_TARGET_T` | 44 |
| `KPI_ACL_USER_T` | 22 |
| `KPI_ACL_TARGET_T` | 95 |
| `APP_USER` | 2 |
| `APP_PARAMETER` | 6 |

`admin` (ACL) ber-`AUTH_MODE='BOTH'`, `IS_ADMIN='Y'`,
`PASSWORD_HASH=200000$<salt_hex>$<hash_hex>` (format **hex**, bukan Base64).

## 5. Perbaikan kode

### 5.1 Perbaikan plan A.3 #1–#6

| # | Lokasi | Perbaikan |
|---|---|---|
| 1 | `KpiDao.listAudit` | Susun `List<String> where` + join `WHERE`/`AND` benar (boolean `hasWhere`); `lim = max(1, min(limit, auditListMax))`. |
| 2 | `SecurityConfig` + `KpiController.audit` | `/api/kpi/audit` di-`permitAll()`; cek admin `isKpiAdmin()` (authority `ROLE_ADMIN`/`ROLE_SYSADM` ATAU `aclGetUser(...).isAdmin=='Y'`), selain itu 401 `{ok:false,error:"Tidak terautentikasi"}`. |
| 3 | `KpiController.file` | Hormati `kpi.require-view-auth`: flag=1 & tanpa sesi → 401 JSON. |
| 4 | `KpiDocService` | REPLACE: tulis `PERIOD_LABEL` **baru** ke history sebelum `insertHistory`. |
| 5 | `KpiController.upload` | Part `username`/`password`/`target_name` → `required=false` + `.trim()` (hilang = deny EMPTY → 403, bukan 400). |
| 6 | lintas-file | (a) `GEN_AT` → `yyyy-MM-dd'T'HH:mm:ssZ`; (b) `iso()` microsecond hanya saat non-nol; (c) hapus `cache.invalidate()` (Python TTL-only); (d) `clientIp` fallback `X-Real-IP`; (e) throttle key `""` utk kredensial kosong; (f) URL LDAP invalid → `UNREACHABLE`. |

### 5.2 Temuan tambahan dari E2E live

| # | Lokasi | Temuan → Fix |
|---|---|---|
| 7 | `KpiDao.slotForUpdate` / `docForDelete` | SELECT kurang kolom (`KPI_YEAR`, `PERIOD_INDEX`; `DOC_ID`) → NPE di `insertHistory` saat delete. → kedua SELECT diisi semua kolom yang dibutuhkan. |
| 8 | `KpiDao.auditRowMapper` | Oracle NUMBER keluar sebagai `BigDecimal`; cast `(Long)/(Integer)` → `ClassCastException` → `listAudit` selalu `[]`. → konversi via `Number` + null-safe (`instanceof Number`). |

### 5.3 Akar masalah PBKDF2 login gagal

Java mula-mula mendekode hash/salt dengan `Base64` padahal format Python
`iters$salt_HEX$hash_HEX`; diperbaiki ke `HexFormat.of().parseHex(...)` di
`KpiAuthService.verifyPasswordHash`. Login `admin`/`admin123` (LOCAL_FALLBACK) kini berhasil.

## 6. Hasil verifikasi E2E (HTTP langsung, port 8088)

### 6.1 Upload / Replace / Delete

| Uji | Hasil |
|---|---|
| Upload creds valid (multipart) | `200` `{"ok":true}` + audit `UPLOAD`/OK |
| Upload berulang slot sama (REPLACE) | `200` OK, `doc_id` **stabil**, history `REPLACE` |
| Upload tanpa creds | `403` `{"ok":false,"message":"Username atau password salah"}` |
| Target tidak dikenal | `400` `{"ok":false,"message":"Target tidak dikenal"}` |
| Tanpa `pdf_file` | `400` `{"ok":false,"message":"File PDF wajib diunggah"}` |
| Delete valid | `200` `{"ok":true}` |
| Re-delete (sudah `D`) | `200` `{"ok":false}` (no-op, paritas Python) |
| Delete doc tidak ada | `404` `{"ok":false,"message":"Dokumen tidak ditemukan"}` |
| Delete tanpa creds | `403` |

### 6.2 Baca

| Uji | Hasil |
|---|---|
| `GET /api/kpi/docs?year=2025` | `200`; status dokumen sesuai DB; `generated_at` valid ISO `2026-08-14T...` |
| `GET /api/kpi/file?id=...` | `200` inline/download, `Content-Disposition` & byte PDF benar |
| `GET /api/kpi/file?id=9999` | `404` |
| `GET /api/kpi/audit` tanpa sesi | `401` `{"ok":false,"error":"Tidak terautentikasi"}` |
| `GET /api/kpi/audit` + sesi login platform (`admin`/`admin123`) | `200` `ok:true`, **14 item** (urutan DESC) |
| `GET /api/kpi/audit?user=admin&result=OK&limit=3` | `200`, tepat 3 item admin/OK (filter AND + limit) |
| `GET /api/kpi/health` | `db.ok=true`; `ldap.ok=false` (`UnknownHostException: rldapbtg.badaklng.com`) — **diharapkan** |

### 6.3 Mirror statis

| Uji | Hasil |
|---|---|
| `GET /kpi/2025/index.html` | `200` (121 KB, `KPI_API_BASE` terpasang) |
| `GET /kpi/2025/kpi-portal.js` / `kpi-upload.js` / `kpi-preview.js` | `200` |

## 7. Audit trail & history (DB)

- `KPI_AUDIT_LOG_T`: berisi baris `OK`/`DENIED`/`ERROR` (termasuk `MESSAGE` stack trace);
  query langsung mengonfirmasi `UPLOAD`, `REPLACE`, `DOWNLOAD`, `DELETE`, dan `DENIED` dengan
  `DENY_REASON`/`ACTOR_IP` terisi.
- `KPI_DOC_HISTORY_T` (setelah E2E):
  - `doc 1` (CORPORATE SECRETARY): `REPLACE`(U) → `DELETE`(D), `PERIOD_LABEL` = label baru.
  - `doc 2` (PRESIDENT DIRECTOR & CEO): `DELETE`(D), `PERIOD_LABEL` benar.
- `KPI_DOC_T`: kedua doc ber-`STATUS='D'` (soft-delete; `DOC_ID` tetap hidup).

## 8. Catatan & keterbatasan

- `/actuator/health` = `503/DOWN` hanya karena probe LDAP (host kantor tidak bisa diresolve
  dari lokal); `/api/kpi/health` dan fungsionalitas tidak terpengaruh.
- Selama upload, `@ControllerAdvice` platform ikut memicu query `app_menu`/`app_user`
  (noise log, tidak berbahaya).
- `kpi/require-view-auth` tetap `0` (paritas default eksposur anonim Python).

## 9. Commit git

Repo: `portal-kpi` (root `.git`).

```
26a6256  stage1: standalone kpi-portal with Oracle parity (Python 1:1)
5e730c9  chore: baseline snapshot before KPI LDAP/Oracle audit-trail work
```

Isi commit: `src/`, `pom.xml`, `sql/`, `docs/`, `tools/`, mirror `kpi/2025/`, `.gitignore`.
`kpi-portallama/` (dump data lama) ditambahkan ke `.gitignore` dan tidak ikut commit.

## 10. Reproduksi

```powershell
# 1. Build
mvn -Pdev package -DskipTests

# 2. Boot (wajib matikan proses kpi.war lama dulu, kalau tidak target\kpi.war terkunci)
java -jar target\kpi.war --spring.profiles.active=dev --server.port=8088

# 3. Smoke test
#    GET  /kpi/api/kpi/health
#    POST /kpi/api/kpi/upload  (multipart: username, password, target_name, period_index, pdf_file)
#    GET  /kpi/api/kpi/audit   (butuh sesi login platform admin/admin123)
#    GET  /kpi/2025/index.html (mirror statis)
```

Inisialisasi ulang DB lokal: lihat `sql/00_README.md` (urutan `01`→`05`, `06` opsional,
`99` rollback) — sama seperti yang dieksekusi di §4.

---

# STAGE 2 — Laporan Eksekusi (Verifikasi & Hardening)

> Tanggal: 2026-08-14. Scope dikonfirmasi user: verifikasi & hardening lengkap —
> frontend cache-bust, E2E deny-path penuh, filter audit, cek profil H2, parity JSON,
> dan investigasi noise log. Hasil ditambahkan di dokumen yang sama.
> Commit: `26a6256..` — lihat `git log` untuk hash Stage 2 (commit yang berisi file ini).
> Boot final: PID `10272`, port `8088`.

## S1. Ringkasan

Stage 2 menemukan dan memperbaiki **2 bug nyata** (413 multipart → 500, seed PBKDF2 H2
Base64 → gagal login) serta melengkapi bukti perilaku 1:1 lewat rangkaian uji jalur gagal
yang belum tercakup Stage 1. Profil H2 diverifikasi tetap build & boot setelah perbaikan
Stage 1. Parity JSON dibuktikan key-per-key terhadap `kpi_db.py`.

## S2. Frontend cache-bust

`kpi/2025/index.html` naikkan `?v=` agar klien mengambil versi terbaru:

| Asset | Sebelum | Sesudah |
|---|---|---|
| `kpi-upload.js` | `v=3` | `v=4` |
| `kpi-preview.js` | `v=2` | `v=3` |
| `kpi-portal.js` | `v=2` | `v=3` |
| `kpi-preview.css` | `v=1` | `v=2` |

Terverifikasi: `GET /kpi/2025/index.html` memuat nilai baru; `kpi-portal.js` 200 (dengan `KPI_API_BASE`).

## S3. E2E deny-path lengkap (Oracle dev, port 8088)

| # | Uji | Hasil (parity) |
|---|---|---|
| 1 | Upload file non-PDF (auth benar) | `400` `{"ok":false,"message":"File harus berupa PDF"}` |
| 2a | PDF 30,5 MB (30 MB < size ≤ 31 MB) | `413` `{"ok":false,"message":"File melebihi 30 MB"}` (post-read, serve.py L1278) |
| 2b | PDF 31,5 MB (Content-Length > 31 MB) | `413` `{"ok":false,"message":"Ukuran file tidak valid (maks 30 MB)"}` (pre-check, serve.py L1229) |
| 3 | ACL deny — `presdir` (grant hanya PD & CEO) upload ke `IT Section` | `403` `{"ok":false,"message":"Akun ini tidak punya akses untuk bagian tersebut."}` |
| 4 | Username format invalid (`admin bad!`) | `403` `Username atau password salah` (no user-enumeration) |
| 5 | Kredensial kosong | `403` generik |
| 5b | Username tidak dikenal | `403` generik (tidak membocorkan eksistensi user) |
| 6 | Throttle — password salah berulang | attempt ke-8 → `429` `Terlalu banyak percobaan, coba lagi nanti` (lihat catatan S7) |
| 7 | Bad JSON `POST /delete` | `400` `{"ok":false,"message":"Format tidak valid"}` |

### Filter audit (sesi platform `admin`/`admin123`)

| Uji | Hasil |
|---|---|
| `audit?from=2026-08-13&to=2026-08-31` | `200`, 19 item |
| `audit?result=DENIED` | `200`, 8 item — `deny_reason` terisi benar (`UNKNOWN_USER`, `EMPTY_CREDENTIALS`, `BAD_USERNAME_FORMAT`, `NO_ACL`) |
| `audit?limit=1` | `200`, tepat 1 item |
| `audit?limit=9999` | `200` (dibatasi `max(1,min(limit,500))`) |
| `audit?target=IT Section` | `200`, 2 item |

## S4. Bug yang ditemukan & diperbaiki

### S4.1 Bug A — upload multipart > 31 MB mengembalikan 500, bukan 413

**Gejala:** `big31.pdf` (31,5 MB) → `500 {"status":500,"error":"Internal Server Error"}`;
file 30,5 MB sudah benar `413 "File melebihi 30 MB"`.

**Akar masalah (3 lapis):**
1. Spring mem-parsing body multipart di `DispatcherServlet.checkMultipart` **sebelum**
   handler-mapping, sehingga `handler == null`. Pada kondisi itu, `@ExceptionHandler`
   milik controller TIDAK dipertimbangkan.
2. `@RestControllerAdvice(assignableTypes=KpiController.class)` pun tidak dijangkau
   pada lintasan `handler == null` di lingkungan ini.
3. Exception jatuh ke `GlobalExceptionHandler` platform (`@ControllerAdvice` catch-all
   `Exception.class`) → render view `error/500`, yang justru gagal render lagi
   (`EL1012E: Cannot index into a null value appParams['APP_PHOTO_URL']`) karena tidak
   ada sesi → HTTP 500 ganda.

**Perbaikan (`KpiUploadSizeFilter` + `WebConfig` + `application.properties`):**
- Filter servlet `KpiUploadSizeFilter` terdaftar **khusus** `/api/kpi/upload`
  (`FilterRegistrationBean`, `Ordered.HIGHEST_PRECEDENCE`), dijalankan sebelum parse
  multipart. Cek `Content-Length > kpi.max-pdf-bytes + 1 MiB` → langsung `413`
  `Ukuran file tidak valid (maks 30 MB)` — persis pre-check `serve.py:1229`.
  Filter sengaja **bukan** Spring bean agar tidak ter-auto-register untuk semua URL.
- `spring.servlet.multipart.max-file-size=64MB` / `max-request-size=66MB` (request
  valid tak pernah gagal parse; cap 30 MB dijaga filter + cek post-read di controller).
- Cek post-read `content.length > maxPdfBytes` → `413 "File melebihi 30 MB"` sudah ada
  di controller (parity `serve.py:1278`).

**Verifikasi:** 31,5 MB → `413 "Ukuran file tidak valid (maks 30 MB)"`; 30,5 MB → `413
"File melebihi 30 MB"`; keduanya stabil.

### S4.2 Bug B — seed PBKDF2 H2 masih Base64 (login H2 selalu BAD_PASSWORD)

**Gejala:** setelah fix HexFormat di Stage 1, `admin`/`admin123` di profil H2 tidak bisa
authenticate untuk upload/delete (hash Base64 tak ter-decode `HexFormat`).

**Perbaikan:** `db/kpi-h2-schema.sql` — hash dikonversi Base64 → hex (nilai PBKDF2 sama):

```
Sebelum: 200000$MkOqEOPgHBAW/WCmcFSDDQ==$8trpLjjoyxSQO+Y+dBU6A2PYNFozpMtF8u3e9dpxQ2Y=
Sesudah: 200000$3243aa10e3e01c1016fd60a67054830d$f2dae92e38e8cb14903be63e74153a0363d8345a33a4cb45f2eddef5da714366
```

**Verifikasi:** boot `--spring.profiles.active=h2` → upload `admin/admin123` = `200`
(`doc_id=1000`), password salah = `403`, `/audit` tanpa sesi = `401`.

### S4.3 Perbaikan tambahan — JSON API tidak pernah mengembalikan halaman error HTML

`KpiApiExceptionHandler` (`@RestControllerAdvice(assignableTypes=KpiController.class)`,
`@Order(HIGHEST_PRECEDENCE)`) menjamin kontrak JSON untuk jalur yang tidak tertangkap
controller: `MaxUploadSizeExceededException`/`MultipartException` → 413, bad JSON body →
400, dan `Exception` lain → 500 JSON (bukan HTML `error/500` platform).

## S5. Profil H2 — build & boot

- `mvn -Ph2 package -DskipTests` → **BUILD OK** (profil hanya mengatur `spring.profiles.active`).
- Boot `java -jar target\kpi.war --spring.profiles.active=h2 --server.port=8089`:
  - `/health` → `db.ok=true`, `docs=0`
  - `/targets?year=2025` → 2 target (IT Section + BUSINESS SUPPORT DEPT), shape penuh
  - `/docs?year=2025` → `generated_at` `+0800`
  - upload `admin/admin123` → `200` (setelah fix S4.2); wrong password → `403`
  - `/audit` tanpa sesi → `401`

## S6. Parity JSON vs Python (`kpi_db.py` / `serve.py`)

Dibandingkan langsung key-per-key dengan `kpi_db.py` (list_docs L242-249, list_targets
L320-333, list_audit L496-542, `_rows_as_dicts`):

| Endpoint | Key (Java = Python) | Status |
|---|---|---|
| `/docs` item | `doc_id, target_name, period_index, period_label, doc_name, doc_size, updated_at, updated_by` | ✅ 8/8 |
| `/docs` top | `year, periods, items, generated_at` (`+0800`) | ✅ |
| `/targets` item | `kpi_year, target_name, row_level, parent_target, division, display_order, active, created_by, created_date, updated_by, updated_date` | ✅ 11/11 |
| `/targets` top | `year, items` | ✅ |
| `/audit` item | `log_id, log_date, action, result, deny_reason, auth_method, actor_user, actor_ip, kpi_year, target_name, period_index, doc_id, doc_name, doc_size, message, user_agent` | ✅ 16/16 |
| `/health` | `db{ok,msg}, ldap{ok,msg}, docs` | ✅ |
| `/upload` sukses | `ok, doc_id, action` | ✅ |
| `/delete` sukses | `ok` | ✅ |
| deny/error | `{ok:false, message}` / audit `{ok:false, error}` | ✅ |

`generated_at` `2026-08-14T01:45:02+0800` (format `yyyy-MM-dd'T'HH:mm:ssZ`, parity Stage 1).

## S7. Investigasi noise log `@ControllerAdvice`

**Temuan:** setiap request (termasuk API `/api/kpi/*` tanpa sesi) memicu ~2–3 query
`app_parameter`/`app_cat`, dan tambahan `app_menu`/`app_user`/`app_page` jika ada sesi
platform. Penyebab: `GlobalModelAttributes` platform (`@ControllerAdvice` dengan 5
`@ModelAttribute`: `appName`, `appParams`, `appCats`, `currentUser`, `sidebarMenus`,
`pageActions`) — kontrak Spring MVC menjalankan `@ModelAttribute` advice untuk **semua**
controller termasuk `@RestController`.

- **Tidak bisa dihilangkan tanpa fork platform** (dilarang `KPI-PORTAL-PLAN.md` §2 "tidak fork platform").
- Dampak: beberapa SELECT kecil (~1 ms) per request; tidak memengaruhi kebenaran
  (semua endpoint lolos E2E).
- Terlihat di log hanya karena `application-dev.properties` menyalakan
  `logging.level.org.hibernate.SQL=DEBUG`; profil `prod` = INFO → tidak tampak.
- Keputusan: diterima & didokumentasikan sebagai efek samping penggunaan shell platform.

Catatan throttle (S3 #6): blokir terjadi di attempt ke-8 (bukan ke-11) karena ~3 kegagalan
`admin` sudah tercatat dalam jendela 300 detik dari uji sebelumnya pada proses yang sama.
Throttle bersifat in-memory per-proses (parity Python) → hilang saat restart.

## S8. File yang diubah (Stage 2)

- `src/main/java/com/badaklng/kpi/controller/KpiApiExceptionHandler.java` — baru (kontrak JSON API).
- `src/main/java/com/badaklng/kpi/config/KpiUploadSizeFilter.java` — baru (pre-check Content-Length 413).
- `src/main/java/com/badaklng/kpi/config/WebConfig.java` — registrasi filter upload.
- `src/main/java/com/badaklng/kpi/controller/KpiController.java` — hapus handler multipart redundan (pindah ke advice).
- `src/main/resources/application.properties` — multipart 64/66 MB.
- `src/main/resources/db/kpi-h2-schema.sql` — seed PBKDF2 hex.
- `kpi/2025/index.html` — `?v=` bump.
- `docs/KPI-STAGE1-EXECUTION-RESULTS.md` — dokumen ini (seksi Stage 2).

