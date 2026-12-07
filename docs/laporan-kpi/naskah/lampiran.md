# LAMPIRAN

Lampiran 1. Surat Keterangan Telah Melaksanakan Kerja Praktek

**[BUTUH INPUT]** Sisipkan surat keterangan resmi dari PT Badak NGL yang menyatakan bahwa penulis telah melaksanakan Kerja Praktek pada 3 Agustus sampai 30 November 2026.

@@HALAMAN_BARU@@

Lampiran 2. Form Kehadiran dan Aktivitas Kerja Praktek

Form Kehadiran dan Aktivitas Kerja Praktek berikut mencatat kegiatan harian penulis sepanjang 3 Agustus sampai 30 November 2026, diparaf Pembimbing Lapangan pada tiap halaman.

![](gambar/logbook-01.jpg#13)

Gambar L.1. Form Kehadiran dan Aktivitas Kerja Praktek, halaman ke-1 dari 21

![](gambar/logbook-02.jpg#13)

Gambar L.2. Form Kehadiran dan Aktivitas Kerja Praktek, halaman ke-2 dari 21

![](gambar/logbook-03.jpg#13)

Gambar L.3. Form Kehadiran dan Aktivitas Kerja Praktek, halaman ke-3 dari 21

![](gambar/logbook-04.jpg#13)

Gambar L.4. Form Kehadiran dan Aktivitas Kerja Praktek, halaman ke-4 dari 21

![](gambar/logbook-05.jpg#13)

Gambar L.5. Form Kehadiran dan Aktivitas Kerja Praktek, halaman ke-5 dari 21

![](gambar/logbook-06.jpg#13)

Gambar L.6. Form Kehadiran dan Aktivitas Kerja Praktek, halaman ke-6 dari 21

![](gambar/logbook-07.jpg#13)

Gambar L.7. Form Kehadiran dan Aktivitas Kerja Praktek, halaman ke-7 dari 21

![](gambar/logbook-08.jpg#13)

Gambar L.8. Form Kehadiran dan Aktivitas Kerja Praktek, halaman ke-8 dari 21

![](gambar/logbook-09.jpg#13)

Gambar L.9. Form Kehadiran dan Aktivitas Kerja Praktek, halaman ke-9 dari 21

![](gambar/logbook-10.jpg#13)

Gambar L.10. Form Kehadiran dan Aktivitas Kerja Praktek, halaman ke-10 dari 21

![](gambar/logbook-11.jpg#13)

Gambar L.11. Form Kehadiran dan Aktivitas Kerja Praktek, halaman ke-11 dari 21

![](gambar/logbook-12.jpg#13)

Gambar L.12. Form Kehadiran dan Aktivitas Kerja Praktek, halaman ke-12 dari 21

![](gambar/logbook-13.jpg#13)

Gambar L.13. Form Kehadiran dan Aktivitas Kerja Praktek, halaman ke-13 dari 21

![](gambar/logbook-14.jpg#13)

Gambar L.14. Form Kehadiran dan Aktivitas Kerja Praktek, halaman ke-14 dari 21

![](gambar/logbook-15.jpg#13)

Gambar L.15. Form Kehadiran dan Aktivitas Kerja Praktek, halaman ke-15 dari 21

![](gambar/logbook-16.jpg#13)

Gambar L.16. Form Kehadiran dan Aktivitas Kerja Praktek, halaman ke-16 dari 21

![](gambar/logbook-17.jpg#13)

Gambar L.17. Form Kehadiran dan Aktivitas Kerja Praktek, halaman ke-17 dari 21

![](gambar/logbook-18.jpg#13)

Gambar L.18. Form Kehadiran dan Aktivitas Kerja Praktek, halaman ke-18 dari 21

![](gambar/logbook-19.jpg#13)

Gambar L.19. Form Kehadiran dan Aktivitas Kerja Praktek, halaman ke-19 dari 21

![](gambar/logbook-20.jpg#13)

Gambar L.20. Form Kehadiran dan Aktivitas Kerja Praktek, halaman ke-20 dari 21

![](gambar/logbook-21.jpg#13)

Gambar L.21. Form Kehadiran dan Aktivitas Kerja Praktek, halaman ke-21 dari 21

@@HALAMAN_BARU@@

Lampiran 3. Form Penilaian Lapangan

**[BUTUH INPUT]** Sisipkan Form Penilaian Lapangan (TI-SOP-17/FM-02) dari Pembimbing Lapangan.

@@HALAMAN_BARU@@

Lampiran 4. Foto Kegiatan Kerja Praktek

**[BUTUH INPUT]** Sisipkan foto kegiatan penulis selama Kerja Praktek (berkas yang diharapkan: `gambar/kegiatan-kpi-01.jpg` dan seterusnya).

@@HALAMAN_BARU@@

Lampiran 5. Potongan Kode Sumber

Potongan kode utama sudah dicantumkan pada Subbab 4.2.4 sampai 4.2.6 (Modul Program 4.1 sampai Modul Program 4.7). Dua potongan tambahan dicantumkan di bawah. Berkas lengkap berada pada paket `com.badaklng.kpi` di bawah `boot/src/main/java` pada repositori.

```java
/** acl_can(): exact-match grant check; false (fail closed) on DB error. */
public boolean aclCan(String username, int year, String target, String verb) {
    String col;
    if ("UPLOAD".equals(verb)) { col = "CAN_UPLOAD"; }
    else if ("DELETE".equals(verb)) { col = "CAN_DELETE"; }
    else { throw new IllegalArgumentException("verb tidak dikenal: " + verb); }
    try {
        List<Map<String, Object>> rows = jdbc.queryForList(
            "SELECT " + col + " FROM KPI_ACL_TARGET_T "
          + "WHERE USERNAME = ? AND KPI_YEAR = ? AND TARGET_NAME = ? AND ACTIVE = 'Y'",
            username, year, target);
        if (rows.isEmpty()) return false;
        Object v = rows.get(0).get(col);
        return v != null && "Y".equals(String.valueOf(v));
    } catch (Exception e) {
        log.warn("[kpi-db] acl_can error", e);
        return false;
    }
}
```

Modul Program L.1. Pemeriksaan hak per unit kerja (`KpiDao.aclCan`, diringkas)

```sql
CREATE TABLE KPI_CAPAIAN_T (
  KPI_YEAR         NUMBER(4)           NOT NULL,
  TARGET_NAME      VARCHAR2(100 CHAR)  NOT NULL,
  CAPAIAN_TW1      NUMBER(5,2),  CAPAIAN_TW2  NUMBER(5,2),
  CAPAIAN_TW3      NUMBER(5,2),  CAPAIAN_TW4  NUMBER(5,2),
  DIALOG_TW1_DATE  DATE, DIALOG_TW2_DATE DATE,
  DIALOG_TW3_DATE  DATE, DIALOG_TW4_DATE DATE,
  CREATED_BY       VARCHAR2(32)        NOT NULL,
  CREATED_DATE     DATE DEFAULT SYSDATE NOT NULL,
  UPDATED_BY       VARCHAR2(32),
  UPDATED_DATE     DATE, ...
);
```

Modul Program L.2. Definisi tabel capaian (`sql/14_kpi_capaian.sql`, diringkas)

@@HALAMAN_BARU@@

Lampiran 6. Diagram Sistem Lengkap

Seluruh diagram dibangkitkan dari satu model program dan tersedia sebagai berkas draw.io (`KPI.drawio` untuk diagram badan laporan dan `KPI-LENGKAP.drawio` untuk 19 halaman diagram beserta indeks). Gambar badan laporan pada Subbab 4.2.2 merupakan seluruh diagram yang dihasilkan, sehingga tidak diulang pada lampiran ini.

@@HALAMAN_BARU@@

Lampiran 7. Tangkapan Layar Aplikasi

Tangkapan layar alur utama aplikasi (login, dashboard, penampil dokumen, unggah, hapus, capaian, pengajuan PIC, dan manajemen PIC) disajikan pada Subbab 4.2.4 (`Gambar 4.20` sampai `Gambar 4.32`). Dua tangkapan layar pelengkap untuk tata letak layar sempit (`390x844`) dan halaman galat otorisasi (`HTTP 403`) disertakan di bawah ini.

![](gambar/ss-dashboard-sempit.png#8)

Gambar L.22. Tampilan responsif dashboard publik pada lebar layar sempit (`390x844`)

![](gambar/ss-galat.png)

Gambar L.23. Halaman galat otorisasi (`HTTP 403`) saat pengguna non-admin mengakses halaman administrator

@@HALAMAN_BARU@@

Lampiran 8. Daftar Tabel Modul

Tabel L.1. Daftar tabel KPI beserta jumlah kolom dan kunci utama

| **Tabel** | **Kolom** | **Kunci utama** |
|--------------------------|--------|-----------------------------------|
| KPI_ACL_TARGET_T | 10 | USERNAME, KPI_YEAR, TARGET_NAME |
| KPI_ACL_USER_T | 15 | USERNAME |
| KPI_AUDIT_LOG_T | 16 | LOG_ID |
| KPI_CAPAIAN_T | 14 | KPI_YEAR, TARGET_NAME |
| KPI_DOC_HISTORY_T | 18 | HIST_ID |
| KPI_DOC_T | 17 | DOC_ID |
| KPI_HR_EMPLOYEE_T | 11 | EMPL_ID |
| KPI_PIC_REQUEST_D_T | 3 | REQ_ID, TARGET_NAME |
| KPI_PIC_REQUEST_T | 9 | REQ_ID |
| KPI_POSITION_ACL_T | 8 | POSITION_ID, KPI_YEAR, TARGET_NAME |
| KPI_SCHEMA_HISTORY | 7 | SCRIPT_NAME |
| KPI_TARGET_T | 11 | KPI_YEAR, TARGET_NAME |
| KPI_YEAR_T | 9 | KPI_YEAR |

Tabel L.2. Daftar tabel platform (APP_*) beserta jumlah kolom dan kunci utama

| **Tabel** | **Kolom** | **Kunci utama** |
|--------------------------|--------|-----------------------------------|
| APP_AUDIT | 5 | AUDIT_ID |
| APP_CAT | 10 | CAT_TYPE, CAT_VALUE |
| APP_ERROR | 11 | ERROR_ID |
| APP_FILE | 11 | FILE_ID |
| APP_JOB | 8 | JOB_ID |
| APP_LOG | 9 | LOG_ID |
| APP_MAIL | 11 | MAIL_ID |
| APP_MENU | 11 | MENU_ID |
| APP_PAGE | 9 | PAGE_ID |
| APP_PARAMETER | 5 | PARAM_ID |
| APP_ROLE | 8 | ROLE_ID |
| APP_ROLE_MENU | 4 | ROLE_ID, MENU_ID |
| APP_ROLE_PAGE | 5 | ROLE_ID, PAGE_ID |
| APP_USER | 11 | USER_ID |
| APP_USER_ROLE | 4 | USER_ID, ROLE_ID |

Tabel L.3. Kolom lengkap tabel KPI (tipe dan tanda; PK kunci utama, FK kunci asing, NN wajib diisi)

| **Tabel** | **Kolom** | **Tipe** | **Tanda** |
|----------------------|----------------------|----------------------|----------|
| KPI_ACL_TARGET_T | USERNAME | VARCHAR2(32) | PK,FK,NN |
| KPI_ACL_TARGET_T | KPI_YEAR | NUMBER(4) | PK,FK,NN |
| KPI_ACL_TARGET_T | TARGET_NAME | VARCHAR2(100) | PK,FK,NN |
| KPI_ACL_TARGET_T | CAN_UPLOAD | VARCHAR2(1) | NN |
| KPI_ACL_TARGET_T | CAN_DELETE | VARCHAR2(1) | NN |
| KPI_ACL_TARGET_T | ACTIVE | VARCHAR2(1) | NN |
| KPI_ACL_TARGET_T | CREATED_BY | VARCHAR2(32) | NN |
| KPI_ACL_TARGET_T | CREATED_DATE | DATE | NN |
| KPI_ACL_TARGET_T | UPDATED_BY | VARCHAR2(32) |  |
| KPI_ACL_TARGET_T | UPDATED_DATE | DATE |  |
| KPI_ACL_USER_T | USERNAME | VARCHAR2(32) | PK,NN |
| KPI_ACL_USER_T | DISPLAY_NAME | VARCHAR2(120) |  |
| KPI_ACL_USER_T | AUTH_MODE | VARCHAR2(8) | NN |
| KPI_ACL_USER_T | PASSWORD_HASH | VARCHAR2(200) |  |
| KPI_ACL_USER_T | LEGACY_HASH | VARCHAR2(72) |  |
| KPI_ACL_USER_T | LDAP_UID | VARCHAR2(64) |  |
| KPI_ACL_USER_T | IS_ADMIN | VARCHAR2(1) | NN |
| KPI_ACL_USER_T | ACTIVE | VARCHAR2(1) | NN |
| KPI_ACL_USER_T | UPLOAD_FOLDER | VARCHAR2(64) |  |
| KPI_ACL_USER_T | NOTES | VARCHAR2(300) |  |
| KPI_ACL_USER_T | CREATED_BY | VARCHAR2(32) | NN |
| KPI_ACL_USER_T | CREATED_DATE | DATE | NN |
| KPI_ACL_USER_T | UPDATED_BY | VARCHAR2(32) |  |
| KPI_ACL_USER_T | UPDATED_DATE | DATE |  |
| KPI_ACL_USER_T | LOGIN_NAME | VARCHAR2(64) |  |
| KPI_AUDIT_LOG_T | LOG_ID | NUMBER(12) | PK,NN |
| KPI_AUDIT_LOG_T | LOG_DATE | DATE | NN |
| KPI_AUDIT_LOG_T | ACTION | VARCHAR2(16) | NN |
| KPI_AUDIT_LOG_T | RESULT | VARCHAR2(16) | NN |
| KPI_AUDIT_LOG_T | DENY_REASON | VARCHAR2(64) |  |
| KPI_AUDIT_LOG_T | AUTH_METHOD | VARCHAR2(16) |  |
| KPI_AUDIT_LOG_T | ACTOR_USER | VARCHAR2(32) |  |
| KPI_AUDIT_LOG_T | ACTOR_IP | VARCHAR2(45) |  |
| KPI_AUDIT_LOG_T | KPI_YEAR | NUMBER(4) |  |
| KPI_AUDIT_LOG_T | TARGET_NAME | VARCHAR2(100) |  |
| KPI_AUDIT_LOG_T | PERIOD_INDEX | NUMBER(2,0) |  |
| KPI_AUDIT_LOG_T | DOC_ID | NUMBER(12) |  |
| KPI_AUDIT_LOG_T | DOC_NAME | VARCHAR2(255) |  |
| KPI_AUDIT_LOG_T | DOC_SIZE | NUMBER |  |
| KPI_AUDIT_LOG_T | MESSAGE | VARCHAR2(500) |  |
| KPI_AUDIT_LOG_T | USER_AGENT | VARCHAR2(300) |  |
| KPI_CAPAIAN_T | KPI_YEAR | NUMBER(4) | PK,FK,NN |
| KPI_CAPAIAN_T | TARGET_NAME | VARCHAR2(100) | PK,FK,NN |
| KPI_CAPAIAN_T | CAPAIAN_TW1 | NUMBER(5,2) |  |
| KPI_CAPAIAN_T | CAPAIAN_TW2 | NUMBER(5,2) |  |
| KPI_CAPAIAN_T | CAPAIAN_TW3 | NUMBER(5,2) |  |
| KPI_CAPAIAN_T | CAPAIAN_TW4 | NUMBER(5,2) |  |
| KPI_CAPAIAN_T | DIALOG_TW1_DATE | DATE |  |
| KPI_CAPAIAN_T | DIALOG_TW2_DATE | DATE |  |
| KPI_CAPAIAN_T | DIALOG_TW3_DATE | DATE |  |
| KPI_CAPAIAN_T | DIALOG_TW4_DATE | DATE |  |
| KPI_CAPAIAN_T | CREATED_BY | VARCHAR2(32) | NN |
| KPI_CAPAIAN_T | CREATED_DATE | DATE | NN |
| KPI_CAPAIAN_T | UPDATED_BY | VARCHAR2(32) |  |
| KPI_CAPAIAN_T | UPDATED_DATE | DATE |  |
| KPI_DOC_HISTORY_T | HIST_ID | NUMBER(12) | PK,NN |
| KPI_DOC_HISTORY_T | HIST_ACTION | VARCHAR2(1) | NN |
| KPI_DOC_HISTORY_T | DOC_ID | NUMBER(12) | NN |
| KPI_DOC_HISTORY_T | KPI_YEAR | NUMBER(4) | NN |
| KPI_DOC_HISTORY_T | TARGET_NAME | VARCHAR2(100) | NN |
| KPI_DOC_HISTORY_T | PERIOD_INDEX | NUMBER(2,0) | NN |
| KPI_DOC_HISTORY_T | PERIOD_LABEL | VARCHAR2(60) |  |
| KPI_DOC_HISTORY_T | DOC_NAME | VARCHAR2(255) |  |
| KPI_DOC_HISTORY_T | CONTENT_TYPE | VARCHAR2(128) |  |
| KPI_DOC_HISTORY_T | DOC_SIZE | NUMBER |  |
| KPI_DOC_HISTORY_T | DOC_SHA256 | VARCHAR2(64) |  |
| KPI_DOC_HISTORY_T | DOC_FILE | BLOB |  |
| KPI_DOC_HISTORY_T | SOURCE_PATH | VARCHAR2(500) |  |
| KPI_DOC_HISTORY_T | STATUS | VARCHAR2(1) |  |
| KPI_DOC_HISTORY_T | CREATED_BY | VARCHAR2(32) |  |
| KPI_DOC_HISTORY_T | CREATED_DATE | DATE |  |
| KPI_DOC_HISTORY_T | UPDATED_BY | VARCHAR2(32) | NN |
| KPI_DOC_HISTORY_T | UPDATED_DATE | DATE | NN |
| KPI_DOC_T | DOC_ID | NUMBER(12) | PK,NN |
| KPI_DOC_T | KPI_YEAR | NUMBER(4) | FK,NN |
| KPI_DOC_T | TARGET_NAME | VARCHAR2(100) | FK,NN |
| KPI_DOC_T | PERIOD_INDEX | NUMBER(2,0) | NN |
| KPI_DOC_T | PERIOD_LABEL | VARCHAR2(60) |  |
| KPI_DOC_T | DOC_NAME | VARCHAR2(255) | NN |
| KPI_DOC_T | CONTENT_TYPE | VARCHAR2(128) | NN |
| KPI_DOC_T | DOC_SIZE | NUMBER | NN |
| KPI_DOC_T | DOC_SHA256 | VARCHAR2(64) |  |
| KPI_DOC_T | APP_FILE_ID | VARCHAR2(36) | FK |
| KPI_DOC_T | DOC_FILE | BLOB |  |
| KPI_DOC_T | SOURCE_PATH | VARCHAR2(500) |  |
| KPI_DOC_T | STATUS | VARCHAR2(1) | NN |
| KPI_DOC_T | CREATED_BY | VARCHAR2(32) | NN |
| KPI_DOC_T | CREATED_DATE | DATE | NN |
| KPI_DOC_T | UPDATED_BY | VARCHAR2(32) |  |
| KPI_DOC_T | UPDATED_DATE | DATE |  |
| KPI_HR_EMPLOYEE_T | EMPL_ID | VARCHAR2(32) | PK,NN |
| KPI_HR_EMPLOYEE_T | EMPL_NAME | VARCHAR2(200) |  |
| KPI_HR_EMPLOYEE_T | DEPT_ID | VARCHAR2(32) |  |
| KPI_HR_EMPLOYEE_T | DEPT_DESC | VARCHAR2(200) |  |
| KPI_HR_EMPLOYEE_T | SECTION_ID | VARCHAR2(32) |  |
| KPI_HR_EMPLOYEE_T | SECTION_DESC | VARCHAR2(200) |  |
| KPI_HR_EMPLOYEE_T | POS_ID | VARCHAR2(32) |  |
| KPI_HR_EMPLOYEE_T | POS_DESC | VARCHAR2(200) |  |
| KPI_HR_EMPLOYEE_T | POS_REPORT_TO | VARCHAR2(32) |  |
| KPI_HR_EMPLOYEE_T | EMAIL | VARCHAR2(200) |  |
| KPI_HR_EMPLOYEE_T | SYNCED_DATE | DATE | NN |
| KPI_PIC_REQUEST_D_T | REQ_ID | NUMBER(12) | PK,FK,NN |
| KPI_PIC_REQUEST_D_T | TARGET_NAME | VARCHAR2(100) | PK,NN |
| KPI_PIC_REQUEST_D_T | SELECTED | VARCHAR2(1) | NN |
| KPI_PIC_REQUEST_T | REQ_ID | NUMBER(12) | PK,NN |
| KPI_PIC_REQUEST_T | USERNAME | VARCHAR2(64) | NN |
| KPI_PIC_REQUEST_T | STATUS | VARCHAR2(10) | NN |
| KPI_PIC_REQUEST_T | REJECT_REASON | VARCHAR2(500) |  |
| KPI_PIC_REQUEST_T | NOTIFIED | VARCHAR2(1) | NN |
| KPI_PIC_REQUEST_T | CREATED_BY | VARCHAR2(50) | NN |
| KPI_PIC_REQUEST_T | CREATED_DATE | DATE | NN |
| KPI_PIC_REQUEST_T | UPDATED_BY | VARCHAR2(50) |  |
| KPI_PIC_REQUEST_T | UPDATED_DATE | DATE |  |
| KPI_POSITION_ACL_T | POSITION_ID | VARCHAR2(64) | PK,NN |
| KPI_POSITION_ACL_T | KPI_YEAR | NUMBER(4) | PK,FK,NN |
| KPI_POSITION_ACL_T | TARGET_NAME | VARCHAR2(100) | PK,FK,NN |
| KPI_POSITION_ACL_T | ACTIVE | VARCHAR2(1) | NN |
| KPI_POSITION_ACL_T | CREATED_BY | VARCHAR2(32) | NN |
| KPI_POSITION_ACL_T | CREATED_DATE | DATE | NN |
| KPI_POSITION_ACL_T | UPDATED_BY | VARCHAR2(32) |  |
| KPI_POSITION_ACL_T | UPDATED_DATE | DATE |  |
| KPI_SCHEMA_HISTORY | SCRIPT_NAME | VARCHAR2(128) | PK,NN |
| KPI_SCHEMA_HISTORY | CHECKSUM | VARCHAR2(64) | NN |
| KPI_SCHEMA_HISTORY | APPLIED_AT | DATE | NN |
| KPI_SCHEMA_HISTORY | APPLIED_BY | VARCHAR2(64) |  |
| KPI_SCHEMA_HISTORY | DURATION_MS | NUMBER |  |
| KPI_SCHEMA_HISTORY | SUCCESS | VARCHAR2(1) | NN |
| KPI_SCHEMA_HISTORY | ERROR_TEXT | VARCHAR2(2000) |  |
| KPI_TARGET_T | KPI_YEAR | NUMBER(4) | PK,NN |
| KPI_TARGET_T | TARGET_NAME | VARCHAR2(100) | PK,NN |
| KPI_TARGET_T | ROW_LEVEL | VARCHAR2(10) | NN |
| KPI_TARGET_T | PARENT_TARGET | VARCHAR2(100) |  |
| KPI_TARGET_T | DIVISION | VARCHAR2(100) |  |
| KPI_TARGET_T | DISPLAY_ORDER | NUMBER(4) | NN |
| KPI_TARGET_T | ACTIVE | VARCHAR2(1) | NN |
| KPI_TARGET_T | CREATED_BY | VARCHAR2(32) | NN |
| KPI_TARGET_T | CREATED_DATE | DATE | NN |
| KPI_TARGET_T | UPDATED_BY | VARCHAR2(32) |  |
| KPI_TARGET_T | UPDATED_DATE | DATE |  |
| KPI_YEAR_T | KPI_YEAR | NUMBER(4) | PK,NN |
| KPI_YEAR_T | YEAR_LABEL | VARCHAR2(60) |  |
| KPI_YEAR_T | IS_ACTIVE | VARCHAR2(1) | NN |
| KPI_YEAR_T | IS_CURRENT | VARCHAR2(1) | NN |
| KPI_YEAR_T | SOURCE | VARCHAR2(16) | NN |
| KPI_YEAR_T | CREATED_BY | VARCHAR2(32) | NN |
| KPI_YEAR_T | CREATED_DATE | DATE | NN |
| KPI_YEAR_T | UPDATED_BY | VARCHAR2(32) |  |
| KPI_YEAR_T | UPDATED_DATE | DATE |  |

Catatan: tabel `KPI_CAPAIAN_T` dibaca dari skrip `sql/14` dan `sql/16`; tabel lain dari hasil dump `sql/11_elldev_schema.sql`.

@@HALAMAN_BARU@@

Lampiran 9. Berkas Pendukung di Repositori

Tabel L.4. Lokasi berkas pendukung pekerjaan

| **Isi** | **Lokasi di repositori** |
|--------------------------------------|----------------------------------------------------------|
| Kode aplikasi | boot/src/main/java/com/badaklng/kpi/ |
| Templat tampilan | boot/src/main/resources/templates/kpi/ |
| Skrip basis data bernomor | sql/00 sampai sql/17 |
| Dokumentasi basis data | sql/DATABASE.md, sql/README.md |
| Basis data lokal H2 | local/sql-h2/, RUN-LOCAL-H2.md |
| Fakta terverifikasi laporan | docs/laporan-kpi/FAKTA_VERIFIKASI.md |
| Diagram draw.io dan PNG | docs/laporan-kpi/KPI-LENGKAP.drawio, docs/laporan-kpi/gambar/ |
| Pembangkit diagram | docs/laporan-kpi/diagram/ |
| Pemeriksaan data H2 | docs/laporan-kpi/cek_data_h2.sql |
| Pengujian statik rute | docs/laporan-kpi/uji_statik.py |
| Simulasi pergantian tahun | docs/laporan-kpi/uji_rollover_h2.sql |
| Uji JUnit pada salinan H2 | docs/laporan-kpi/uji/ (`mvn test`) |
| Skrip pencarian dan verifikasi pustaka | docs/laporan-kpi/referensi/ |

@@HALAMAN_BARU@@

Lampiran 10. Daftar Komit Repositori

Tabel L.5. Daftar komit repositori (tanpa komit penyusunan laporan)

| **No** | **Hash** | **Tanggal** | **Penulis** | **Ringkasan** |
|------|----------|------------|------------|----------------------------------------------------------|
| 1 | `8662239` | 2026-09-01 | penulis | Initial commit: KPI Portal source (Spring Boot WAR + platform lib) |
| 2 | `8900d5c` | 2026-09-01 | penulis | Distribusi kpi.war lewat Gitea Releases, bukan git |
| 3 | `1f5c924` | 2026-09-01 | penulis | Merge pull request 'Distribusi kpi.war lewat Gitea Releases, bukan git' (#1) from main into master |
| 4 | `6f0f7ce` | 2026-09-01 | penulis | Sertakan kpi.war di repo, hapus skrip release |
| 5 | `fc6864c` | 2026-09-01 | penulis | Merge remote-tracking branch 'origin/master' |
| 6 | `70d2dde` | 2026-09-03 | penulis | chore(git): sesuaikan .gitignore dan .gitattributes untuk struktur JAR |
| 7 | `e8e3c94` | 2026-09-03 | penulis | feat(kpi)!: ganti portal WAR 8117 dengan aplikasi Spring Boot JAR |
| 8 | `a53c23e` | 2026-09-03 | penulis | docs: tulis ulang README dan tambah panduan kontribusi |
| 9 | `6ff372f` | 2026-09-03 | penulis | feat(db): pindahkan schema dan data KPI ke kpi@ELLDEV lewat JDBC |
| 10 | `fd5a788` | 2026-09-07 | penulis | fix(viewer): perbaiki pembukaan dokumen PDF pada halaman tersendiri |
| 11 | `bd9a140` | 2026-09-07 | penulis | Merge pull request 'fix/pdf-viewer-standalone' (#5) from fix/pdf-viewer-standalone into master |
| 12 | `0fe8b22` | 2026-09-08 | penulis | feat(auth): aktifkan login LDAP dan batasi waktu tunggu koneksi |
| 13 | `e75b15f` | 2026-09-08 | penulis | feat(kpi): tambah modul admin PIC Management dengan pencarian LDAP |
| 14 | `c6783c6` | 2026-09-08 | penulis | feat(scheduler): tambah job Quartz rollover struktur tahun KPI |
| 15 | `02b05c4` | 2026-09-08 | penulis | chore(db): satukan koneksi DB ke ELLDEV, refactor search PIC ke HR, tambah ERD |
| 16 | `e60db78` | 2026-09-08 | penulis | Merge pull request 'chore/elldev-single-db-schema' (#6) from chore/elldev-single-db-schema into master |
| 17 | `f712394` | 2026-09-08 | rekan tim | update for weblogic compatibility |
| 18 | `29ab087` | 2026-09-08 | rekan tim | fix LDAP config |
| 19 | `807aaa5` | 2026-09-09 | penulis | feat(kpi): buka dashboard KPI ke publik, landing page, navbar bermasthead |
| 20 | `38ef555` | 2026-09-09 | rekan tim | Merge pull request 'feat(kpi): buka dashboard KPI ke publik, landing page, navbar bermasthead' (#8) from feature/kpi-dashboard-publik-navbar into master |
| 21 | `8feb340` | 2026-09-09 | penulis | redirect logout to dashboard |
| 22 | `0d3a9c6` | 2026-09-09 | rekan tim | Merge pull request 'redirect logout to dashboard' (#9) from feature/kpi-dashboard-publik-navbar into master |
| 23 | `e48d947` | 2026-09-10 | penulis | feat(kpi): modul pelaporan capaian KPI dan integrasi tab dashboard |
| 24 | `fc2fb22` | 2026-09-11 | penulis | feat(kpi): tambahkan dropdown filter tahun pada tab capaian dashboard |
| 25 | `201733a` | 2026-09-11 | penulis | fix(kpi): perbaikan preview dokumen pdf dan stabilitas inisialisasi viewer |
| 26 | `c948cb0` | 2026-09-15 | penulis | feat(kpi): salin penanggungan PIC ke tahun baru saat rollover tahun |
| 27 | `0ab32f1` | 2026-09-15 | penulis | docs(sql): tambahkan skrip deploy gap ELLDEV dan lengkapi urutan skrip |
| 28 | `a308271` | 2026-09-23 | penulis | feat(kpi): dukung unit level MAIN (direktorat/pucuk pimpinan) pada manajemen dan pengajuan PIC |
| 29 | `375d54e` | 2026-09-25 | penulis | feat(capaian): tambahkan dukungan triwulan iv dan persentase di atas 100 persen |
| 30 | `0c1c454` | 2026-09-25 | penulis | fix(dao): perbaiki penyimpanan blob dokumen dan query capaian tw4 |
| 31 | `242155f` | 2026-09-25 | penulis | fix(dashboard): pastikan seluruh target kpi muncul pada pohon hierarki dashboard |
| 32 | `9a2e5ce` | 2026-09-25 | penulis | feat(ui): pertahankan posisi scroll setelah aksi upload dan selalu tampilkan tombol request pic |
| 33 | `7f016e9` | 2026-09-29 | penulis | feat(sql): migrasi penambahan sub-section pada Reactivation Project |
| 34 | `8c20661` | 2026-12-07 | penulis | feat(local): setup local H2 offline dengan data produksi, upgrade Spring Boot 3, dan migrasi lengkap |
