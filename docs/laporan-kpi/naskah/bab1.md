# BAB I PENDAHULUAN

## 1.1 Latar Belakang

PT Badak NGL mengoperasikan kilang pencairan gas alam di Bontang, Kalimantan Timur, yang termasuk dalam kategori objek vital nasional. Perusahaan semacam ini dituntut menjaga keselamatan, keandalan, dan efisiensi operasi secara berkelanjutan, sehingga kemajuan kinerja tiap unit kerja perlu diukur secara objektif dan diselaraskan dengan target perusahaan. Alat yang lazim dipakai untuk keperluan itu adalah Indikator Kinerja Utama (*Key Performance Indicator*/KPI), yaitu ukuran terkuantifikasi yang menunjukkan seberapa jauh suatu unit kerja mencapai sasaran yang telah ditetapkan [@anars2022]. Alat ukur kinerja ini telah diterapkan pada berbagai jenis organisasi, termasuk manufaktur dan jasa [@atikno2021], dan berfungsi membantu organisasi menemukan cara terbaik mencapai tujuannya [@badawy2016].

Di lingkungan PT Badak NGL, dokumen dan capaian KPI dikelola melalui sebuah aplikasi yang terpasang sebagai bagian dari portal internal perusahaan. Aplikasi ini berfungsi sebagai tempat unggah dan penyimpanan dokumen KPI tiap departemen dan seksi. Berdasarkan keterangan pengguna dan hasil observasi penulis, aplikasi tersebut memiliki enam keterbatasan.

1.  **Terikat penuh pada portal.** Aplikasi tidak dapat berdiri sendiri: ketika portal tidak aktif, fitur KPI ikut tidak dapat diakses, sedangkan portal tetap berjalan tanpa bergantung pada aplikasi KPI.
2.  **Belum mengikuti standar tim IT.** Tim Information Technology menetapkan standar pengembangan berbasis Java dengan Spring Boot, sebuah pustaka *platform* internal, dan kerangka proyek (*skeleton*) yang seragam. Aplikasi KPI yang ada tidak mengikuti standar tersebut.
3.  **Akses terlalu terbuka.** Siapa pun yang tersambung ke jaringan WiFi kantor dapat mengunggah dokumen walaupun bukan penanggung jawab unit kerja yang bersangkutan. Dokumen juga tidak dapat dihapus oleh pengunggahnya setelah terunggah, sehingga koreksi memerlukan campur tangan manual pada basis data.
4.  **Riwayat tahunan tidak konsisten.** Dokumen tahun berjalan menimpa dokumen tahun sebelumnya sehingga rancangan data antartahun tidak seragam dan riwayat sulit ditelusuri.
5.  **Perhitungan capaian manual.** Aplikasi hanya berfungsi sebagai pengunggah dan penyimpan dokumen. Perhitungan hasil KPI dikerjakan manual di luar aplikasi.
6.  **Peninjauan dokumen tidak efisien.** Setiap dokumen selalu dibuka pada halaman peramban baru (*open in new page*), sehingga peninjauan dokumen satu per satu memakan waktu.

Perlu dicatat bahwa keenam keterbatasan di atas bersumber dari keterangan pengguna dan observasi penulis. Penulis tidak memiliki akses ke aplikasi lama dari lingkungan penyusunan laporan ini sehingga tidak ada angka kinerja aplikasi lama (misalnya waktu muat atau jumlah pengguna) yang dilaporkan; bukti pendukung yang dapat ditelusuri hanya berupa dokumentasi migrasi basis data yang disusun penulis dan komentar pada kode program. Hal-hal yang menunggu bukti tambahan dirinci pada Subbab 4.2.8.

Berdasarkan keterbatasan tersebut, penulis ditugaskan mengembangkan **KPI Portal**, yaitu platform KPI yang berdiri sendiri dan mengikuti standar teknologi internal. Pengembangan mengambil kerangka proyek dan pustaka *platform* milik tim IT, memakai Spring Boot dengan basis data Oracle, dan menambahkan fitur yang menjawab keenam keterbatasan: masuk melalui LDAP perusahaan sehingga identitas pengunggah dapat dipercaya, hak unggah dan hapus per departemen atau seksi bagi penanggung jawab (*Person in Charge*/PIC), halaman awal publik berisi katalog dokumen KPI, tab capaian triwulan yang diisi manual oleh karyawan demi akurasi, tampilan dokumen berupa jendela *pop-up* yang dapat diubah menjadi panel samping, pengajuan penanggungan unit kerja, serta pelepasan penanggungan oleh administrator.

Landasan permasalahan nomor 3 bersumber dari praktik pengelolaan dokumen elektronik. Sistem manajemen dokumen (*Document Management System*/DMS) lazim menyediakan akses aman dan pengendalian versi sehingga ketergantungan pada dokumen fisik dan risiko hilangnya dokumen berkurang [@gandhi2024]. Pembatasan akses ke sistem hanya bagi pengguna yang berwenang dikenal sebagai kontrol akses berbasis peran (*Role-Based Access Control*/RBAC) [@rostami2023]. Adapun kesulitan pemeliharaan dan kurangnya dokumentasi yang mutakhir merupakan masalah yang lazim dijumpai pada sistem yang sudah lama beroperasi [@srinivas2016].

Pekerjaan penulis tidak dimulai dari nol. Basis kode awal aplikasi Spring Boot sudah ada pada repositori ketika penulis mulai mencatat kontribusi pada 1 September 2026, dan penulis tidak menyatakan seluruh kode yang ada sebagai hasil kerja sendiri. Kontribusi tambahan dari rekan tim (pengaturan koneksi LDAP dan penyesuaian kompatibilitas peladen aplikasi) diatribusikan apa adanya pada Subbab 4.1. Laporan ini membahas pekerjaan penulis pada pemindahan data dan basis data, penegakan hak akses, modul capaian, pengajuan dan pelepasan PIC, serta pergantian tahun otomatis.

## 1.2 Tujuan dan Manfaat

### 1.2.1 Tujuan

Tujuan pelaksanaan Kerja Praktek ini adalah sebagai berikut.

1.  Menganalisis keadaan awal aplikasi KPI yang ada dan merumuskan keterbatasannya berdasarkan keterangan pengguna serta bukti yang dapat ditelusuri dari dokumentasi dan kode program.
2.  Mengembangkan aplikasi KPI Portal yang berdiri sendiri dengan teknologi standar tim IT, yaitu Spring Boot, pustaka *platform* internal, dan basis data Oracle.
3.  Membatasi hak unggah dan hapus dokumen pada penanggung jawab unit kerja melalui autentikasi LDAP dan daftar hak akses per unit kerja, serta menyediakan penghapusan yang terkendali dan tercatat.
4.  Menyediakan halaman awal publik berisi katalog dokumen, tampilan dokumen berupa jendela *pop-up* yang dapat berubah menjadi panel samping, dan tab capaian triwulan dengan masukan manual.
5.  Menyediakan alur pengajuan penanggungan unit kerja oleh karyawan, persetujuan atau penolakan oleh administrator, dan pelepasan penanggungan oleh administrator.
6.  Menjaga konsistensi struktur data antartahun melalui pergantian tahun otomatis yang tidak menimpa dokumen tahun sebelumnya.
7.  Mendokumentasikan rancangan dan hasil pekerjaan serta melaporkan secara jujur bagian yang belum teruji atau belum dirilis.

### 1.2.2 Manfaat

**Bagi perusahaan.** Aplikasi KPI yang berdiri sendiri tidak lagi terpengaruh gangguan portal, mengikuti standar teknologi yang dipahami seluruh tim IT sehingga mudah dipelihara, dan membatasi perubahan dokumen pada pihak yang bertanggung jawab. Dokumen dan capaian tiap tahun tersimpan terpisah sehingga riwayat dapat ditelusuri.

**Bagi penulis.** Kerja Praktek ini memberikan pengalaman mengembangkan aplikasi web berbasis Spring Boot pada lingkungan industri, mulai dari pemindahan basis data, penerapan autentikasi LDAP dan kontrol akses, sampai penyusunan fitur alur persetujuan.

**Bagi institusi pendidikan.** Laporan ini dapat menjadi rujukan penerapan materi rekayasa perangkat lunak, basis data, dan keamanan aplikasi web pada permasalahan nyata.

## 1.3 Lingkup Pekerjaan

### 1.3.1 Jenis dan Tanggung Jawab Pekerjaan

Bidang pekerjaan yang dipilih pada Kerja Praktek ini adalah **Web Programmer**, sebagaimana tercantum pada daftar bidang pekerjaan Kerja Praktek Program Studi Teknik Informatika. Tanggung jawab yang melekat pada bidang tersebut adalah merancang struktur data yang menopang aplikasi web, menulis kode program pada sisi peladen maupun antarmuka, dan memastikan hasilnya berjalan benar sebelum diserahkan.

### 1.3.2 Batasan Pekerjaan

Agar pembahasan terfokus, laporan ini dibatasi sebagai berikut.

1.  Objek pekerjaan dibatasi pada aplikasi **KPI Portal**. Aplikasi lain di portal perusahaan tidak dibahas.
2.  Pekerjaan yang dilaporkan mencakup pemindahan data dari basis data lama ke basis data khusus, penegakan hak akses, modul capaian, alur pengajuan dan pelepasan PIC, serta pergantian tahun otomatis.
3.  Akses data pada kode KPI memakai Spring `JdbcTemplate` dengan SQL eksplisit. Teknologi pemetaan objek-relasional (*Hibernate*) hanya hadir pada lapisan pustaka *platform*; laporan ini tidak mengklaim kode KPI memakai Hibernate.
4.  Nilai capaian KPI **diinput manual** oleh penanggung jawab. Aplikasi tidak menghitung capaian secara otomatis.
5.  Pengembangan dan verifikasi dijalankan pada **lingkungan pengembangan lokal** dengan basis data H2 berisi salinan data. Rilis ke lingkungan produksi (ELLPRD) sudah disiapkan tetapi belum dijalankan.
6.  Laporan ini tidak membahas konfigurasi perangkat keras, jaringan, maupun administrasi basis data tingkat sistem, karena kewenangan tersebut berada pada Database Administrator perusahaan.

## 1.4 Waktu dan Tempat Pelaksanaan

Kerja Praktek dilaksanakan pada:

Tabel 1.1. Waktu dan tempat pelaksanaan Kerja Praktek

  ---------------------------------------------------------------------------------
  **Keterangan**        **Uraian**
  --------------------- -----------------------------------------------------------
  Waktu pelaksanaan     3 Agustus 2026 -- 30 November 2026

  Tempat                PT Badak NGL, Bontang, Kalimantan Timur

  Departemen            Business Support

  Seksi                 Information Technology Section

  Bidang pekerjaan      *Web Programmer*

  Pembimbing Lapangan   Dzulfikar Luthfi Al Manfaluthi (Specialist Application)
  ---------------------------------------------------------------------------------

Riwayat penyimpanan kode (*git log*) pada repositori KPI Portal mencatat kontribusi pertama pada 1 September 2026 dan kontribusi terakhir pada 7 Desember 2026. Rentang 3 Agustus sampai akhir Agustus 2026 tidak meninggalkan komit pada repositori ini dan dipakai untuk orientasi lingkungan kerja, pembelajaran pustaka *platform* dan standar tim IT. [BUTUH INPUT: konfirmasi penulis atas kegiatan 3 Agustus - 31 Agustus 2026 dan kesesuaian tanggal komit 1 Sep - 7 Des 2026 dengan akhir periode KP 30 November 2026.] Rincian kronologi disajikan pada Subbab 4.1.
