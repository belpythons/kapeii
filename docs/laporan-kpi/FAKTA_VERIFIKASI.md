# Fakta Terverifikasi — Laporan KP KPI Portal

Dihasilkan pada Fase 0 (6 Des 2026). Semua nilai ditarik langsung dari repo `kapeii` pada commit `8c20661` (+ commit prompt), bukan dari ingatan.
Kolom **Status**: ✅ terbukti · ⚠️ konflik/ambigu dengan brief · ⛔ tidak dapat diverifikasi dari sini.

## 1. Teknologi dan arsitektur

| Fakta | Nilai | Cara/sumber verifikasi | Status |
|---|---|---|---|
| Parent POM | `com.badaklng:skeleton:1.0.0-SNAPSHOT`, modul `boot` | `pom.xml` | ✅ |
| Java / Spring Boot | Java 25, Spring Boot 3.5.16 | `pom.xml` (`java.version`, `spring.boot.version`) | ✅ |
| Pustaka platform internal | `com.badaklng:platform` 2.0.0 dari Gitea `PTB_IT/platform` | `pom.xml`, `README.md` | ✅ |
| Starter yang dipakai | web, data-jpa, security, thymeleaf, quartz, validation, spring-security-ldap, lombok, ojdbc8 (19.3), thymeleaf-layout-dialect | `boot/pom.xml` | ✅ |
| **Hibernate/JPA** | Hibernate tercantum di classpath dan `spring.jpa.*` dikonfigurasi (`OracleDialect`, `ddl-auto=none`); `@EntityScan("com.badaklng.platform.entity")` hanya untuk entitas pustaka platform. **Kode KPI sendiri (`KpiDao`, `KpiPicRequestDao`, `KpiPicRequestService`, `KpiAdminPicService`, `KpiYearRolloverJob`) memakai `JdbcTemplate`, bukan JPA.** Tidak ada `@Entity` di `com.badaklng.kpi`. | `grep` di `boot/src/main`; komentar `KpiPicRequestDao` "Memakai JdbcTemplate, bukan JPA" | ⚠️ |
| Basis data target | Oracle 19c EE (`kpi@ELLDEV`, 10.10.214.48), profil `elldev`/`prod`; profil `h2` untuk lokal offline | `sql/DATABASE.md`, `application-*.properties` | ✅ |
| Jumlah berkas Java KPI | 9 controller, 13 service, 7 model, 2 repository, 1 scheduler, 6 config; ±5.531 baris | `ls`, `wc -l` pada `boot/src/main/java/com/badaklng/kpi` | ✅ |
| Templat Thymeleaf | `dashboard`, `dashboard-public`, `upload`, `capaian`, `pic-request`, `doc`, `admin/pic`, `admin/request` + 5 fragmen | `boot/src/main/resources/templates/kpi` | ✅ |
| Aset front-end | `theme.css`, `kpi-grid.css`, `kpi-viewer.css`, `kpi-ui.js`, `kpi-viewer.js`, PDF.js di `static/vendor/pdfjs` | `static/` | ✅ |
| Pengujian otomatis | **Tidak ada** `boot/src/test`; tidak ada berkas `*Test*.java`. Ada `KpiPicRequestSelfCheck` (pemeriksaan diri saat start, bukan JUnit). | `find` | ⚠️ (Fase 5 harus membuat/menjalankan uji sendiri dan melaporkan apa adanya) |

## 2. Autentikasi dan hak akses

| Fakta | Nilai | Sumber | Status |
|---|---|---|---|
| LDAP | Aktif pada profil `elldev` dan `prod` (`rldapbtg.badaklng.com:389` + cadangan, pola DN `cn={0},o=users`, sekunder `cn={0},o=jkt`, identitas `badgeNumber`, auto-provision, role bawaan `USER`). Nonaktif pada profil `h2` (auth LOKAL). | `application-elldev.properties`, `-prod`, `-h2` | ✅ |
| Identitas penguploader | Selalu dari `SecurityContext`, bukan field form. Portal lama disebut "badge-only auth" (nomor badge dikirim sebagai field form dan dipercaya) | Javadoc `KpiAccessService` | ✅ |
| Batas unggah/hapus per unit kerja | `canUpload`/`canDelete` = ADMIN/SYSADM atau ACL `KPI_ACL_TARGET_T` (aksi `UPLOAD`/`DELETE`); ditegakkan di server pada `POST /doc/upload` dan `POST /doc/delete`, penolakan dicatat di audit (`DENIED/NO_ACL`) | `KpiAccessService`, `KpiDocActionController` | ✅ |
| Hapus dokumen | **Soft delete** (`STATUS='D'`) dengan arsip versi di `KPI_DOC_HISTORY_T`; hanya PIC pemilik unit kerja atau admin | `KpiDocService.softDeleteDoc`, `KpiDocActionController` | ✅ |
| Permukaan publik | Chain `@Order(1)`: `/`, `/dashboard`, `/dashboard-public`, `/dashboard/doc/**`, `/api/kpi/file` — semua GET, `permitAll`. Selain itu (`/upload`, `/doc/**`, `/admin/**`, semua POST) wajib login. | `KpiPublicSecurityConfig` | ✅ |
| Validasi unggah | Hanya PDF (magic bytes), maks 30 MB (pesan), label periode diturunkan di server | `KpiDocActionController` | ✅ |
| Rute | `/dashboard` (+tab), `/capaian` + `/capaian/save`, `/upload`, `/doc/upload`, `/doc/delete`, `/pic-request` (GET/POST) + `/pic-request/ack`, `/admin/request` (+`/approve`, `/reject`), `/admin/pic` (+`/search`, `/assign`, `/revoke`, `/revoke-bulk`), `/api/kpi/file`, `/dashboard/doc/{id}` | `grep Mapping` pada `controller/` | ✅ |
| Status Request PIC | `PENDING` / `APPROVED` / `REJECTED` (CHECK constraint); tabel `KPI_PIC_REQUEST_T` + detail `KPI_PIC_REQUEST_D_T` | `sql/03_kpi_pic_request.sql` | ✅ |
| Pelepasan PIC | Admin: `/admin/pic/revoke` dan `/revoke-bulk` | `KpiAdminPicController` | ✅ |
| Pencarian karyawan untuk PIC | Admin mencari dari `KPI_HR_EMPLOYEE_T` (snapshot HR) | commit `e75b15f`, `02b05c4` | ✅ |
| Rollover tahun | Job Quartz harian `KpiYearRolloverJob`: menyalin `KPI_TARGET_T` + ACL aktif ke tahun berjalan; **tidak** menyalin dokumen; idempoten | Javadoc + kode, `sql/06_kpi_year_rollover_schedule.sql` | ✅ |
| Viewer dokumen | `kpi-viewer.js`: mode `modal` dan `drawer` (sidebar), pilihan disimpan di `localStorage`, tombol lebar modal; PDF.js | `kpi-viewer.js` baris 4, 48, 265–326 | ✅ |
| Capaian | `KPI_CAPAIAN_T`: capaian TW1–TW4 `NUMBER(5,2)` + tanggal Performance Dialogue per unit kerja, diisi manual oleh PIC; TW4 dan >100% didukung (commit `375d54e`) | `sql/14_kpi_capaian.sql`, `16_kpi_capaian_tw4.sql` | ✅ |
| Perhitungan otomatis | Tidak ada; nilai capaian **diinput manual** (sesuai brief) | `KpiCapaianService`/`save` | ✅ |

## 3. Basis data

| Fakta | Nilai | Cara verifikasi | Status |
|---|---|---|---|
| Tabel pada skema lokal H2 | 28 tabel dasar + 7 view | `INFORMATION_SCHEMA` pada snapshot `kpi.mv.db.clean` (LFS, 570 MB, berhasil ditarik) | ✅ |
| Tabel KPI inti | `KPI_YEAR_T, KPI_TARGET_T, KPI_ACL_USER_T, KPI_ACL_TARGET_T, KPI_AUDIT_LOG_T, KPI_DOC_T, KPI_DOC_HISTORY_T, KPI_HR_EMPLOYEE_T, KPI_PIC_REQUEST_T, KPI_PIC_REQUEST_D_T, KPI_POSITION_ACL_T, KPI_SCHEMA_HISTORY, KPI_CAPAIAN_T` (13) + 15 tabel `APP_*` platform | `local/sql-h2/01_h2_schema.sql` | ✅ |
| Tabel/skrip baru oleh penulis | `KPI_PIC_REQUEST_T`, `KPI_PIC_REQUEST_D_T` (skrip 03), `KPI_CAPAIAN_T` (14, 16) + halaman/menu (04), rollover (06), migrasi 15/17 | `sql/README.md`, `sql/DATABASE.md` bagian 3 | ✅ |
| Data demo H2 | `KPI_DOC_T` 466 (A 463, D 3) · `APP_FILE` 463 · `KPI_DOC_HISTORY_T` 104 · `KPI_HR_EMPLOYEE_T` 577 · `KPI_ACL_TARGET_T` 511 · `KPI_CAPAIAN_T` 10 · `KPI_PIC_REQUEST_T` 0 · `KPI_TARGET_T` 2022→51, 2023→52, 2024→51, 2025→54, 2026→54 (total 262) · `APP_USER`: admin, sysadm, presdir, user, pic | Kueri langsung H2 2.3.232 pada salinan snapshot | ✅ |
| Data portal lama saat disalin (3 Sep 2026) | `KPI_DOC_T` 506 (A 426/D 80), `KPI_TARGET_T` 242, `KPI_ACL_TARGET_T` 483, `KPI_AUDIT_LOG_T` 414, `APP_FILE` 2011 baris/2196 MB (497 milik KPI), PIC 26 | `sql/DATABASE.md` §3–4 (dokumen penulis, bukan kueri ulang) | ✅ (catatan: snapshot berbeda dari H2 lokal) |
| Database lama | Oracle 11g XE 11.2.0.2.0, `10.10.1.187:1521/XE`, schema bersama `BADAK_UTIL` (juga `MG_*`, `SPARK_*`, `SHEQ_*`) | `sql/DATABASE.md` §1 | ✅ |
| Database baru | Oracle 19c EE `10.10.214.48:1521/ELLDEV`, schema khusus `KPI`, tablespace `KPI_DATA` + `KPI_LOB` | idem | ✅ |
| Rilis ELLPRD | **Disiapkan, belum dijalankan** | `sql/README.md` baris 148 | ✅ (jadi bagian Batasan) |
| Index buatan pada skema | 23 pernyataan CREATE INDEX (termasuk 5 index berbasis fungsi/ekspresi: LOWER, CASE, UPPER ×2, CASE) pada `sql/11_elldev_schema.sql` | `grep CREATE INDEX` | ✅ |

## 4. Konflik brief vs kode (butuh keputusan di Gate A)

| # | Klaim brief | Temuan | Usulan |
|---|---|---|---|
| K1 | Memakai **Hibernate ORM** | Kode KPI memakai **Spring `JdbcTemplate`** (pola DAO); Hibernate hanya hadir via starter JPA untuk entitas platform | Tulis jujur: "Spring Data JPA/Hibernate disediakan skeleton untuk lapisan platform; akses data KPI memakai JdbcTemplate agar SQL Oracle eksplisit." Bila ingin klaim ORM, kode harus dimigrasi (di luar lingkup) |
| K2 | Aplikasi lama **PHP native**, penyimpanan **lokal di server, belum ada database** | Dokumen penulis sendiri menyebut portal lama **8117 berupa WAR** dengan **database Oracle XE (`BADAK_UTIL`), dokumen sebagai BLOB di `APP_FILE` (2196 MB)**; komentar kode menyebut "hybrid kpi_db.py" (Python). | Pastikan ke penulis: apa kondisi 8117 sebenarnya? Naskah memakai versi yang bisa dibuktikan; bila klaim PHP/penyimpanan lokal berasal dari "KPI di portal" (modul di portal utama, berbeda dari 8117), butuh bukti/keterangan tertulis |
| K3 | Tidak bisa hapus setelah unggah (harus drop database) | Data lama memuat 80 dokumen `STATUS='D'` dan 85 riwayat `HIST_ACTION='D'`, jadi penghapusan pernah terjadi di sistem lama | Klarifikasi: apakah penghapusan hanya bisa oleh admin/DBA? Tulis sebagai keterangan pengguna sampai ada bukti |
| K4 | "Pemakaian template/skeleton" | Terbukti: parent `skeleton`, pustaka `platform` | ✅ tanpa konflik |
| K5 | Terbuka bagi semua pengguna WiFi kantor, siapa saja bisa unggah | Terbukti sebagian: portal lama "badge-only auth" (nomor badge dari form dipercaya) | Tulis dengan bukti Javadoc `KpiAccessService` + keterangan pengguna |
| K6 | Hapus-oleh-PIC-sendiri | Terbukti (`canDelete`) | ✅ |
| K7 | Perhitungan KPI manual saat ini; aplikasi baru "tab perhitungan, input manual" | Terbukti: tab Capaian, input manual; tidak ada perhitungan otomatis | ✅ |
| K8 | Jumlah kontributor | `umrhkm` 4 commit (LDAP config, WebLogic compat, 2 merge) | atribusi apa adanya |

## 5. Kronologi git (34 commit sebelum commit prompt, 1 Sep – 7 Des 2026)

Penulis: `belva`/`Belva`/`belpythons` (30 commit termasuk merge), `umrhkm` (4), `Claude` (1, commit prompt ini).
Baris: ±438.746 sisipan / 32.396 hapusan (termasuk berkas biner/log/vendor PDF.js, jangan dikutip sebagai ukuran kode).

| Tanggal | Isi | Commit |
|---|---|---|
| 1 Sep | Initial commit KPI Portal (Spring Boot WAR + platform) | `8662239`, `8900d5c`, `1f5c924`, `6f0f7ce`, `fc6864c` |
| 3 Sep | Ganti portal WAR 8117 dengan aplikasi Spring Boot JAR; README+CONTRIBUTING; pindah schema/data ke `kpi@ELLDEV` lewat JDBC | `70d2dde`, `e8e3c94`, `a53c23e`, `6ff372f` |
| 7 Sep | Perbaikan pembukaan PDF viewer | `fd5a788`, `bd9a140` |
| 8 Sep | Login LDAP; modul admin PIC Management + pencarian LDAP; job Quartz rollover; satukan DB ke ELLDEV + ERD | `0fe8b22`, `e75b15f`, `c6783c6`, `02b05c4`, `e60db78`; `umrhkm`: `f712394`, `29ab087` |
| 9 Sep | Dashboard KPI publik, landing page, navbar bermasthead; logout ke dashboard | `807aaa5`, `38ef555`, `8feb340`, `0d3a9c6` |
| 10–11 Sep | Modul pelaporan capaian + tab dashboard; filter tahun; perbaikan preview PDF | `e48d947`, `fc2fb22`, `201733a` |
| 15 Sep | Salin PIC ke tahun baru saat rollover; skrip deploy gap ELLDEV | `c948cb0`, `0ab32f1` |
| 23 Sep | Unit level MAIN (direktorat) pada manajemen & pengajuan PIC | `a308271` |
| 25 Sep | TW IV & persentase >100%; perbaikan BLOB & query TW4; pohon hierarki dashboard; scroll tetap & tombol request PIC | `375d54e`, `0c1c454`, `242155f`, `9a2e5ce` |
| 29 Sep | Migrasi sub-section Reactivation Project | `7f016e9` |
| 6–7 Des | Setup H2 offline dengan data produksi, upgrade Spring Boot 3, migrasi lengkap | `8c20661` |

> Catatan jujur: `8c20661` (7 Des) berautor `belpythons` dan mengubah banyak berkas (DDL_*.sql, `INSERT_TABLE.sql`, log) — DDL_*/INSERT_* di akar repo **bukan** bagian KPI (perlu diperiksa sebelum dikutip). Selisih tanggal 1 Sep vs awal KP (3 Agu) menunjukkan Agu belum menghasilkan commit di repo ini — samakan narasi fase dengan SES.

## 6. Hal yang belum terverifikasi di lingkungan lokal (non-H2)

| Hal | Alasan |
|---|---|
| Kondisi portal lama (8117, portal utama) | Hanya dari jaringan kantor; sumber = keterangan pengguna & dokumen penulis |
| Pengukuran waktu muat, jumlah pengguna | Tidak ada pengukuran di repo; tidak boleh dikarang |
| Oracle 19c penuh, LDAP perusahaan, Quartz 01.00 | Lingkungan lokal memakai H2 (`MODE=Oracle`) dengan 2 FK (dari 7 FK Oracle) dan autentikasi lokal |

## 7. Tambahan (Fase penulisan & verifikasi lanjutan — 7 Des 2026)
| Fakta | Nilai | Sumber |
|---|---|---|
| Aplikasi baru meniru `pic.html` portal 8117 persis | Javadoc kode KPI menyebut tampilan setara portal 8117 | Javadoc (K2/K5) |
| Rollover | Menyalin `KPI_TARGET_T` dan ACL `ACTIVE='Y'`, tidak menyalin `KPI_DOC_T`; idempoten | `KpiYearRolloverJob` |
| `aclCan` | Mensyaratkan `ACTIVE='Y'`, kolom dari daftar putih | `KpiDao` |
| Pemeriksaan data H2 | Slot ganda 0, yatim 0, ACL 511 aktif/0 nonaktif, 24 PIC unik, capaian >100: 9 dari 10, audit 231, riwayat U 100 / D 4 | `cek_data_h2.sql` |
| Lingkungan build & uji | OpenJDK `25.0.2` (`temurin25-jdk`), Apache Maven `3.9.16`, `com.badaklng:platform:2.0.0` di `~/.m2` | `java -version`, `mvn -version` |
| Kompilasi & uji JUnit 5 | `mvn -Ph2 clean compile` (sukses); `mvn -Ph2 test`: **13 lulus, 0 gagal, 0 galat, 0 dilewati** (13,32 s; total 24,794 s) | `bukti/mvn-test.txt` |
| Uji rute HTTP aplikasi berjalan | `GET /dashboard` & `/login` = 200; `/` -> 302; rute tulis tanpa login -> 302 `/login`; `POST /doc/upload` non-PIC = 403; `GET /admin/pic` non-admin = 403 | `bukti/uji-rute.txt` |
| Tangkapan layar aplikasi | 15 tangkapan layar Playwright (`1366x768` skala 2, `390x844`, galat `403`); PII & nama berkas disamarkan Pillow | `tangkap_layar.js`, `gambar/ss-*.png` |
| Pustaka jurnal *open access* | 18 terverifikasi (`is_oa = true` di OpenAlex + Crossref + `periksa_sitasi.py` 0 galat; 2 entri tertutup sebelumnya diganti) | `bukti/periksa-sitasi.txt`, `referensi/terverifikasi.json` |
| Kepatuhan & halaman PDF | `cek_kepatuhan.py`: **37/37 lulus**; Word PDF: **135 halaman** (58 gambar, 21 tabel, 9 modul program, 3 `[BUTUH INPUT]`) | `bukti/cek-kepatuhan.txt` |
