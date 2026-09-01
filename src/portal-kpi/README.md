# KPI Portal

Portal KPI (Key Performance Indicator) — aplikasi standalone Spring Boot yang
menggantikan layanan KPI pada hybrid Python (`portal-hybrid-v3`). Seluruh
backend `/api/kpi/*` yang tadinya ada di `serve.py` + `kpi_db.py` + `kpi_ldap.py`
di-port ke Java/Spring dengan kontrak HTTP yang identik (JSON body, pesan deny,
kode status), sehingga frontend statis `kpi/2025/` tetap bekerja tanpa perubahan
kecuali base-path.

## Stack

- Java 17, Spring Boot 2.7.18 (Maven, packaging `war` → `target/kpi.war`)
- Library platform `com.badaklng:platform:1.2.1` (shell login, audit, actuator)
- Oracle (prod/dev) via JdbcTemplate untuk tabel `KPI_*`; H2 `MODE=Oracle` untuk
  demo lokal tanpa jaringan kantor
- LDAP untuk autentikasi badge; fallback LOCAL (PBKDF2-HMAC-SHA256)

## Menjalankan

### Profil `dev` (Oracle lokal)

```bash
mvn -Pdev package -DskipTests
java -jar target/kpi.war --spring.profiles.active=dev --server.port=8088
# browser: http://localhost:8088/kpi/
```

### Profil `h2` (demo in-memory, tanpa Oracle)

```bash
mvn -Ph2 package -DskipTests
java -jar target/kpi.war --spring.profiles.active=h2 --server.port=8089
```

### Profil `prod` (WebLogic, JNDI)

WAR di-build dengan `mvn -Pprod package` dan di-deploy sebagai context-root `/kpi`
(`src/main/webapp/WEB-INF/weblogic.xml`). DataSource memakai JNDI `jdbc/kpi` —
tanpa credential di dalam repo.

## Variabel lingkungan utama

Lihat `KpiProps.java` dan `application.properties`. Contoh:

- `KPI_ROOT` — root mirror statis (default `/home/it-project/kpi-portal/kpi/2025`)
- `KPI_YEAR`, `KPI_PERIODS`, `KPI_MAX_PDF_BYTES`
- `KPI_LDAP_*` — konfigurasi LDAP klien
- `KPI_DB_*` — koneksi DB pada profil dev

## Struktur proyek

Ringkasan di `docs/KPI-PROJECT-STRUCTURE.md`. Folder utama:

| Folder | Isi |
|---|---|
| `src/main/java/com/badaklng/kpi/` | aplikasi (config, controller, service, repository, model) |
| `src/main/resources/` | `application*.properties`, seed DB |
| `src/main/webapp/` | `WEB-INF/weblogic.xml` |
| `sql/` | referensi DDL + seed Oracle `KPI_*` |
| `docs/` | runbook, audit, changelog, rencana/hasil stage |
| `tools/` | `kpi_hashgen.py`, `kpi_backfill.py` |
| `kpi/2025/` | mirror statis frontend |

## Operasional

- Runbook: `docs/KPI-RUNBOOK.md`
- Skema & audit Oracle: `docs/KPI-ORACLE-AUDIT.md`
- Perubahan: `docs/CHANGELOG-KPI-PORT.md`, `docs/CHANGELOG-KPI.md`
