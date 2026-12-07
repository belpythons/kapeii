# BAB III METODOLOGI

## 3.1 Landasan Teori

Subbab ini menguraikan konsep dan perkakas yang benar-benar dipakai pada pekerjaan, bukan seluruh teori yang berkaitan dengan rekayasa perangkat lunak. Urutannya mengikuti pemakaiannya pada Bab IV. Rujukan jurnal hanya dicantumkan pada pernyataan yang didukung abstrak atau isi artikel yang telah diverifikasi pada Crossref dan OpenAlex (lihat Subbab 4.2.8); uraian tentang perkakas yang bersumber dari dokumentasi pustaka dan kode proyek tidak diberi sitasi jurnal.

### 3.1.1 Indikator Kinerja Utama

Indikator Kinerja Utama (*Key Performance Indicator*/KPI) adalah ukuran terkuantifikasi yang dipakai organisasi untuk menilai kemajuan terhadap sasaran strategis. Pada KPI Portal, KPI diorganisasi menurut hierarki unit kerja (direktorat, departemen, seksi) dan dilaporkan per triwulan. Aplikasi hanya menyimpan dokumen bukti dan nilai capaian persentase yang dimasukkan penanggung jawab; aturan perhitungan nilai tidak dimodelkan di dalam aplikasi. Kajian literatur menempatkan KPI sebagai alat ukur kinerja yang diterapkan pada banyak jenis organisasi, termasuk manufaktur, jasa, kesehatan, dan penelitian [@atikno2021], dan penerapannya pada sistem informasi dapat berupa sistem manajemen kinerja yang memberikan informasi ketercapaian sasaran berdasarkan indikator terukur [@anars2022].

### 3.1.2 Arsitektur MVC dan Spring Boot

Pola *Model-View-Controller* (MVC) memisahkan data, tampilan, dan logika pengendali permintaan. Spring Boot menyederhanakan penyiapan aplikasi Spring dengan konfigurasi bawaan dan peladen aplikasi tertanam. KPI Portal memakai Spring Boot 3.5.16 pada Java 25, dengan mesin templat Thymeleaf untuk tampilan, *controller* untuk menerima permintaan HTTP, lapisan *service* untuk aturan aplikasi, dan lapisan akses data (DAO) untuk SQL. Proyek memakai kerangka induk `skeleton` dan pustaka `platform` 2.0.0 milik tim IT yang menyediakan layanan bersama seperti autentikasi, menu, peran, halaman, parameter, antrean surel, dan log. Spring Boot telah dipakai untuk membangun aplikasi web pada perusahaan teknologi informasi [@jatisi2021] dan termasuk kerangka Java yang dibandingkan untuk membangun aplikasi web, dengan waktu tanggap peladen sebagai salah satu ukurannya [@jcsi2021].

### 3.1.3 Akses Data: JdbcTemplate dan Pemetaan Objek-Relasional

*Object-Relational Mapping* (ORM) seperti Hibernate memetakan tabel ke objek Java. Alternatifnya, Spring `JdbcTemplate` menjalankan SQL eksplisit dan memetakan hasilnya secara manual. Pada KPI Portal, pustaka *platform* memakai JPA/Hibernate untuk entitas milik pustaka, sedangkan kode KPI memakai `JdbcTemplate` melalui kelas `KpiDao` dan `KpiPicRequestDao`. Pilihan ini membuat SQL khas Oracle (misalnya `SYSDATE`, kolom `BLOB`, dan pembaruan kondisional) terlihat langsung. Laporan ini mencatat bahwa tujuan awal pengembangan menyebut ORM Hibernate; kenyataan pada kode adalah `JdbcTemplate`, dan keduanya tidak dicampur. Penggunaan pendekatan *Object-Relational Mapping* membawa pertimbangan efisiensi kinerja pada lapisan API dan transaksi [@riyanto2023], dan pengukuran pada Oracle menunjukkan selisih waktu antara operasi dengan dan tanpa pemetaan objek-relasional; pemilihan data pada himpunan data besar lebih cepat tanpa pemetaan [@choina2022].

### 3.1.4 Basis Data Oracle dan Migrasi Skema

Oracle Database adalah sistem basis data relasional yang dipakai perusahaan. Basis data lama KPI berada pada Oracle 11g XE dengan skema yang dipakai bersama aplikasi lain; basis data baru berada pada Oracle 19c dengan skema khusus. Migrasi dilakukan dengan skrip SQL bernomor yang dapat diulang, ditambah pelacakan berkas yang sudah dijalankan pada tabel `KPI_SCHEMA_HISTORY`. Untuk pengembangan tanpa jaringan perusahaan, penulis memakai H2 dalam mode kompatibilitas Oracle (`MODE=Oracle`). Migrasi basis data Oracle bukan sekadar pemindahan data, melainkan keputusan yang harus menjaga ketersediaan, kebenaran, dan bukti audit [@gollapudi2022]; pemeriksaan kebenaran data pada Subbab 4.2.6 mengikuti prinsip itu.

### 3.1.5 Autentikasi LDAP dan Kontrol Akses Berbasis Peran

*Lightweight Directory Access Protocol* (LDAP) adalah protokol akses direktori pengguna. Dengan LDAP, aplikasi tidak menyimpan kata sandi sendiri melainkan memverifikasi kredensial ke direktori perusahaan. Kontrol akses berbasis peran (*Role-Based Access Control*/RBAC) menetapkan izin menurut peran pengguna. KPI Portal memakai dua lapis: peran aplikasi (misalnya `ADMIN`) dan daftar hak per unit kerja (*Access Control List*/ACL) pada tabel `KPI_ACL_TARGET_T` yang menyatakan siapa boleh mengunggah dan menghapus pada unit kerja tertentu. LDAP telah dipakai sebagai dasar sistem manajemen identitas dan akses yang menangani autentikasi, otorisasi, administrasi identitas, dan pelaporan audit [@iamsys2018], serta sebagai direktori pengguna agar satu kredensial dapat dipakai pada banyak aplikasi web [@resistor2018]. RBAC membatasi akses sistem hanya bagi pengguna yang berwenang [@rostami2023].

### 3.1.6 Penampil Dokumen PDF di Peramban

PDF.js adalah pustaka JavaScript untuk menampilkan dokumen PDF di peramban tanpa pengaya. Pada KPI Portal, PDF.js dibungkus oleh modul `kpi-viewer.js` yang menampilkan dokumen dalam jendela modal atau panel samping (*drawer*) sehingga pengguna tetap berada pada halaman yang sama. Pustaka pdf.js dapat diintegrasikan ke aplikasi web yang sudah ada dan menyediakan antarmuka pemrograman untuk berinteraksi dengan dokumen PDF, termasuk pratinjau [@pdfjs2025].

### 3.1.7 Penjadwal Quartz

Quartz adalah pustaka penjadwal tugas Java. KPI Portal memakai Quartz untuk menjalankan `KpiYearRolloverJob` setiap hari, yang menyiapkan struktur tahun berjalan jika belum ada.

### 3.1.8 Pemodelan Sistem

DFD dapat dirinci bertahap: level 0 (konteks) memuat satu proses dan entitas luar, level 1 menguraikan proses utama, dan level 2 menguraikan satu proses menjadi langkah-langkahnya. Pada laporan ini DFD level 2 dibuat hanya untuk dua proses yang paling padat aturan. Pemodelan dipakai untuk memahami dan mendokumentasikan sistem sebelum dan sesudah dibangun: *Data Flow Diagram* (DFD) untuk aliran data antara entitas, proses, dan penyimpanan; *use case diagram* untuk interaksi aktor dengan sistem; *Flow of Document* (FOD) untuk perjalanan dokumen antar pihak; diagram status; dan *Entity Relationship Diagram* (ERD) untuk struktur data. Seluruh diagram pada laporan ini dibangkitkan dari satu model program (`docs/laporan-kpi/diagram/gen_diagram_kpi.py`); ERD dibangkitkan langsung dari skrip DDL pada direktori `sql/` sehingga cocok dengan skema nyata. DFD dipakai untuk memodelkan aliran data transaksi dan hasilnya dapat menjadi dasar pemodelan lanjutan seperti *use case* dan ERD [@setiyani2022]; ERD merupakan diagram utama model data konseptual yang menjadi tahap pertama perancangan basis data [@afiifah2022].

### 3.1.9 Pengujian Perangkat Lunak

Pengujian statik memeriksa artefak (kode, skema, dokumen) tanpa menjalankan program, misalnya telaah kode dan analisis skema; pengujian dinamis menjalankannya dengan masukan tertentu dan membandingkan keluaran dengan harapan. Pengujian dapat berjenjang: pengujian unit memeriksa bagian terkecil seperti satu metode, pengujian integrasi memeriksa kerja sama antarbagian (misalnya *service* dengan basis data), dan pengujian sistem memeriksa aplikasi utuh dari sudut pengguna. Pengujian antarmuka otomatis menjalankan peramban terkendali untuk meniru tindakan pengguna. Dua pendekatan utama yang lazim dipakai adalah pengujian *black box* yang memeriksa keluaran tanpa melihat kode dan pengujian *white box* yang memeriksa struktur internal kode, masing-masing dengan kelebihan dan kekurangan [@maspupah2024]. Pengujian otomatis pada aplikasi web membantu menjaga efisiensi dan mengurangi kesalahan manusia ketika fitur terus diperbarui, termasuk menggunakan kerangka pengujian peramban seperti Playwright [@adiatma2026]. Bab IV melaporkan hanya pemeriksaan yang benar-benar dijalankan, yaitu pengujian statik, pengujian data, analisis skema, dan simulasi SQL; Bab IV menyebut apa adanya bahwa tidak ada rangkaian uji otomatis pada repositori dan tidak ada pengujian dinamis yang dilaporkan.

## 3.2 Metode Pengumpulan Informasi

Informasi dikumpulkan dengan empat cara.

1.  **Keterangan pengguna dan observasi.** Kondisi aplikasi KPI lama dan keenam keterbatasannya bersumber dari keterangan yang diterima penulis dan pengamatan selama bekerja. Sumber ini dicantumkan apa adanya sebagai keterangan, bukan sebagai pengukuran.
2.  **Telaah dokumentasi dan kode.** Dokumen `sql/DATABASE.md` dan `sql/README.md`, berkas konfigurasi, serta kode program pada paket `com.badaklng.kpi` dibaca dan dijadikan sumber fakta teknis.
3.  **Analisis basis data.** Skema dibaca dari skrip DDL dan dari salinan data H2 pada lingkungan lokal; jumlah baris dan struktur dihitung dengan kueri langsung.
4.  **Telaah riwayat komit.** Kronologi pekerjaan disusun dari `git log` repositori, termasuk atribusi penulis tiap komit.

Tabel 3.1 memetakan tiap jenis informasi ke sumber dan cara verifikasinya, sehingga pembaca dapat membedakan fakta terukur dari keterangan.

Tabel 3.1. Sumber informasi dan cara verifikasi

| **Informasi** | **Sumber** | **Cara verifikasi** |
|------------------------------|------------------------------------------|------------------------------------------|
| Keenam keterbatasan aplikasi lama | Keterangan pengguna dan observasi | Tidak diverifikasi; sebagian dicocokkan dengan Javadoc dan `sql/DATABASE.md` |
| Struktur kode | Paket `com.badaklng.kpi` | Pembacaan dan penghitungan baris |
| Skema dan jumlah data | Skrip `sql/` dan salinan H2 | Kueri SQL langsung |
| Kronologi dan atribusi | `git log` | Perintah `git log` |
| Aturan hak akses | `KpiAccessService`, `KpiDao.aclCan` | Pembacaan kode dan uji statik |

## 3.3 Metode Pengembangan

Riwayat komit menunjukkan pola pengembangan **iteratif per fitur**: setiap penambahan (misalnya LDAP, modul administrasi PIC, rollover, dashboard publik, capaian) dikomit sebagai unit kerja tersendiri dan hasilnya diperiksa pada peramban sebelum fitur berikutnya dikerjakan. Perubahan basis data dilakukan lewat skrip SQL bernomor (`sql/00` sampai `sql/17`) yang dapat dijalankan ulang. Penulis tidak mengklaim penerapan model pengembangan formal tertentu (misalnya *waterfall* atau Scrum) karena tidak ada bukti dokumentasi yang menunjukkannya; yang dapat dibuktikan hanyalah pola iteratif tersebut.

## 3.4 Perkakas

Tabel 3.2. Perkakas yang dipakai pada pekerjaan

| **Perkakas** | **Keterangan** |
|------------------------------|------------------------------------------------------------|
| Java 25, Spring Boot 3.5.16 | Bahasa dan kerangka aplikasi |
| Thymeleaf, PDF.js | Mesin templat tampilan dan penampil PDF |
| Spring Security + LDAP | Autentikasi dan otorisasi |
| Quartz | Penjadwal tugas pergantian tahun |
| Oracle 19c, H2 | Basis data target dan basis data lokal untuk pengembangan |
| Git | Pengendali versi |
| Python, Playwright, pandoc | Pembangkit diagram, ekspor PNG, dan penyusunan dokumen laporan |

## 3.5 Rancangan Pengujian

Subbab ini menyatakan rancangan pengujian dan membedakan bagian yang sudah dijalankan dari bagian yang belum. Hasil bagian yang sudah dijalankan dilaporkan pada Subbab 4.2.6.

Pengujian dilaksanakan pada empat lapis untuk memverifikasi keamanan rute, integritas data, logika layanan, dan antarmuka aplikasi yang berjalan. Pada tingkat statik, skrip Python `uji_statik.py` memeriksa seluruh 20 pemetaan rute *controller* beserta keberadaan penjaga akses dan pencatatan audit. Pada tingkat data, kueri `cek_data_h2.sql` dan simulasi `uji_rollover_h2.sql` dijalankan terhadap salinan basis data H2 (`MODE=Oracle`) yang memuat 100 persen data dan BLOB hasil konversi dari `kpi_scope.dmp`. Pada tingkat unit dan integrasi, 13 kasus uji JUnit 5 dijalankan pada modul `boot` (`mvn -Ph2 test` dengan JDK 25 dan pustaka `platform` 2.0.0) terhadap salinan snapshot H2 (`kpi.mv.db.clean`), mencakup `KpiAccessService.canUpload`/`canDelete`, `KpiDao.aclCan` (*fail closed* dan *verb* tidak dikenal), `KpiDao.upsertCapaian` (termasuk nilai di atas 100 persen dan triwulan IV), alur `KpiPicRequestService` (pengajuan valid/tidak valid, penolakan `PENDING` ganda, persetujuan lintas tahun, penolakan dengan alasan, dan konfirmasi pemilik), hapus lunak beserta penolakan penyajian berkas berstatus `D` oleh `KpiFileController`, serta idempotensi `KpiYearRolloverJob`. Pada tingkat sistem, aplikasi dijalankan pada profil lokal H2 (`http://localhost:8119/kpi`) untuk menguji respons rute publik, pengalihan rute terproteksi ke `/login`, penolakan unggah oleh pengguna non-PIC (`HTTP 403`), serta pengambilan tangkapan layar seluruh alur antarmuka melalui Playwright (Chromium). Rincian hasil pengujian disajikan pada Subbab 4.2.6.
