# BAB IV HASIL DAN KEGIATAN KERJA PRAKTEK

## 4.1 Deskripsi Kegiatan

Penulis ditempatkan pada Information Technology Section, Business Support Department, PT Badak NGL, dengan bidang pekerjaan *Web Programmer*. Pekerjaan diarahkan oleh Pembimbing Lapangan melalui penugasan harian dan koordinasi bersama tim pemilik sistem. Seluruh pengembangan dikerjakan pada komputer kerja yang sudah terdaftar pada jaringan perusahaan, dan basis kode awal aplikasi telah tersedia pada repositori sebelum penulis mencatat kontribusi.

Kronologi pada Tabel 4.1 disusun dari riwayat komit repositori (`git log`), bukan dari ingatan. Tabel ini memperlihatkan siapa yang mengerjakan tiap bagian; bagian yang dikerjakan rekan tim ditandai apa adanya.

Tabel 4.1. Kronologi pekerjaan berdasarkan riwayat komit

| **Tanggal (2026)** | **Pekerjaan** | **Pelaksana** |
|------------------------------|------------------------------------------------------------------------------------------|------------------------------|
| 1 September | Komit awal aplikasi Spring Boot dan pustaka *platform* | Penulis |
| 3 September | Mengganti portal WAR lama dengan aplikasi Spring Boot; pemindahan skema dan data ke skema khusus pada Oracle 19c lewat JDBC | Penulis |
| 7 September | Perbaikan pembukaan penampil PDF | Penulis |
| 8 September | Login LDAP; modul PIC Management dengan pencarian karyawan; job Quartz pergantian tahun; penyatuan basis data pada ELLDEV beserta ERD | Penulis |
| 8 September | Pengaturan koneksi LDAP dan kompatibilitas peladen aplikasi (2 komit perubahan dan 2 komit penggabungan) | Rekan tim |
| 9 September | Dashboard KPI publik, halaman awal, navigasi, dan alihan setelah keluar | Penulis |
| 10-11 September | Modul capaian dan tab capaian pada dashboard; filter tahun; perbaikan pratinjau PDF | Penulis |
| 15 September | Penyalinan PIC ke tahun baru saat pergantian tahun; skrip penyiapan ELLDEV | Penulis |
| 23 September | Tingkat unit MAIN (direktorat) pada manajemen dan pengajuan PIC | Penulis |
| 25 September | Capaian triwulan IV dan persentase di atas 100; pohon hierarki dashboard; perbaikan *BLOB*; tombol pengajuan PIC | Penulis |
| 29 September | Migrasi sub-seksi Reactivation Project | Penulis |
| 6-7 Desember | Penyiapan basis data H2 lokal berisi salinan data, peningkatan ke Spring Boot 3, dan migrasi lengkap | Penulis |

Dari 34 komit pada repositori sampai penyusunan laporan, 30 komit berasal dari penulis (termasuk penggabungan) dan 4 komit dari rekan tim `umrhkm`. Dua komit terakhir bertanggal 6 dan 7 Desember 2026, yaitu setelah periode Kerja Praktek berakhir pada 30 November 2026. [BUTUH INPUT: konfirmasi penulis apakah komit bertanggal Desember dicantumkan sebagai pekerjaan Kerja Praktek atau pekerjaan lanjutan setelah periode.]

## 4.2 Hasil Kegiatan

### 4.2.1 Analisis Keadaan Awal

Keadaan awal aplikasi KPI dirangkum pada Tabel 4.2. Kolom bukti membedakan temuan yang dapat ditelusuri ke dokumen atau kode dari temuan yang hanya bersumber dari keterangan pengguna.

Tabel 4.2. Keterbatasan aplikasi KPI awal dan bukti pendukungnya

| **No** | **Keterbatasan** | **Sumber** | **Status bukti** |
|------------|------------------------------------------------------------|------------------------------------------------------------------------------------------|------------------------------------------|
| a | Terikat penuh pada portal | Keterangan pengguna | Keterangan |
| b | Belum sesuai standar tim IT | Keterangan pengguna; kode baru memakai kerangka `skeleton` dan pustaka `platform` | Sebagian terbukti |
| c | Akses terbuka dan tidak dapat menghapus | Javadoc `KpiAccessService`: portal lama menerima nomor *badge* dari isian formulir; data lama memuat 80 dokumen berstatus terhapus | Sebagian terbukti |
| d | Riwayat antartahun tidak konsisten | Keterangan pengguna | Keterangan |
| e | Capaian dihitung manual, penyimpanan lokal tanpa basis data | Keterangan pengguna | Keterangan |
| f | Dokumen dibuka di halaman baru | Keterangan pengguna | Keterangan |

Dua temuan perlu dijelaskan karena tidak sepenuhnya selaras dengan dokumentasi penulis sendiri. Pertama, dokumen `sql/DATABASE.md` menyebut portal lama yang berjalan pada alamat 8117 berupa berkas WAR dengan basis data Oracle XE 11g pada skema bersama `BADAK_UTIL`, tempat dokumen disimpan sebagai *BLOB* pada tabel `APP_FILE` (506 dokumen, 80 di antaranya berstatus terhapus, ±2,2 GB pada tanggal 3 September 2026). Hal ini berbeda dari keterangan bahwa penyimpanan aplikasi lama berada di berkas lokal tanpa basis data. Kedua, keterangan bahwa dokumen tidak dapat dihapus berbeda dari adanya 80 dokumen berstatus terhapus pada data lama. Laporan ini tidak menyimpulkan mana yang benar; kemungkinan keterangan pengguna merujuk pada modul KPI pada portal utama yang berbeda dari portal pada alamat 8117. [BUTUH INPUT: penjelasan penulis tentang aplikasi KPI yang dimaksud (modul portal utama atau portal 8117), bukti kondisi (tangkapan layar atau dokumen), dan siapa yang dapat menghapus dokumen pada aplikasi lama.]

Komentar pada kode `KpiAccessService` juga menerangkan perilaku portal lama pada saat tertentu: aplikasi lama menerima nomor *badge* sebagai isian formulir dan memercayainya (*badge-only auth*), sedangkan pada aplikasi baru identitas pengunggah selalu diambil dari sesi pengguna yang sudah terautentikasi, bukan dari isian formulir.

### 4.2.2 Perancangan Sistem

#### Arsitektur

Gambar 4.1 membandingkan arsitektur sebelum dan sesudah. Sisi "sebelum" hanya memuat unsur yang tertulis pada dokumentasi penulis dan keterangan pengguna; sisi "sesudah" digambar dari kode. KPI Portal berjalan sebagai aplikasi Spring Boot mandiri dengan peladen aplikasi tertanam, memakai pustaka *platform* untuk layanan bersama, basis data Oracle 19c dengan skema khusus `KPI` pada instance ELLDEV, dan direktori LDAP perusahaan untuk autentikasi.

![](gambar/arsitektur-sebelum-sesudah.png#putar)

Gambar 4.1. Arsitektur KPI Portal sebelum dan sesudah (Disusun penulis dari dokumentasi dan kode program)

Aplikasi terdiri atas sembilan *controller*, tiga belas *service*, tujuh kelas model, dua kelas repositori, satu kelas penjadwal, dan enam kelas konfigurasi dengan total sekitar 5.531 baris Java pada paket `com.badaklng.kpi`.

#### Diagram Aliran Data

Diagram konteks (DFD level 0) pada Gambar 4.2 memperlihatkan satu proses, KPI Portal, dan enam entitas luar: publik, karyawan atau PIC, administrator, LDAP, data karyawan HR, dan penjadwal Quartz.

![](gambar/dfd-0-konteks.png#putar)

Gambar 4.2. DFD level 0: diagram konteks KPI Portal (Disusun penulis)

DFD level 1 pada Gambar 4.3 menguraikan tujuh proses: autentikasi dan otorisasi, penampilan dashboard dan dokumen, pengelolaan dokumen, pengelolaan capaian, pengajuan dan keputusan PIC, pengelolaan penanggungan oleh administrator, serta pergantian tahun. Delapan penyimpanan data dirujuk pada diagram dengan kode D1 sampai D8.

![](gambar/dfd-1-sistem.png#putar)

Gambar 4.3. DFD level 1: proses utama KPI Portal (Disusun penulis)

#### Use Case

Gambar 4.4 memuat empat aktor manusia (publik, karyawan, PIC, administrator) dan dua aktor sistem (LDAP dan Quartz). Publik hanya dapat membaca dashboard dan dokumen; seluruh penulisan memerlukan sesi login.

![](gambar/uc-ikhtisar.png#9)

Gambar 4.4. *Use case diagram* KPI Portal (Disusun penulis)

#### Flow of Document

Perjalanan dokumen pada tiap alur disusun sebagai diagram berlajur pihak. Gambar 4.5 menunjukkan publik membuka dashboard dan mempratinjau dokumen.

![](gambar/fod-7-lihat.png#putar)

Gambar 4.5. *Flow of document*: melihat dashboard dan dokumen (Disusun penulis)

Gambar 4.6 menunjukkan unggah dokumen oleh PIC. Pemeriksaan hak (`canUpload`) dilakukan sebelum validasi berkas, dan penolakan dicatat pada audit.

![](gambar/fod-1-unggah.png#putar)

Gambar 4.6. *Flow of document*: unggah dokumen KPI (Disusun penulis)

Gambar 4.7 menunjukkan penghapusan dokumen. Penghapusan bersifat *soft delete*: dokumen ditandai terhapus dan isinya diarsipkan.

![](gambar/fod-2-hapus.png#putar)

Gambar 4.7. *Flow of document*: hapus dokumen KPI (Disusun penulis)

Gambar 4.8 menunjukkan pengajuan penanggungan oleh karyawan sampai disetujui atau ditolak administrator.

![](gambar/fod-3-request-pic.png#putar)

Gambar 4.8. *Flow of document*: Request PIC (Disusun penulis)

Gambar 4.9 menunjukkan penambahan dan pelepasan PIC oleh administrator. Pelepasan mengubah kolom `ACTIVE` menjadi `N` pada semua tahun dan tidak menghapus baris.

![](gambar/fod-4-kelola-pic.png#putar)

Gambar 4.9. *Flow of document*: kelola dan lepas PIC (Disusun penulis)

Gambar 4.10 menunjukkan pengisian capaian triwulan dan Gambar 4.11 menunjukkan pergantian tahun oleh Quartz.

![](gambar/fod-5-capaian.png#putar)

Gambar 4.10. *Flow of document*: pengisian capaian triwulan (Disusun penulis)

![](gambar/fod-6-rollover.png#putar)

Gambar 4.11. *Flow of document*: pergantian tahun otomatis (Disusun penulis)

#### Diagram Status

Gambar 4.12 merangkum tiga siklus status: ajuan PIC (`PENDING`, `APPROVED`, `REJECTED`), dokumen (`A` dan `D`), dan penanggungan (`ACTIVE` Y dan N).

![](gambar/status-diagram.png#putar)

Gambar 4.12. Diagram status ajuan PIC, dokumen, dan penanggungan (Disusun penulis)

#### Perancangan Basis Data

Skema dibaca dari skrip DDL pada direktori `sql/` dan dari salinan data H2. Skema terdiri atas 13 tabel `KPI_*` dan 15 tabel `APP_*` milik pustaka *platform*, total 28 tabel ditambah 7 *view*. Penulis menambahkan tiga tabel: `KPI_PIC_REQUEST_T` dan `KPI_PIC_REQUEST_D_T` (skrip `sql/03`), serta `KPI_CAPAIAN_T` (skrip `sql/14` dan `sql/16`). Gambar 4.13 memetakan kelompok tabel, dan Gambar 4.14 sampai 4.17 menampilkan tiap kelompok beserta kolom, kunci primer, dan kunci asing yang diambil dari DDL.

![](gambar/erd-0-peta.png#putar)

Gambar 4.13. Peta kelompok tabel skema KPI (Disusun penulis dari skrip DDL)

![](gambar/erd-1-target-dokumen.png#putar)

Gambar 4.14. ERD target, dokumen, dan riwayat dokumen (Disusun penulis dari skrip DDL)

![](gambar/erd-2-pic-capaian.png#putar)

Gambar 4.15. ERD hak PIC, capaian, dan data karyawan (Disusun penulis dari skrip DDL)

![](gambar/erd-3-pengajuan-pic.png#putar)

Gambar 4.16. ERD pengajuan PIC (Disusun penulis dari skrip DDL)

![](gambar/erd-4-audit-platform.png#putar)

Gambar 4.17. ERD audit KPI dan tabel platform (Disusun penulis dari skrip DDL)

Beberapa keputusan rancangan yang tercatat pada skrip: kolom `KPI_DOC_T` dijaga unik pada pasangan tahun, unit kerja, dan indeks periode sehingga hanya ada satu dokumen aktif per periode; tabel pengajuan PIC sengaja tidak memiliki kunci asing ke `KPI_TARGET_T` karena pengajuan berlaku lintas tahun; dan tabel `KPI_YEAR_T` tidak direferensikan oleh kunci asing mana pun maupun dibaca kode.

### 4.2.3 Implementasi Basis Data

Basis data lama berada pada Oracle 11g XE (11.2.0.2.0) dengan skema bersama `BADAK_UTIL` yang juga memuat tabel aplikasi lain. Basis data baru berada pada Oracle 19c Enterprise Edition pada instance ELLDEV dengan skema khusus `KPI` dan dua *tablespace* (`KPI_DATA` dan `KPI_LOB`). Nama tabel `KPI_*` pada kedua basis data identik; yang berubah hanya instance dan skema, sehingga ERD sebelum pemindahan tidak digambar terpisah.

Pemindahan dilakukan lewat program bantu `SyncElldev.java` yang membaca basis data lama dan menyalin skema serta data ke ELLDEV, ditambah skrip SQL bernomor `sql/00` sampai `sql/17` untuk perubahan lanjutan (tabel pengajuan PIC, halaman dan menu, jadwal pergantian tahun, tabel capaian, dan migrasi data). Rilis ke lingkungan produksi (ELLPRD) sudah disiapkan pada dokumentasi tetapi belum dijalankan.

Untuk pengembangan tanpa jaringan perusahaan, penulis menyiapkan basis data H2 dalam mode kompatibilitas Oracle berisi salinan data. Tabel 4.3 memuat isi salinan tersebut berdasarkan kueri langsung pada H2.

Tabel 4.3. Isi salinan data pada basis data H2 lokal

| **Tabel** | **Jumlah baris** | **Keterangan** |
|---------------------------------------------|------------------------------|------------------------------------------------------------|
| `KPI_DOC_T` | 466 | 463 aktif, 3 terhapus |
| `KPI_DOC_HISTORY_T` | 104 | 100 diganti, 4 dihapus |
| `KPI_TARGET_T` | 262 | tahun 2022-2026 |
| `KPI_ACL_TARGET_T` | 511 | semua aktif |
| `KPI_HR_EMPLOYEE_T` | 577 | salinan data karyawan |
| `KPI_CAPAIAN_T` | 10 | 9 memuat nilai di atas 100 |
| `KPI_AUDIT_LOG_T` | 231 | jejak unggah, hapus, capaian |
| `KPI_PIC_REQUEST_T` | 0 | belum ada pengajuan |

Data aplikasi lama pada tanggal 3 September 2026 sebagaimana dicatat `sql/DATABASE.md` berbeda dari salinan H2 (misalnya 506 dokumen dengan 80 terhapus dan 242 target); angka tersebut dikutip sebagai catatan penulis, bukan hasil kueri ulang.

### 4.2.4 Implementasi Aplikasi Web

Tabel 4.4 mendaftar rute yang dilayani aplikasi, hasil pembacaan anotasi pemetaan pada paket `controller`.

Tabel 4.4. Rute utama KPI Portal

| **Rute** | **Akses** | **Fungsi** |
|------------------------------------------------------------------|------------------------------|------------------------------------------------------------|
| `/`, `/dashboard`, `/dashboard-public` | Publik (GET) | Halaman awal, katalog, tab capaian |
| `/dashboard/doc/{id}`, `/api/kpi/file` | Publik (GET) | Pratinjau dan berkas dokumen |
| `/upload`, `/doc/upload`, `/doc/delete` | Login | Unggah dan hapus dokumen |
| `/capaian`, `/capaian/save` | Login | Pengisian capaian triwulan |
| `/pic-request`, `/pic-request/ack` | Login | Pengajuan PIC dan konfirmasi |
| `/admin/request` (+ setujui, tolak) | Administrator | Keputusan pengajuan PIC |
| `/admin/pic` (+ cari, tambah, cabut) | Administrator | Penanggungan PIC |

#### Autentikasi dan Batas Hak Akses

Profil `elldev` dan `prod` mengaktifkan LDAP dengan server utama dan cadangan, pola DN pengguna `cn={0},o=users` dengan pola sekunder, identitas berupa nomor *badge*, penyediaan akun otomatis pada login pertama, dan peran bawaan `USER`. Profil `h2` mematikan LDAP dan memakai autentikasi lokal agar dapat dijalankan tanpa jaringan perusahaan. Permukaan publik dipisah pada rantai keamanan tersendiri berurutan pertama (Modul Program 4.1), seluruhnya berupa permintaan GET tanpa titik tulis; semua rute lain jatuh pada rantai kedua yang mewajibkan sesi.

```java
@Bean
@Order(1)
SecurityFilterChain publicDashboardSecurityFilterChain(HttpSecurity http) throws Exception {
    http.securityMatcher("/", "/dashboard", "/dashboard-public",
                         "/dashboard/doc/**", "/api/kpi/file")
        .headers(h -> h.frameOptions(f -> f.sameOrigin()))
        .authorizeHttpRequests(a -> a.anyRequest().permitAll());
    return http.build();
}
```

Modul Program 4.1. Rantai keamanan publik (`KpiPublicSecurityConfig`)

Hak unggah dan hapus diputuskan pada `KpiAccessService`, ditegakkan di sisi peladen, bukan di tampilan (Modul Program 4.2). Administrator (`ADMIN`/`SYSADM`) lolos dari pembatasan; pengguna lain harus memiliki baris aktif pada `KPI_ACL_TARGET_T` untuk unit kerja dan tahun yang dimaksud.

```java
public boolean canUpload(String targetName, int year) {
    return isAdmin() || dao.aclCan(currentUsername(), year, targetName, "UPLOAD");
}

public boolean canDelete(String targetName, int year) {
    return isAdmin() || dao.aclCan(currentUsername(), year, targetName, "DELETE");
}
```

Modul Program 4.2. Pemeriksaan hak unggah dan hapus (`KpiAccessService`)

Pada `KpiDao.aclCan`, nama kolom diambil dari daftar putih (`CAN_UPLOAD` atau `CAN_DELETE`) dan nilai lain dari parameter terikat; kueri mensyaratkan `ACTIVE = 'Y'`. Pengunggahan hanya menerima berkas PDF yang diperiksa melalui *magic bytes* dengan batas 30 MB, label periode diturunkan di sisi peladen, dan setiap percobaan, termasuk yang ditolak (`DENIED/NO_ACL`), ditulis pada `KPI_AUDIT_LOG_T`.

[BUTUH INPUT: tangkapan layar halaman login (`gambar/ss-login.png`) dari aplikasi yang berjalan.]

![](gambar/ss-login.png#8)

Gambar 4.18. Halaman login (Tangkapan layar penulis)

#### Dashboard Publik dan Katalog Dokumen

Dashboard menampilkan pohon unit kerja bertingkat (direktorat, departemen, seksi) beserta slot dokumen per periode dan dapat dibuka tanpa login. Pemilihan tahun dan tab dokumen atau capaian tersedia pada satu halaman. Pada data lokal tahun 2026, tingkat `MAIN`, `SUB`, dan `SECTION` masing-masing 5, 14, dan 35 baris.

[BUTUH INPUT: tangkapan layar dashboard publik dan pohon hierarki (`gambar/ss-dashboard-publik.png`, `gambar/ss-dashboard-pohon.png`) dari aplikasi yang berjalan, dengan nama dokumen dan nama karyawan disamarkan.]

![](gambar/ss-dashboard-publik.png)

Gambar 4.19. Halaman awal dan katalog dokumen (Tangkapan layar penulis)

![](gambar/ss-dashboard-pohon.png)

Gambar 4.20. Pohon hierarki unit kerja pada dashboard (Tangkapan layar penulis)

#### Penampil Dokumen: Modal dan Panel Samping

Modul `kpi-viewer.js` membuka dokumen dengan PDF.js pada jendela modal dan menyediakan mode panel samping (*drawer*) serta pengaturan lebar modal. Pilihan mode disimpan pada penyimpanan lokal peramban sehingga bertahan antarkunjungan. Dengan demikian peninjau dapat berpindah dari satu dokumen ke dokumen lain tanpa membuka halaman peramban baru.

[BUTUH INPUT: tangkapan layar penampil modal dan panel samping (`gambar/ss-viewer-modal.png`, `gambar/ss-viewer-sidebar.png`).]

![](gambar/ss-viewer-modal.png)

Gambar 4.21. Penampil dokumen mode modal (Tangkapan layar penulis)

![](gambar/ss-viewer-sidebar.png)

Gambar 4.22. Penampil dokumen mode panel samping (Tangkapan layar penulis)

#### Unggah dan Hapus per PIC

Halaman unggah hanya menawarkan unit kerja yang menjadi tanggung jawab penggunanya, dan peladen menolak permintaan di luar hak tersebut walaupun formulir dimanipulasi. Penghapusan menandai dokumen berstatus `D` dan mengarsipkan isinya ke `KPI_DOC_HISTORY_T`; penghapusan tidak menghilangkan baris.

[BUTUH INPUT: tangkapan layar unggah, tombol hapus, dan penolakan bagi non-PIC (`gambar/ss-upload.png`, `gambar/ss-hapus.png`, `gambar/ss-upload-ditolak.png`).]

![](gambar/ss-upload.png)

Gambar 4.23. Halaman unggah dokumen (Tangkapan layar penulis)

![](gambar/ss-upload-ditolak.png)

Gambar 4.24. Penolakan unggah bagi pengguna tanpa hak (Tangkapan layar penulis)

#### Capaian Triwulan

Halaman capaian menampilkan baris unit kerja milik pengguna (administrator melihat semua unit aktif), dengan isian capaian TW1 sampai TW4 dan tanggal *Performance Dialogue* per triwulan. Nilai dimasukkan manual; kolom kosong disimpan sebagai kosong dan tampil sebagai tanda hubung pada dashboard. Nilai di atas 100 persen diterima, dan pada salinan data lokal 9 dari 10 baris capaian memuat nilai seperti itu. Penyimpanan memakai pembaruan lalu penyisipan bila baris belum ada (Modul Program 4.3), dan perubahan dicatat pada audit.

```java
public void upsertCapaian(KpiCapaian c) {
    int updated = jdbc.update(
        "UPDATE KPI_CAPAIAN_T SET CAPAIAN_TW1 = ?, CAPAIAN_TW2 = ?, "
      + "CAPAIAN_TW3 = ?, CAPAIAN_TW4 = ?, ... UPDATED_DATE = SYSDATE "
      + "WHERE KPI_YEAR = ? AND TARGET_NAME = ?", ...);
    if (updated == 0) {
        jdbc.update("INSERT INTO KPI_CAPAIAN_T (...) VALUES (...)", ...);
    }
}
```

Modul Program 4.3. Penyimpanan capaian (`KpiDao.upsertCapaian`, diringkas)

[BUTUH INPUT: tangkapan layar tab capaian dengan nilai TW1-TW4 (`gambar/ss-capaian.png`).]

![](gambar/ss-capaian.png)

Gambar 4.25. Halaman capaian triwulan (Tangkapan layar penulis)

#### Request PIC

Karyawan yang belum memiliki unit kerja mengajukan penanggungan dengan mencentang direktorat, departemen, atau seksi. Layanan memvalidasi bahwa daftar tidak kosong, tidak ada ajuan berstatus `PENDING` untuk pengguna yang sama, dan unit dikenal. Administrator meninjau, boleh mengurangi centang tetapi tidak menambah, lalu menyetujui atau menolak dengan alasan. Persetujuan menulis hak pada `KPI_ACL_TARGET_T` untuk setiap tahun yang memuat unit tersebut. Penolakan menyimpan alasan dan menandai `NOTIFIED = 'N'` sehingga pengguna menerima *pop-up* pada login berikutnya sampai ia mengonfirmasinya.

[BUTUH INPUT: tangkapan layar formulir ajuan, daftar ajuan admin, dan *pop-up* penolakan (`gambar/ss-pic-request.png`, `gambar/ss-admin-request.png`, `gambar/ss-penolakan-popup.png`).]

![](gambar/ss-pic-request.png)

Gambar 4.26. Formulir Request PIC (Tangkapan layar penulis)

![](gambar/ss-admin-request.png)

Gambar 4.27. Daftar ajuan pada halaman administrator (Tangkapan layar penulis)

#### Pelepasan Penanggungan oleh Administrator

Halaman PIC Management menampilkan daftar PIC aktif, pencarian karyawan dari tabel data karyawan HR, penambahan (*assign*), dan pelepasan (*revoke*, termasuk pelepasan massal). Pelepasan berjalan dalam satu transaksi dan mengubah `ACTIVE` menjadi `N` pada semua tahun; baris tidak dihapus sehingga riwayat tetap ada. Pada salinan data lokal terdapat 24 pengguna dengan penanggungan aktif.

[BUTUH INPUT: tangkapan layar PIC Management (`gambar/ss-admin-pic.png`).]

![](gambar/ss-admin-pic.png)

Gambar 4.28. Halaman PIC Management (Tangkapan layar penulis)

#### Pergantian Tahun Otomatis

Job `KpiYearRolloverJob` berjalan harian lewat Quartz dan bersifat idempoten. Bila `KPI_TARGET_T` tahun berjalan belum ada, job menyalin struktur unit kerja dan penanggungan aktif dari tahun terbesar sebelumnya. Job sengaja tidak menyalin dokumen karena dokumen merupakan bukti per tahun, sehingga dokumen tahun lalu tidak tertimpa. Hal ini menjawab keterbatasan nomor 4 pada Tabel 4.2.

```java
int exists = count("SELECT COUNT(*) FROM KPI_TARGET_T WHERE KPI_YEAR = ?", currentYear);
if (exists > 0) return;                       // idempoten
Integer sourceYear = jdbc.queryForObject(
    "SELECT MAX(KPI_YEAR) FROM KPI_TARGET_T WHERE KPI_YEAR < ?", Integer.class, currentYear);
if (sourceYear == null) return;
jdbc.update("INSERT INTO KPI_TARGET_T (...) SELECT ?, TARGET_NAME, ROW_LEVEL, ... "
          + "'SCHEDULER', SYSDATE FROM KPI_TARGET_T WHERE KPI_YEAR = ?", currentYear, sourceYear);
jdbc.update("INSERT INTO KPI_ACL_TARGET_T (...) SELECT USERNAME, ?, TARGET_NAME, ... "
          + "FROM KPI_ACL_TARGET_T WHERE KPI_YEAR = ? AND ACTIVE = 'Y'", currentYear, sourceYear);
```

Modul Program 4.4. Inti pergantian tahun (`KpiYearRolloverJob`, diringkas)

### 4.2.5 Keamanan dan Audit

Tabel 4.5 merangkum kontrol keamanan yang terbukti pada kode.

Tabel 4.5. Kontrol keamanan KPI Portal

| **Kontrol** | **Penerapan** |
|------------------------------|---------------------------------------------------------------------------|
| Identitas pengguna | Diambil dari sesi terautentikasi (LDAP), bukan dari isian formulir |
| Otorisasi per unit kerja | `canUpload` dan `canDelete` dicek di peladen sebelum menulis |
| Permukaan publik | Hanya permintaan GET pada empat jalur; tanpa titik tulis |
| Validasi unggahan | Hanya PDF (magic bytes), maksimum 30 MB |
| *Soft delete* | Dokumen tidak dihapus fisik; versi lama diarsipkan |
| Jejak audit | Unggah, hapus, dan perubahan capaian, termasuk yang ditolak |
| Bingkai asal sama | Penampil PDF hanya dapat disematkan dari asal yang sama |

### 4.2.6 Pengujian

Repositori tidak memuat rangkaian uji otomatis (tidak ada direktori `src/test` maupun berkas `*Test*.java`); yang ada hanyalah `KpiPicRequestSelfCheck`, pemeriksaan diri saat aplikasi mulai, bukan uji unit. Aplikasi juga tidak dapat dibangun dan dijalankan pada lingkungan penyusunan laporan ini karena pustaka `com.badaklng:platform` 2.0.0 hanya tersedia pada repositori internal yang tidak terjangkau. Karena itu laporan ini **tidak** melaporkan uji fungsional terhadap aplikasi yang berjalan, dan tidak menyebut angka lulus atau gagal pengujian aplikasi.

Yang dijalankan adalah pemeriksaan integritas data pada salinan H2, dengan kueri yang disimpan pada `docs/laporan-kpi/cek_data_h2.sql` dan dapat diulang. Hasilnya pada Tabel 4.6.

Tabel 4.6. Hasil pemeriksaan integritas data pada salinan H2

| **Pemeriksaan** | **Hasil** | **Arti** |
|---------------------------------------------------------------------------|------------------------|---------------------------------------------------------------------------|
| Slot dokumen aktif ganda (tahun, unit, periode) | 0 | Aturan satu dokumen per slot terpenuhi |
| Dokumen tanpa unit kerja induk | 0 | Tidak ada dokumen yatim |
| Hak PIC tanpa unit kerja induk | 0 | Tidak ada hak yatim |
| Capaian tanpa unit kerja induk | 0 | Tidak ada capaian yatim |
| Dokumen aktif bukan PDF | 0 | Semua dokumen aktif bertipe PDF |
| Hak PIC berstatus aktif | 511 dari 511 | Tidak ada hak nonaktif pada salinan |

Pemeriksaan ini hanya menjamin konsistensi data salinan; ia tidak menguji perilaku aplikasi. Pengujian fungsional (unggah ditolak bagi non-PIC, hapus, pengajuan PIC, pergantian tahun) belum dijalankan dan tercatat sebagai batasan pada Subbab 4.2.8.

### 4.2.7 Pembahasan

Tabel 4.7 membandingkan keenam keterbatasan dengan solusi yang diterapkan. Kolom dukungan menyatakan apakah klaim solusi didukung kode atau data.

Tabel 4.7. Perbandingan sebelum dan sesudah

| **No** | **Sebelum** | **Sesudah** | **Dukungan** |
|------------|------------------------------------------------------------|------------------------------------------------------------------------------------------|------------------------------------------------|
| a | Terikat penuh pada portal | Aplikasi Spring Boot mandiri dengan basis data dan LDAP sendiri | Kode dan konfigurasi |
| b | Tidak sesuai standar tim IT | Kerangka `skeleton`, pustaka `platform`, Spring Boot, Oracle | Kode |
| c | Akses terbuka; tidak bisa hapus | Login LDAP, hak per unit kerja, hapus oleh PIC pemilik | Kode; belum diuji pada aplikasi berjalan |
| d | Dokumen menimpa tahun lalu | Pergantian tahun tidak menyalin dokumen | Kode; data 2022-2026 tersimpan terpisah |
| e | Capaian dihitung manual | Tab capaian dengan masukan manual, disimpan pada basis data | Kode dan data |
| f | Dokumen selalu di halaman baru | Penampil modal atau panel samping | Kode |

Dua hal perlu dicatat. Pertama, tujuan awal menyebut perhitungan capaian tetap manual demi akurasi; aplikasi menyimpan dan menampilkan hasil tanpa menghitungnya, sehingga masalah nomor e teratasi pada sisi penyimpanan dan penayangan, bukan pada sisi perhitungan. Kedua, penulis tidak memiliki pengukuran waktu muat atau jumlah pengguna sehingga laporan tidak mengklaim peningkatan performa.

### 4.2.8 Batasan

1.  **Lingkungan.** Seluruh verifikasi dilakukan pada salinan data H2 lokal. Rilis ke ELLPRD disiapkan tetapi belum dijalankan.
2.  **Pengujian aplikasi.** Tidak ada rangkaian uji otomatis, dan aplikasi tidak dapat dibangun pada lingkungan penyusunan laporan sehingga tidak ada uji fungsional yang dilaporkan.
3.  **Kondisi aplikasi lama.** Keenam keterbatasan bersumber dari keterangan pengguna; dokumentasi penulis menyebut portal 8117 berupa WAR dengan basis data Oracle XE dan menyebut ada penghapusan dokumen (80 dokumen terhapus), yang tidak selaras dengan sebagian keterangan. Tidak ada bukti tertulis tambahan.
4.  **Akses data.** Kode KPI memakai `JdbcTemplate`, bukan Hibernate; Hibernate hanya pada lapisan pustaka *platform*.
5.  **Pustaka acuan.** Belum ada jurnal yang dapat diverifikasi karena akses ke situs jurnal diblokir pada lingkungan penyusunan; penanda `BUTUH INPUT` pada Bab I dan III menunjukkan klaim yang memerlukan sitasi.
6.  **Tangkapan layar.** Aplikasi tidak dapat dijalankan pada lingkungan penyusunan; seluruh tangkapan layar menunggu diisi penulis.
7.  **Kepemilikan kode.** Repositori memuat berkas basis data pada akar (`DDL_*.sql`, `INSERT_TABLE.sql`) yang tampaknya bukan milik KPI dan tidak dibahas.
8.  **Komit Desember.** Dua komit bertanggal setelah 30 November 2026.
