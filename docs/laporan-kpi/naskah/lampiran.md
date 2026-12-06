# LAMPIRAN

Lampiran 1. Surat Keterangan Telah Melaksanakan Kerja Praktek

**[BUTUH INPUT]** Sisipkan surat keterangan resmi dari PT Badak NGL yang menyatakan bahwa penulis telah melaksanakan Kerja Praktek pada 3 Agustus sampai 30 November 2026.

@@HALAMAN_BARU@@

Lampiran 2. Form Kehadiran dan Aktivitas Kerja Praktek

**[BUTUH INPUT]** Sisipkan pindaian Form Kehadiran dan Aktivitas Kerja Praktek yang diparaf Pembimbing Lapangan (berkas yang diharapkan: `gambar/logbook-01.jpg` dan seterusnya).

@@HALAMAN_BARU@@

Lampiran 3. Form Penilaian Lapangan

**[BUTUH INPUT]** Sisipkan Form Penilaian Lapangan (TI-SOP-17/FM-02) dari Pembimbing Lapangan.

@@HALAMAN_BARU@@

Lampiran 4. Foto Kegiatan Kerja Praktek

**[BUTUH INPUT]** Sisipkan foto kegiatan penulis selama Kerja Praktek (berkas yang diharapkan: `gambar/kegiatan-kpi-01.jpg` dan seterusnya).

@@HALAMAN_BARU@@

Lampiran 5. Potongan Kode Sumber

Potongan kode utama sudah dicantumkan pada Subbab 4.2.4 (Modul Program 4.1 sampai 4.4). Berkas lengkap berada pada paket `com.badaklng.kpi` di bawah `boot/src/main/java` pada repositori.

@@HALAMAN_BARU@@

Lampiran 6. Diagram Sistem Lengkap

Seluruh diagram dibangkitkan dari satu model program dan tersedia sebagai berkas draw.io (`KPI.drawio` untuk diagram badan laporan dan `KPI-LENGKAP.drawio` untuk 17 halaman diagram beserta indeks). Gambar badan laporan pada Subbab 4.2.2 merupakan seluruh diagram yang dihasilkan, sehingga tidak diulang pada lampiran ini.

@@HALAMAN_BARU@@

Lampiran 7. Tangkapan Layar Aplikasi

**[BUTUH INPUT]** Tangkapan layar aplikasi yang berjalan (halaman login, dashboard, penampil, unggah, capaian, ajuan PIC, PIC Management) dan tangkapan layar aplikasi KPI lama untuk perbandingan (berkas yang diharapkan: `gambar/ss-portal-lama.png`). Nama dokumen dan nama karyawan disamarkan sebelum disisipkan. Nama berkas yang diharapkan tercantum pada tiap gambar di Subbab 4.2.4.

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

Catatan: tabel `KPI_CAPAIAN_T` dibaca dari skrip `sql/14` dan `sql/16`; tabel lain dari hasil dump `sql/11_elldev_schema.sql`.

@@HALAMAN_BARU@@

Lampiran 9. Berkas Pendukung di Repositori

Tabel L.3. Lokasi berkas pendukung pekerjaan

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
