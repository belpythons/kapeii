# CHANGELOG KPI — Port (Python → Spring Boot)

> Changelog khusus porting `portal-kpi` dari backend `portal-hybrid-v3` (Python)
> ke aplikasi Spring Boot mandiri (`com.badaklng:kpi-portal`). Berlaku sejak
> keputusan Stage 1 (2026-08-13). Changelog masa hybrid lama ada di
> `CHANGELOG-KPI.md` (disalin dari hybrid, identik).

Format: `YYYY-MM-DD` — deskripsi (referensi).

---

## 2026-08-14 — Stage 3 (kesiapan produksi)

- **`tools/kpi_hashgen.py` baru** — generate/verify hash PBKDF2-HMAC-SHA256 format
  `iters$salt_hex$hash_hex`, paritas penuh dengan `serve.py:_hash_password`
  (`serve.py:85-88`) dan `KpiAuthService.verifyPasswordHash` (Java). Dipakai untuk
  rotasi password `admin`/`presdir` sebelum go-live (§7 №6).
- **Verifikasi hash seed DDL** — hash `admin` (`200000$bed642…`) & `presdir`
  (`200000$f308ac…`) di `sql/05_kpi_seed_acl.sql` dikonfirmasi valid untuk `admin123`
  (format hex, bukan base64).
- **Verifikasi konsistensi seed ACL** — 22 akun, 73 baris VALUES = 22 user + 51 grant
  ACL + 44 grant admin via `INSERT...SELECT` → total 95 grant sesuai master plan §1.2.
- **`docs/KPI-STAGE3-DECISIONS.md` baru** — living log blocker §7 (WebLogic, proxy,
  platform schema, admin UI, rotasi password, BLOB).
- **`docs/THIRD-PARTY-NOTES.md` baru** — keputusan BLOB `BASICFILE` (§7 №7).
- **`docs/KPI-STAGE3-PLAN.md`/`-EXECUTION-RESULTS.md`** — plan + hasil eksekusi Stage 3.

## 2026-08-14 — Stage 2 (verifikasi & hardening)

- **Fix 413 multipart** — `KpiUploadSizeFilter` (pre-check Content-Length → 413 JSON
  `Ukuran file tidak valid (maks 30 MB)`) + `KpiApiExceptionHandler`
  (`@RestControllerAdvice` scoped ke KpiController) menangani MaxUploadSizeExceeded/
  Multipart/HttpMessageNotReadable; `spring.servlet.multipart.max-file-size=64MB`.
- **Fix seed H2** — PBKDF2 seed `admin123` di `db/kpi-h2-schema.sql` dikonversi
  base64→hex (mengikuti `HexFormat` di Java).
- **Cache-bust frontend** — `index.html`: `kpi-portal.js?v=3`, `kpi-upload.js?v=4`,
  `kpi-preview.js?v=3`, `kpi-preview.css?v=2`.
- **Verifikasi deny-path E2E** — 400 non-PDF, 413 >30MB, 403 ACL, 429 throttle,
  400 bad JSON; filter audit from/to/user/target/result/limit.
- **Commit** `ae15de8` (`stage2: deny-path E2E, upload 413 parity…`).

## 2026-08-13 — Stage 1 (port 1:1 & standalone)

- **Skeleton** — clone `engineering-base`: `artifactId=kpi-portal`, `finalName=kpi`,
  scan `com.badaklng.kpi`+`com.badaklng.platform`, `weblogic.xml` context-root `/kpi`,
  `server.servlet.context-path=/kpi`.
- **Data layer** — `KpiDao` (JdbcTemplate port `kpi_db.py`), `KpiDocService`
  (TransactionTemplate+Semaphore), `KpiDocCacheService` (TTL 30s), `KpiAuditService`.
- **Auth layer** — `KpiLdapService` (Spring LDAP, agregasi OK>INVALID>MISCONFIGURED>
  ALL-UNREACHABLE>NO_SUCH_USER, throttle, reject-before-socket), `KpiAuthService`
  (matriks LDAP/BOTH/LOCAL + LOCAL_FALLBACK + PBKDF2 200k).
- **Controllers** — `KpiController` (`/api/kpi/**`: docs/file/targets/audit/health/
  upload/delete), `WebConfig` (`/2025/**`→`file:${kpi.root}/`), SecurityConfig
  (CSRF off utk `/api/kpi/**`).
- **Fix** — `kpi.periods` parse manual (`|`); CSRF ignoring `/api/kpi/**`; PBKDF2 seed
  H2 valid; `KpiLdapService` cause-chain `NamingException`.
- **Commit** `26a6256` (`stage1: standalone kpi-portal with Oracle parity (Python 1:1)`).
