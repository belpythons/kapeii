# Skema ERD — `kpi@ELLDEV` (10.10.214.48:1521/ELLDEV)

Diagram struktur ke-27 tabel schema `KPI`, disusun dari data yang sudah
didokumentasikan di [`DATABASE.md`](DATABASE.md) §3–§6 — bukan hasil re-derive
dari DDL mentah. Untuk detail kolom lengkap lihat [`11_elldev_schema.sql`](11_elldev_schema.sql);
untuk isi & jumlah baris per tabel lihat `DATABASE.md`.

Satu-satunya koneksi database yang dipakai project ini adalah
`jdbc:oracle:thin:@//10.10.214.48:1521/ELLDEV` (profil `elldev` dan `prod`,
lihat `application-elldev.properties` / `application-prod.properties`) —
kredensial dari `${DB_USERNAME}` / `${DB_PASSWORD}`, tidak literal di repo.

```mermaid
erDiagram
    %% ── Kelompok platform (APP_*) — tanpa FK, dirujuk lewat id/username ──
    APP_USER {
        varchar username PK
        varchar full_name
        varchar auth_type
    }
    APP_ROLE {
        number role_id PK
        varchar role_name
    }
    APP_USER_ROLE {
        varchar username
        number role_id
    }
    APP_PAGE {
        number page_id PK
        varchar url
    }
    APP_ROLE_PAGE {
        number role_id
        number page_id
    }
    APP_MENU {
        number menu_id PK
        number page_id
        number parent_menu_id
    }
    APP_ROLE_MENU {
        number role_id
        number menu_id
    }
    APP_FILE {
        number app_file_id PK
        blob file_data
        number file_size
    }
    APP_PARAMETER {
        varchar param_key PK
        varchar param_value
    }
    APP_CAT {
        varchar cat_type
        varchar cat_value
    }
    APP_LOG { number log_id PK }
    APP_ERROR { number error_id PK }
    APP_AUDIT { number audit_id PK }
    APP_JOB { number job_id PK }
    APP_MAIL { number mail_id PK }

    %% ── Kelompok inti KPI (KPI_*) ──
    KPI_TARGET_T {
        number kpi_year PK
        varchar target_name PK
        varchar level
    }
    KPI_DOC_T {
        number doc_id PK
        number kpi_year FK
        varchar target_name FK
        number period_index
        number app_file_id FK
        varchar status
    }
    KPI_DOC_HISTORY_T {
        number hist_id PK
        number doc_id
        varchar hist_action
        blob doc_file
    }
    KPI_ACL_USER_T {
        varchar username PK
    }
    KPI_ACL_TARGET_T {
        varchar username PK, FK
        number kpi_year PK, FK
        varchar target_name PK, FK
    }
    KPI_AUDIT_LOG_T {
        number audit_log_id PK
        varchar action
        varchar result
    }
    KPI_HR_EMPLOYEE_T { varchar badge_number PK }
    KPI_YEAR_T {
        number kpi_year PK
        varchar is_current
    }
    KPI_SCHEMA_HISTORY { number installed_rank PK }
    KPI_POSITION_ACL_T {
        varchar position_code
        number kpi_year FK
        varchar target_name FK
    }

    %% ── Kelompok pengajuan PIC (baru, bukan warisan 8117) ──
    KPI_PIC_REQUEST_T {
        number req_id PK
        varchar username
        varchar status
    }
    KPI_PIC_REQUEST_D_T {
        number req_id PK, FK
        varchar target_name PK
    }

    %% ── 6 foreign key (semuanya di tabel KPI_*; APP_* tanpa FK) ──
    KPI_TARGET_T ||--o{ KPI_DOC_T : "KPI_DOC_FK_TARGET"
    APP_FILE ||--o{ KPI_DOC_T : "KPI_DOC_FK_APPFILE"
    KPI_TARGET_T ||--o{ KPI_ACL_TARGET_T : "KPI_ACL_TGT_FK_TARGET"
    KPI_ACL_USER_T ||--o{ KPI_ACL_TARGET_T : "KPI_ACL_TGT_FK_USER (ON DELETE CASCADE)"
    KPI_TARGET_T ||--o{ KPI_POSITION_ACL_T : "KPI_POS_ACL_FK_TARGET"
    KPI_PIC_REQUEST_T ||--o{ KPI_PIC_REQUEST_D_T : "KPI_PIC_REQ_D_FK"
```

## Catatan

- **Kunci penghubung utama adalah `TARGET_NAME`** (string nama unit kerja,
  bukan id angka) — lihat `DATABASE.md` §6 soal `SET DEFINE OFF` karena 20
  nama mengandung `&`.
- Prefiks `KPI_` **bukan nama schema**, tetap bagian dari nama tabel meski
  schema `KPI` sudah khusus (peninggalan migrasi dari schema bersama
  `BADAK_UTIL`) — jangan disingkat/di-rename, ada ~35 string literal SQL
  yang bergantung pada nama persis ini di `KpiDao.java`, `KpiPicRequestDao.java`,
  `KpiPicRequestService.java`.
- 14 view (`APP_PERSON`, dst., baca schema `ELLORA`) tidak digambar di sini
  karena tidak direferensikan kode manapun — lihat `DATABASE.md` §8.
- `spring.jpa.hibernate.ddl-auto=none` di kedua profil (`elldev`, `prod`) —
  schema dikelola lewat skrip `sql/`, bukan Hibernate.
