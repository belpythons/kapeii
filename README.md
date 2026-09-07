# KPI Portal

Portal dokumen KPI PT Badak NGL. Menggantikan portal lama di
`http://10.10.1.187:8117/kpi` dan memakai **database yang sama persis**.

Dibangun sebagai aplikasi Spring Boot JAR di atas pustaka
`com.badaklng:platform` (auth, menu, role, scheduler, mail queue, error log,
parameter, katalog, layout dasar). Pustaka itu **ditarik sebagai dependency
Maven** dari Gitea Packages — bukan disalin ke dalam repo ini. Sumbernya:
`https://gitea.badaklng.com/PTB_IT/platform`.

```
kpi/
├── pom.xml     ← parent POM
├── boot/       ← modul aplikasi (Spring Boot JAR)
└── sql/        ← skrip DDL & seed, dijalankan manual terhadap Oracle
```

---

## Prasyarat

| Perkakas | Versi |
|---|---|
| Java | 8+ |
| Maven | 3.6+ |
| Oracle JDBC | `ojdbc8` di `~/.m2` — tidak ada di Maven Central |
| Token Gitea | scope `read:package`, di `~/.m2/settings.xml` dengan id `gitea` |

**Pasang ojdbc8 sekali:**

```bash
mvn install:install-file -Dfile=ojdbc8.jar \
  -DgroupId=com.oracle.database.jdbc -DartifactId=ojdbc8 \
  -Dversion=19.3.0.0 -Dpackaging=jar
```

**Kredensial Gitea di `~/.m2/settings.xml`:**

```xml
<settings>
  <servers>
    <server>
      <id>gitea</id>
      <username>username-gitea-anda</username>
      <password>token-gitea-anda</password>
    </server>
  </servers>
</settings>
```

---

## Menjalankan secara lokal

Profil bawaannya `elldev` — database pengembangan `kpi@10.10.214.48:1521/ELLDEV`:

```bash
mvn install -N                     # sekali, dan tiap kali pom.xml root berubah
export DB_USERNAME=kpi             # Windows cmd: set DB_USERNAME=kpi
export DB_PASSWORD=...
mvn spring-boot:run -pl boot \
  -Dspring-boot.run.jvmArguments="-Duser.timezone=UTC -Doracle.jdbc.timezoneAsRegion=false"
```

Untuk menempel ke database **produksi** yang sama dengan portal 8117, profilnya
harus disebut eksplisit — ini disengaja, supaya tidak ada jalan tak sengaja ke
sana:

```bash
export DB_USERNAME=BADAK_UTIL
export DB_PASSWORD=...
mvn spring-boot:run -pl boot -Dspring-boot.run.profiles=local \
  -Dspring-boot.run.jvmArguments="-Duser.timezone=UTC -Doracle.jdbc.timezoneAsRegion=false"
```

Buka `http://localhost:8119/kpi`. Dua akun demo tersedia:

| Akun | Password | Role | Untuk melihat |
|---|---|---|---|
| `admin` | `admin123` | ADMIN | seluruh halaman, termasuk **Requested** dan hapus dokumen semua unit kerja |
| `user`  | `user123`  | USER  | tampilan karyawan biasa; sengaja **tanpa penanggungan** supaya alur Request PIC ikut bisa didemokan |

Akun `user` dibuat `sql/05_demo_user.sql` dan dicabut `sql/91_drop_demo_user.sql`.
Keduanya `auth_type='LOCAL'`, jadi tetap bisa dipakai walaupun LDAP dinyalakan.

> Kedua argumen JVM itu wajib: tanpa `oracle.jdbc.timezoneAsRegion=false` driver
> Oracle gagal me-resolve region timezone Windows. Portal 8117 memakainya juga.

Tanpa Oracle sama sekali — H2 berkas lokal, tidak perlu env var:

```bash
mvn spring-boot:run -pl boot -Pdev-h2 -Dspring-boot.run.profiles=h2
```

---

## Konfigurasi & kredensial

**Tidak ada satu pun password database di dalam repo ini.** Seluruh profil
Oracle membaca `${DB_USERNAME}` dan `${DB_PASSWORD}` dari environment. Kalau
env var itu tidak ada, aplikasi **gagal boot** dengan
`Could not resolve placeholder 'DB_PASSWORD'` — bukan diam-diam memakai nilai
bawaan. Itu disengaja.

| Profil | Port / context | Datasource | `ddl-auto` |
|---|---|---|---|
| `elldev` | 8119 `/kpi` | Oracle `//10.10.214.48:1521/ELLDEV`, user `kpi` — terpisah dari 8117. **Bawaan** | `none` |
| `local` | 8119 `/kpi` | Oracle `//10.10.1.187:1521/XE` — **schema PRODUKSI** `BADAK_UTIL`, sama dengan portal 8117 | `none` |
| `h2` | 8080 `/myapps` | H2 berkas `./data/devdb` | `update` |
| `prod` | 8443 | Oracle `ellprd.badaklng.com:1521:ELLPRD` | `none` |

Profil Maven `dev` (masih `activeByDefault` di `pom.xml` root) sekarang
mengaktifkan profil Spring `elldev`; `application-dev.properties` sudah dihapus.
Berkas itu menunjuk host dan bentuk URL yang salah, user template `myapps_dev`,
dan `ddl-auto=validate` yang akan menggagalkan boot terhadap schema mana pun
yang menyimpang dari DDL platform 1.2.2.

Kalau tidak ingin menyetel env var, taruh override di
**`config/application-local.properties`** di direktori kerja. Spring Boot
membaca `./config/` dengan presedensi lebih tinggi daripada classpath, dan
`config/` sudah masuk `.gitignore`:

```properties
spring.datasource.username=BADAK_UTIL
spring.datasource.password=...
```

`spring.ldap.username` / `spring.ldap.password` di `application.properties`
juga placeholder (`${LDAP_USERNAME:}` / `${LDAP_PASSWORD:}`, bawaan kosong).
Profil `local` dan `elldev` menimpa `spring.ldap.urls` ke direktori asli dan
melakukan bind lewat `app.ldap.user-dn-pattern`, jadi keduanya memang tidak
dipakai di sana.

`KpiProps` (`@ConfigurationProperties(prefix="kpi")`) membaca `KPI_ROOT`,
`KPI_YEAR`, dan `KPI_PERIODS` — nilai yang dibawa dari layanan Python
sebelumnya. `KPI_PERIODS` dipisah **pipa**, bukan koma.

---

## Halaman

| URL | Siapa | Isi |
|---|---|---|
| `/upload` | semua | Landing setelah login. Slot dokumen untuk unit kerja yang jadi tanggung jawabnya; bila belum punya, layar kosong + tombol Request PIC; bila pengajuannya menunggu, spanduk pemberitahuan. Pop-up muncul sekali bila pengajuannya ditolak. |
| `/dashboard` | semua | Grid rekap seluruh unit kerja — mekanisme sama persis dengan 8117, filter periode diganti pemilih tahun. Tombol hapus hanya pada unit kerja miliknya. |
| viewer | semua | Klik pill dokumen membuka **viewer di halaman yang sama** (bukan tab baru). Lihat di bawah. |
| `/pic-request` | semua | Daftar centang department & section bergaya "scopes" token GitHub. Konfirmasi bahwa pilihan berlaku semua tahun. |
| `/admin/request` | ADMIN, SYSADM | Persetujuan pengajuan PIC. Admin boleh meng-uncheck sebelum menyetujui; menolak wajib disertai alasan. |

---

## Membaca dokumen

Klik pill dokumen membuka viewer PDF.js tanpa meninggalkan halaman. Tiga wadah,
satu subtree DOM:

| Wadah | Kapan dipakai |
|---|---|
| **Jendela tengah** | Default. Menutupi navbar dan sidebar sepenuhnya. Lebarnya digilir **70 → 90 → 100%** lewat satu tombol dan diingat. |
| **Panel samping** | Grid tetap terlihat di kiri dan bisa di-scroll; lebar panel ditarik dengan grip dan diingat. Cocok memeriksa banyak dokumen berurutan. |
| **Halaman tersendiri** | `/dashboard/doc/{id}` — mengisi area konten, navbar dan sidebar tetap terlihat. URL-nya bisa di-bookmark dan dibagikan. |

Panah `‹ ›` dan tombol `←` `→` berpindah antar periode unit kerja yang sama;
periode tanpa dokumen ditandai dan dilewati. Zoom, cari teks, thumbnail, dan
rotasi datang dari toolbar PDF.js sendiri.

Skala awal menyesuaikan wadah: panel samping dibuka `page-width` (sempit, teks
perlu selebar mungkin), jendela lebar dan halaman tersendiri dibuka `auto`
(lebar-halaman yang dibatasi 125%). `page-fit` sengaja tidak dipakai — dokumen
KPI berorientasi potret sedangkan wadahnya lanskap, sehingga memuat-satu-halaman
membuat teksnya terlalu kecil.

Dokumen diambil sebagai blob lebih dulu (`fetch` → `createObjectURL`), sehingga
403/404 muncul sebagai pesan di dalam viewer, bukan panel kosong. Bila iframe
tidak selesai memuat dalam 8 detik, viewer menawarkan "Buka di tab baru".

Berkasnya: `static/js/kpi-viewer.js`, `static/css/kpi-viewer.css`,
`templates/kpi/fragments/viewer.html`, `templates/kpi/doc.html`, dan PDF.js
4.10.38 (legacy build, dipangkas) di `static/vendor/pdfjs/`.

> **Viewer WAJIB dirender lewat `layout:fragment="overlay"`** di `base.html`,
> yaitu di level body. `#page-content-wrapper` ber-`overflow:auto` dengan kotak
> `left:240px; top:60px`, sehingga MEMOTONG turunannya — overlay yang bersarang
> di dalamnya tampak terpotong navbar dan sidebar walaupun z-index-nya 1055
> (sidebar 1031, navbar 1030).

> `MimeConfig` mendaftarkan `.mjs` sebagai `text/javascript`, dan
> `SecurityConfig` menyetel `X-Frame-Options: SAMEORIGIN`. Tanpa keduanya
> viewer gagal dimuat tanpa pesan yang jelas.

---

## Autentikasi

`app.auth.mode` menerima `LOCAL` (BCrypt di `app_user.password`) atau `LDAP`
(bind ke direktori; user tetap harus punya baris `app_user`). Berpindah mode
cukup lewat properti, tanpa perubahan kode.

`app.ldap.identity-attribute=badgeNumber`, jadi **`app_user.username` berisi
nomor badge karyawan** — itulah "ID Request" di halaman admin. Karyawan yang
belum punya baris `app_user` dibuatkan otomatis saat login LDAP pertama kali
(`KpiUserProvisioningProvider`). Akun `admin` tetap LOCAL sebagai jalan masuk
bila LDAP tidak terjangkau (`app.ldap.enabled=false`).

---

## Database

- **[`sql/DATABASE.md`](sql/DATABASE.md)** — struktur: tabel apa saja, isinya
  apa, dan bagaimana saling terhubung.
- **[`sql/README.md`](sql/README.md)** — perubahan yang dilakukan skrip ini
  terhadap Oracle `BADAK_UTIL@10.10.1.187:1521/XE` dan urutan menjalankannya.
  Jalankan `sql/00_precheck.sql` lebih dulu sebelum skrip apa pun.

Semua skrip di `sql/` bersifat aditif dan idempoten.

> **Jangan pernah menjalankan `01_ddl.sql` milik repo `platform`** terhadap
> `BADAK_UTIL`. Berkas itu diawali blok PL/SQL yang men-`DROP` `app_page`,
> `app_menu`, `app_user`, dan seluruh tabel `app_*` — data portal 8117 yang
> hidup akan hilang. `sql/01_platform_missing.sql` di repo ini adalah salinan
> DDL yang sama **tanpa** blok `DROP` itu.

Profil `elldev` — sekarang profil **bawaan** — menunjuk database pengembangan
`kpi@10.10.214.48:1521/ELLDEV`. Schema itu diisi salinan struktur dan data dari
`BADAK_UTIL@10.10.1.187/XE` lewat [`sql/SyncElldev.java`](sql/SyncElldev.java);
lihat bagian "Menyalin schema + data ke `kpi@ELLDEV`" di
[`sql/README.md`](sql/README.md).

Nama tabelnya **sama persis** di kedua database, prefiks `KPI_` dan semuanya.
Tidak ada satu pun referensi berkualifikasi schema di kode ini — tidak ada
`BADAK_UTIL.X`, tidak ada `hibernate.default_schema`, tidak ada
`@Table(schema=…)` — jadi Oracle menyelesaikan setiap tabel ke schema user yang
login. Itulah sebabnya pindah schema tidak butuh perubahan kode; sebaliknya,
**mengubah nama tabel akan merusaknya**: `KPI_*` di-hardcode sebagai string
literal di `KpiDao`, `KpiPicRequestDao`, dan `KpiPicRequestService`.

---

## Logging

Tidak ada `logback-spring.xml`: pola barisnya memakai `FILE_LOG_PATTERN` bawaan
Spring Boot, yang **persis sama** dengan keluaran portal 8117 (aplikasi itu juga
tidak punya logback config sendiri).

- Berkas: `logs/kpi.log`, relatif terhadap direktori kerja JVM — saat dijalankan
  dengan `mvn -pl boot`, artinya `boot/logs/kpi.log`.
- Rotasi harian, maksimal 50 MB per berkas, 30 hari, total 2 GB. **Ini
  satu-satunya perbedaan yang disengaja terhadap 8117**, yang menulis
  `logs/app.log` dengan `>>` tanpa rotasi sehingga tumbuh selamanya.
- Level dan setelan pool Hikari disalin persis dari
  `application-dev.properties` milik 8117 — profil yang benar-benar dipakai
  produksi di sana.
- `KpiDao` dan `KpiTargetTreeService` memakai SLF4J dengan prefix `[kpi-db]` /
  `[kpi-tree]` yang sama seperti 8117, jadi `grep` lama tetap jalan — bedanya
  kini ada timestamp, level, thread, dan **stack trace penuh**.

---

## Warna & tema

Satu berkas token: `static/css/theme.css`. Dimuat lewat override lokal
`templates/layout/base.html`, jadi berlaku untuk **seluruh** halaman — termasuk
halaman admin bawaan platform. Halaman Login punya override sendiri
(`templates/login.html`) karena tidak melewati layout itu.

| Token | Nilai | Dipakai untuk |
|---|---|---|
| `--blue` | `#0E7C8C` | tombol utama, tautan, header tabel, aksen |
| `--blue-d` / `--blue-active` | `#0A5F6C` / `#07444E` | hover / ditekan |
| `--navy` / `--navy-d` | `#083B44` / `#052A31` | navbar dan gradien sidebar |
| `--kpi-danger` | `#C81E2C` | aksi merusak; dibaca `kpi-ui.js` lewat `getComputedStyle` |

Teks putih di atas `#0E7C8C` = 4,9:1 → lolos WCAG AA. Nuansa yang lebih cerah
gagal ambang itu, dan warna ini menjadi latar tombol serta header tabel berteks
putih.

**Hijau dan merah pada pill tidak ikut tema** — keduanya status dokumen
(ada / belum ada), bukan warna merek. Definisinya di `kpi-grid.css`.

---

## Build & deploy

```bash
mvn clean package -Pprod-jar -DskipTests
java -Duser.timezone=UTC -Doracle.jdbc.timezoneAsRegion=false \
     -jar boot/target/boot-1.0.0-SNAPSHOT.jar --spring.profiles.active=prod
```

Berbeda dengan repo versi WAR sebelumnya, **artefak build tidak lagi ikut
ter-track di git**. `kpi.war` yang dulu ada di root menambah ~63 MB permanen ke
history tiap kali di-commit. Distribusikan JAR lewat Gitea Releases.

> **Lubang yang diketahui:** `start.sh`, `stop.sh`, dan `start-persistant.sh`
> milik deployment WAR lama ikut terhapus, dan penggantinya untuk JAR **belum
> ditulis**. Untuk saat ini deploy dilakukan manual dengan perintah `java -jar`
> di atas.

> `kpi.war` 63 MB tetap ada di history git dan hanya bisa dibuang lewat rewrite
> history — operasi yang memaksa semua klon di-clone ulang. Ukuran clone tidak
> berkurang hanya karena berkasnya dihapus di commit terbaru.

---

## Verifikasi

```bash
java -ea -cp boot/target/classes com.badaklng.kpi.service.KpiPicRequestSelfCheck
# lalu jalankan sql/90_check_pic_idempotent.sql (kelima query harus 0 baris)
```

Belum ada `src/test/` maupun test framework — `KpiPicRequestSelfCheck` adalah
satu-satunya cek otomatis yang ada.

---

## Menaikkan versi `platform`

Ubah `<platform.version>` di `pom.xml` root, jalankan `mvn -U clean install -N`,
lalu build berikutnya menarik jar baru dari Gitea Packages. Pakai SemVer dan
pin ke versi pasti di produksi (jangan SNAPSHOT).

Untuk iterasi bersamaan pada `platform` dan aplikasi ini, klon berdampingan dan
pakai pom agregator lokal:

```
Workspaces/Java/
├── platform/          ← klon dari gitea.badaklng.com/PTB_IT/platform
├── kpi/               ← repo ini
└── dev-aggregator/
    └── pom.xml        ← memuat ../platform + ../kpi sebagai <module>
```

```bash
cd dev-aggregator
mvn install -Pdev-h2 -am
mvn spring-boot:run -pl ../kpi/boot -Pdev-h2
```

Maven jadi melihat `platform` sebagai modul reaktor sebelah (`target/classes`)
alih-alih jar Gitea, sehingga DevTools memuat ulang perubahan `.java`/`.html`/
`.css` di `platform/` tanpa `mvn install`. Detail lengkap ada di
`docs/PLATFORM_DISTRIBUTION.md` repo `platform`.

---

## Berkontribusi

Format commit, penamaan branch, dan alur pull request Gitea ada di
**[CONTRIBUTING.md](CONTRIBUTING.md)**.

---

## Utang yang diketahui

- Override `templates/layout/base.html`, `templates/login.html`, dan
  `templates/error/{403,404,500}.html` adalah salinan beku dari template
  platform. **Saat menaikkan versi `platform`, bandingkan kelimanya dengan versi
  baru di dalam jar** — perbaikan di sana tidak ikut terbawa.
  Halaman error sengaja berdiri sendiri (tanpa `layout:decorate`): versi platform
  membaca `${appParams[...]}` yang tidak tersedia di jalur `@ExceptionHandler`,
  sehingga setiap 403 yang sah berubah menjadi 500 berhalaman rusak.
- `artifactId` parent masih `skeleton`, nama template asalnya — belum diganti
  jadi `kpi-portal` karena menyentuh perintah `mvn install -N` dan nama jar.
- FontAwesome dimuat di setiap halaman oleh layout platform tapi tidak dipakai
  sama sekali oleh KPI.
- Kelas `btn-xs` yang dipakai halaman admin platform tidak ada di Bootstrap 5
  maupun CSS mana pun.
- Halaman admin bawaan platform memakai `btn-primary`, `btn-info`, dan
  `btn-warning` untuk aksi yang setara — belum diseragamkan.
- Aturan `.kpi-pic-table` di `kpi-grid.css` tidak punya markup pemakai (sisa
  halaman `pic.html` portal 8117).
