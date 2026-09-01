# KPI Portal — Struktur Proyek

> Analisis susunan folder proyek portal KPI baru (standalone Spring Boot), ditulis
> pada tahap penutup. Referensi perencanaan: `KPI-PORTAL-PLAN.md` §3 (target
> structure) dan `KPI-STAGE5-PLAN.md`.

## Ringkasan

Proyek baru adalah **produk standalone**: satu git repo sendiri (`portal-kpi`),
di-build dengan Maven sebagai **WAR** untuk deploy ke WebLogic dengan
`context-root /kpi`. Ia tidak meng-import kode hybrid (`portal-hybrid-v3`);
seluruh backend `/api/kpi/*` yang tadinya di `serve.py` + `kpi_db.py` + `kpi_ldap.py`
sudah di-port ke Spring (Java), dan frontend statis `kpi/2025/` di-mirror apa adanya.

```
portal-kpi/                          ← root produk (repo git ini)
├── pom.xml                          ← build Maven (war, finalName=kpi)
├── README.md                        ← ringkasan produk + cara menjalankan
├── .gitignore
├── sql/                             ← referensi DDL Oracle KPI_* (01–06, 99)
├── docs/                            ← runbook, audit, changelog, hasil stage
├── tools/                           ← kpi_hashgen.py, kpi_backfill.py
├── kpi-portallama/                  ← ARSIP legacy (read-only, gitignored)
├── kpi/2025/                        ← mirror statis frontend (diserve di /kpi/2025/**)
├── target/                          ← output build (gitignored)
└── src/main/
    ├── java/com/badaklng/kpi/       ← kode aplikasi (lihat §2)
    ├── resources/                   ← application*.properties + db/ seed
    └── webapp/WEB-INF/weblogic.xml  ← context-root /kpi + prefer-application-*
```

## 1. Lapisan / komponen per folder

### `pom.xml`
- Parent `spring-boot-starter-parent 2.7.18`.
- Dependency utama: `com.badaklng:platform:1.2.1` (library platform, menyediakan
  shell login/aktifitas/Quartz/mail/actuator), `ojdbc8`, `spring-boot-starter-data-jpa`
  (untuk entitas platform), `spring-boot-starter-ldap`, `h2` (runtime, profil demo),
  `spring-boot-starter-test` (test).
- `packaging=war`, `finalName=kpi` → `target/kpi.war`.
- Profil: `dev` (Oracle lokal), `h2` (in-memory demo, tanpa jaringan kantor),
  `prod` (JNDI `jdbc/kpi` via WebLogic).

### `src/main/java/com/badaklng/kpi/`
- **`KpiApplication.java`** — `@SpringBootApplication(scanBasePackages = {kpi, platform})`
  + `@EntityScan` + `@EnableJpaRepositories` (paket sama), extends
  `SpringBootServletInitializer` (agar WAR dapat di-deploy ke WebLogic).
- **`config/`**
  - `KpiProps.java` — `@ConfigurationProperties(prefix="kpi")`: semua setting aplikasi
    (root, upload, tahun, periode, LDAP, cache TTL, semaphore upload). Dibalut dari
    env var `KPI_*` di `application.properties`.
  - `WebConfig.java` — resource handler `/2025/** → file:${kpi.root}`, dan dua
    `FilterRegistrationBean` (KpiHomeFilter, KpiUploadSizeFilter).
  - `KpiHomeFilter.java` — redirect `/` → `/2025/index.html` (filter, bukan
    view-controller, supaya tidak kalah oleh `HomeController` platform).
  - `KpiUploadSizeFilter.java` — pre-check `Content-Length` → JSON 413
    "Ukuran file tidak valid (maks 30 MB)" sebelum servlet mem-parse multipart.
  - `SecurityConfig.java` — konfigurasi keamanan (clone dari engineering-base);
    permukaan publik KPI (mirror statis + API) permitAll; shell platform tetap login.
- **`controller/`**
  - `KpiController.java` — `@RestController /api/kpi`: docs, file, targets, audit,
    health, upload, delete. Port langsung dari handler `serve.py` (do_GET/do_POST).
  - `KpiApiExceptionHandler.java` — `@RestControllerAdvice` ter-scope ke
    `KpiController` + `HIGHEST_PRECEDENCE`: semua error API tetap JSON (parity
    `serve.py`), termasuk kasus multipart yang ditolak sebelum handler ter-resolve.
- **`service/`**
  - `KpiAuthService.java` — port `_kpi_authenticate`/`_kpi_authorize`: matriks
    LDAP/BOTH/LOCAL, verifikasi PBKDF2 (`iters$salt_hex$hash_hex`), fallback lokal.
  - `KpiLdapService.java` — client LDAP (throttle, multi-server, probe).
  - `KpiDocService.java` — port `upsert_doc`/`soft_delete_doc`: transaksi
    slot (SELECT…FOR UPDATE → history → update/insert → audit OK pada koneksi sama,
    satu commit); error → rollback + audit ERROR pada koneksi terpisah; semaphore
    pembatas upload paralel.
  - `KpiDocCacheService.java` — port cache 30 detik per tahun (ConcurrentHashMap +
    double-checked locking).
  - `KpiAuditService.java` — port `log_attempt`/`list_audit`.
  - `KpiBusyError.java`, `KpiDbError.java` — pengecualian domain (→ 503/500).
- **`repository/`**
  - `KpiDao.java` — `@Repository` berbasis `JdbcTemplate`; port dari `kpi_db.py`.
    Path baca tidak pernah throw (degrade `[]`/null), ACL fail-closed, path tulis
    rollback + audit ERROR + throw `KpiDbError`.
- **`model/`** — `KpiDoc`, `KpiAclUser`, `KpiAuditRow`, `KpiTarget`: row polos
  (bukan entitas JPA — tabel KPI dibaca/ditulis lewat JdbcTemplate).

### `src/main/resources/`
- `application.properties` — defaults + placeholder `${KPI_*}` (root, LDAP, periode,
  ukuran PDF, dst).
- `application-dev.properties` — DataSource Oracle lokal (dev), password dari env.
- `application-h2.properties` — H2 `MODE=Oracle`, seed KPI + platform, LDAP off.
- `application-prod.properties` — JNDI `jdbc/kpi` hanya (tanpa credential).
- `db/seed-data.sql` — seed platform (admin/admin123, menu "KPI Portal").
- `db/kpi-h2-schema.sql` — tabel KPI + seed minimal H2 (target, ACL admin).

### `src/main/webapp/WEB-INF/weblogic.xml`
- `context-root /kpi` (sama dengan `server.servlet.context-path` saat dev) +
  `prefer-application-packages/resources` (agar jar aplikasi dipakai, bukan milik
  WebLogic).

### `sql/`
- Skrip Oracle referensi: `01_kpi_sequences`, `02_kpi_tables`, `03_kpi_constraints_indexes`,
  `04_kpi_seed_target`, `05_kpi_seed_acl`, `06_kpi_seed_app_acl`, `99_kpi_drop_all`.
  Hash PBKDF2 seed divalidasi oleh `tools/kpi_hashgen.py`.

### `tools/`
- `kpi_hashgen.py` — generate/verify PBKDF2-HMAC-SHA256 (`iters$salt_hex$hash_hex`).
- `kpi_backfill.py` — kandidat isi ulang PDF dari disk (parity dengan tools hybrid).

### `docs/`
- Operasional: `KPI-RUNBOOK.md`, `KPI-ORACLE-AUDIT.md`, `CHANGELOG-KPI*.md`,
  `THIRD-PARTY-NOTES.md`.
- Proses: `KPI-STAGE*-PLAN.md` + `KPI-STAGE*-EXECUTION-RESULTS.md`,
  `KPI-STAGE3-DECISIONS.md`.

### `kpi/2025/`
- Mirror statis frontend KPI (index.html, kpi-portal.js, kpi-upload.js,
  kpi-preview.js/css, kpi-modern.css, dst). Disajikan oleh `WebConfig` di
  internal `/2025/**` → eksternal `/kpi/2025/**`.

## 2. Pola arsitektur & keselarasan best-practices Spring

**Sudah sesuai (best-practice):**
- Arsitektur berlapis: controller → service → repository, dengan stereotype
  `@RestController`, `@Service`, `@Repository`.
- Constructor injection di semua kelas (tanpa `@Autowired` field).
- `@RestControllerAdvice` yang di-scope (bukan global) + `@Order(HIGHEST_PRECEDENCE)`
  untuk menjaga kontrak JSON.
- `@ConfigurationProperties` untuk konfigurasi tipe-aman.
- Registrasi servlet filter via `FilterRegistrationBean` (bukan auto-registration).
- Transaksi eksplisit (`TransactionTemplate`) dengan semantik commit/rollback yang
  sama persis dengan `kpi_db.py`.
- Verifikasi kata sandi dengan PBKDF2-HMAC-SHA256 + `MessageDigest.isEqual`
  (constant-time) untuk menghindari timing attack.

**Deviasi yang SENGAJA dipertahankan (demi parity byte-demi-byte dengan `serve.py`):**
- Badan respons API berupa `Map` mentah, bukan DTO — kontrak JSON (nama key, pesan
  deny, kode HTTP) harus identik dengan hybrid.
- Tidak memakai bean validation / `@Valid` — validasi manual di controller meniru
  urutan pengecekan Python (mis. EMPTY_CREDENTIALS → 403, bukan 400).
- `SecurityConfig` memakai `WebSecurityConfigurerAdapter` (di-deprecate di Spring
  Security 5.7) — masih idiom Spring Boot 2.7; migrasi ke `SecurityFilterChain`
  menambah risiko regresi tanpa keuntungan fungsional.
- `KpiDao` memakai `JdbcTemplate` (bukan Spring Data JPA) — port 1:1 dari `kpi_db.py`.
- `@Component` + `@ConfigurationProperties` pada `KpiProps` — setara fungsional
  dengan `@EnableConfigurationProperties`.

## 3. Lokasi di workspace

- Proyek ini berada di `D:\KOD ING\KPI\portal\portal-kpi`, berdampingan dengan
  hybrid lama di `D:\KOD ING\KPI\portal\portal-hybrid-v3`.
- Salinan utuh workspace (termasuk git history semua repo) dibuat secara non-destruktif
  di `D:\KOD ING\KPI-CLONE` (lihat `KPI-STAGE6-EXECUTION-RESULTS.md`).
