# BAB V PENUTUP

## 5.1 Kesimpulan

Berdasarkan pelaksanaan Kerja Praktek di Information Technology Section, Business Support Department, PT Badak NGL, pada 3 Agustus sampai 30 November 2026, diperoleh kesimpulan berikut, disusun mengikuti tujuan pada Subbab 1.2.1.

1.  **Keadaan awal aplikasi KPI dianalisis dan keterbatasannya dirumuskan.** Enam keterbatasan dirumuskan dari keterangan pengguna dan observasi: keterikatan pada portal, ketidaksesuaian standar tim IT, akses terbuka dan tidak dapat menghapus, riwayat antartahun yang tidak konsisten, capaian yang dihitung manual, dan peninjauan dokumen di halaman baru. Sebagian terbukti dari dokumentasi dan kode (identitas dari isian formulir pada portal lama), sebagian lain tetap berstatus keterangan karena belum ada bukti tertulis, dan dua keterangan tidak selaras dengan dokumentasi penulis sendiri, yang dicatat tanpa disimpulkan (Subbab 4.2.1).

2.  **KPI Portal dikembangkan sebagai aplikasi mandiri berstandar tim IT.** Aplikasi berjalan di atas Spring Boot 3.5.16 dengan Java 25, kerangka `skeleton`, pustaka `platform` 2.0.0, dan basis data Oracle 19c pada skema khusus `KPI`. Akses data kode KPI memakai `JdbcTemplate`, bukan Hibernate.

3.  **Hak unggah dan hapus dibatasi pada penanggung jawab unit kerja.** Login memakai LDAP, identitas diambil dari sesi, dan pemeriksaan `canUpload` serta `canDelete` ditegakkan di peladen dengan jejak audit untuk setiap percobaan, termasuk yang ditolak. Penghapusan bersifat *soft delete* dengan arsip versi.

4.  **Halaman awal publik, penampil dokumen modal dan panel samping, serta tab capaian tersedia.** Capaian triwulan dimasukkan manual dan disimpan pada `KPI_CAPAIAN_T`; aplikasi tidak menghitung nilai.

5.  **Alur pengajuan, persetujuan, penolakan, dan pelepasan PIC tersedia.** Pengajuan berstatus `PENDING`, `APPROVED`, atau `REJECTED`; pelepasan oleh administrator menonaktifkan hak pada semua tahun tanpa menghapus baris.

6.  **Konsistensi antartahun dijaga oleh pergantian tahun otomatis.** Job Quartz menyalin struktur unit kerja dan penanggungan aktif ke tahun berjalan dan tidak menyalin dokumen, sehingga dokumen tahun lalu tidak tertimpa.

7.  **Dokumentasi rancangan disusun dan aplikasi utuh telah dibangun serta diuji pada profil lokal H2.** Arsitektur, DFD level 0 dan 1, *use case*, tujuh *flow of document*, diagram status, dan lima ERD disusun dari kode dan skrip DDL. Aplikasi dibangun penuh dengan JDK 25 dan pustaka `platform` 2.0.0; pemeriksaan integritas data pada salinan H2 menunjukkan konsistensi data, 13 uji JUnit 5 pada kelas produksi modul `boot` lulus seluruhnya (`0` gagal, `0` dilewati), uji rute HTTP pada aplikasi yang berjalan memastikan pengalihan ke `/login` dan penolakan `HTTP 403` bagi non-PIC, serta tangkapan layar antarmuka telah diambil dan disamarkan. Pengujian tetap terbatas pada lingkungan H2 lokal tanpa direktori LDAP perusahaan, peladen Oracle 19c, dan rilis produksi ELLPRD (Subbab 4.2.8).

## 5.2 Saran

Saran berikut ditujukan bagi mahasiswa yang akan melaksanakan Kerja Praktek pada periode berikutnya, khususnya pada bidang Web Programmer.

1.  **Siapkan salinan pustaka internal dan basis data uji lokal sejak awal.** Lingkungan H2 lokal yang mengonversi `kpi_scope.dmp` beserta pustaka `platform` 2.0.0 dan JDK 25 memungkinkan pembangunan, pengujian otomatis, dan verifikasi antarmuka aplikasi secara mandiri tanpa bergantung pada jaringan kantor.

2.  **Tulis uji otomatis sambil membangun fitur.** Rangkaian 13 uji JUnit 5 yang disusun selama penyusunan laporan membuktikan perilaku hak akses, capaian, hapus lunak, pengajuan PIC, dan pergantian tahun dapat diverifikasi secara otomatis; penulisan uji bersama fitur akan melindungi perubahan sejak hari pertama.

3.  **Catat kondisi aplikasi lama dengan bukti sebelum mengubahnya.** Tangkapan layar dan angka (waktu muat, jumlah pengguna, jumlah dokumen) diambil dari aplikasi lama selagi masih dapat diakses, supaya perbandingan sebelum dan sesudah tidak bergantung pada ingatan.

4.  **Samakan keterangan lisan dengan dokumentasi sendiri.** Keterangan tentang aplikasi lama dan dokumentasi basis data yang disusun sendiri dapat berbeda; selesaikan perbedaan itu dengan pembimbing lapangan sebelum menulis laporan.

5.  **Kumpulkan pustaka jurnal sambil bekerja.** Sitasi yang dicari belakangan menyulitkan karena klaim harus dicocokkan dengan sumbernya. Simpan DOI dan abstrak setiap artikel sejak awal, dan verifikasi metadata pada Crossref atau OpenAlex alih-alih mengetiknya.

6.  **Catat kontribusi ke sistem kendali versi secara teratur.** Riwayat komit menjadi sumber kronologi yang paling dapat diverifikasi; komit yang bertanggal di luar periode Kerja Praktek perlu dijelaskan.

7.  **Lanjutkan ke verifikasi di lingkungan ELLPRD dan Oracle 19c.** Uji pada laporan ini membuktikan kebenaran fungsional pada H2 (`MODE=Oracle`); pengujian terhadap tujuh kunci asing Oracle, autentikasi LDAP perusahaan, dan pemicu harian Quartz di peladen aplikasi merupakan langkah berikutnya sebelum rilis penuh.
