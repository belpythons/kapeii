# KPI Portal

Portal dokumen KPI PT Badak NGL. Menggantikan portal lama di
`http://10.10.1.187:8117/kpi` dan memakai **database yang sama persis**.

Dibangun sebagai aplikasi Spring Boot **WAR** (dijalankan dengan embedded Tomcat
atau dideploy ke container Jakarta yang kompatibel, sekaligus bisa dijalankan
`java -jar`) di atas pustaka
`com.badaklng:platform` (auth, menu, role, scheduler, mail queue, error log,
parameter, katalog, layout dasar). Pustaka itu **ditarik sebagai dependency
Maven** dari Gitea Packages — bukan disalin ke dalam repo ini. Sumbernya:
`https://gitea.badaklng.com/PTB_IT/platform`.

```
kpi/
├── pom.xml     ← parent POM
├── boot/       ← modul aplikasi (Spring Boot WAR)
└── sql/        ← skrip DDL & seed, dijalankan manual terhadap Oracle
```

---

## Prasyarat

| Perkakas | Versi |
|---|---|
| Java | 25 (LTS) |
| Maven | 3.6+ |
| Oracle JDBC | `ojdbc8` di `~/.m2` — tidak ada di Maven Central |
| Token Gitea | scope `read:package`, di `~/.m2/settings.xml` dengan id `gitea` |
| Spring Boot | 3.5.16 — mendukung Java 17–25 |
| `com.badaklng:platform` | 2.0.0 — Jakarta/Spring Boot 3 generation |
| Jakarta container | Servlet 5.0+ dan runtime yang vendor-certified untuk JDK 25 |
| WebLogic 14.1.1 | **Tidak kompatibel** — Servlet 4 / `javax.*`; deploy perlu runtime Jakarta baru yang Oracle certify untuk JDK 25 |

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

Buka `http://localhost:8119/kpi`. Dua akun demo tersedia:

| Akun | Password | Role | Untuk melihat |
|---|---|---|---|
| `admin` | `admin123` | ADMIN | seluruh halaman, termasuk **Requested** dan hapus dokumen semua unit kerja |
| `user`  | `user123`  | USER  | tampilan karyawan biasa; sengaja **tanpa penanggungan** supaya alur Request PIC ikut bisa didemokan |

Akun `user` dibuat `sql/05_demo_user.sql` dan dicabut `sql/91_drop_demo_user.sql`.
Keduanya `auth_type='LOCAL'`, jadi tetap bisa dipakai walaupun LDAP dinyalakan.

> Kedua argumen JVM itu wajib: tanpa `oracle.jdbc.timezoneAsRegion=false` driver
> Oracle gagal me-resolve region timezone Windows. Portal 8117 memakainya juga.

Project ini sengaja hanya punya dua profil database — `elldev` (default,
dev) dan `prod` — dan sejak 02b05c4 keduanya menunjuk **ELLDEV yang sama**;
bedanya cuma port, tingkat log, dan cache Thymeleaf. Profil `local` yang lama
(BADAK_UTIL/XE — schema produksi 8117) dan `h2` (berkas lokal tanpa Oracle)
sudah dihapus untuk menyederhanakan; database `BADAK_UTIL@XE` itu sendiri tetap
ada dan masih dipakai portal 8117, cuma tidak lagi jadi opsi konfigurasi di
sini. Nama `local` sekarang dipakai ulang untuk profil kredensial WAR di bawah
— bukan schema 8117.

---

## Konfigurasi & kredensial

**Tidak ada satu pun password database di dalam repo ini.** Profil `elldev`
dan `prod` membaca `${DB_USERNAME}` dan `${DB_PASSWORD}` dari environment.
Kalau env var itu tidak ada, aplikasi **gagal boot** dengan
`Could not resolve placeholder 'DB_PASSWORD'` — bukan diam-diam memakai nilai
bawaan. Itu disengaja.

Untuk artefak WAR yang di-deploy ke WebLogic mekanismenya berbeda, karena
WebLogic tidak bisa diberi program argument (`--spring.profiles.active=...`)
maupun properti sistem per-aplikasi, dan env var di sana berlaku untuk seluruh
domain. Jadi WAR-nya **membawa konfigurasinya sendiri**:

| Berkas | Ter-track git? | Isi |
|---|---|---|
| `boot/src/main/resources/application-local.properties.example` | ya | template, password dikosongkan |
| `boot/src/main/resources/application-local.properties` | **tidak** (.gitignore) | nilai sebenarnya; dikemas Maven ke `WEB-INF/classes/` |

`spring.profiles.include=local` di `application.properties` yang memuatnya.
Memakai `include` (union), **bukan** `active` (replace): dengan `active`, sebuah
`SPRING_PROFILES_ACTIVE` di level domain akan menon-aktifkan `local` dan
membuang kredensialnya. Profil aktif diproses SETELAH profil include, jadi
`elldev`/`prod` tetap menang atas `local` — alur dev di atas tidak berubah.

Salin templatenya sekali sebelum build pertama:

```bash
cp boot/src/main/resources/application-local.properties.example \
   boot/src/main/resources/application-local.properties
# lalu isi spring.datasource.password
```

| Profil | Port / context | Datasource | `ddl-auto` |
|---|---|---|---|
| `elldev` | 8119 `/kpi` | Oracle `//10.10.214.48:1521/ELLDEV`, user `kpi` — terpisah dari 8117. **Bawaan** | `none` |
| `prod` | 8443 | Oracle `//10.10.214.48:1521/ELLDEV`, user `kpi` — sama dengan `elldev` | `none` |
| `local` | 8119 `/kpi` | idem, tapi kredensialnya **literal di dalam WAR**. Ini yang dipakai deployment WebLogic | `none` |

Profil Maven `dev` (masih `activeByDefault` di `pom.xml` root) sekarang
mengaktifkan profil Spring `elldev`; `application-dev.properties` sudah dihapus.
Berkas itu menunjuk host dan bentuk URL yang salah, user template `myapps_dev`,
dan `ddl-auto=validate` yang akan menggagalkan boot terhadap schema mana pun
yang menyimpang dari DDL platform 1.2.2.

Kalau tidak ingin menyetel env var — atau tidak ingin password ikut terkemas
di dalam WAR — taruh override di **`config/application.properties`** di
direktori kerja (di WebLogic: `DOMAIN_HOME/config/application.properties`).
Spring Boot membaca `./config/` dengan presedensi lebih tinggi daripada
classpath, dan `config/` sudah masuk `.gitignore`:

```properties
spring.datasource.username=kpi
spring.datasource.password=...
```

`spring.ldap.username` / `spring.ldap.password` di `application.properties`
juga placeholder (`${LDAP_USERNAME:}` / `${LDAP_PASSWORD:}`, bawaan kosong).
Profil `elldev` dan `prod` menimpa `spring.ldap.urls` ke direktori asli dan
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

## Build

```bash
mvn clean package -Pprod -DskipTests
# -> boot/target/kpi.war  (~64 MB)
```

`-Pprod` **wajib** untuk artefak yang di-deploy. Profil Maven `dev` masih
`activeByDefault`, dan `dev` menambahkan `spring-boot-devtools` dengan
`excludeDevtools=false` — WAR hasil `mvn package` tanpa `-Pprod` membawa
restart-classloader DevTools ke dalam container. `-Pprod` mematikan profil
`activeByDefault` itu sehingga DevTools tidak ikut sama sekali.

Artefaknya adalah **executable WAR** — satu berkas, dua cara jalan:

```bash
java -Duser.timezone=UTC -Doracle.jdbc.timezoneAsRegion=false \
     -jar boot/target/kpi.war   # embedded Tomcat, http://localhost:8119/kpi
```

Bisa keduanya karena embedded Tomcat dan `ojdbc8` dideklarasikan `provided`,
sehingga `repackage` menaruhnya di `WEB-INF/lib-provided/` — diabaikan
WebLogic, tetapi dipakai `java -jar`.

**Artefak build tidak ikut ter-track di git.** `kpi.war` yang dulu ada di root
menambah ~63 MB permanen ke history tiap kali di-commit. Distribusikan lewat
Gitea Releases.

> `kpi.war` 63 MB itu tetap ada di history git dan hanya bisa dibuang lewat
> rewrite history — operasi yang memaksa semua klon di-clone ulang. Ukuran
> clone tidak berkurang hanya karena berkasnya dihapus di commit terbaru.

---

## WebLogic deployment compatibility

Spring Boot 3 uses Jakarta APIs and requires a Servlet 5.0+ container. The
previous WebLogic 14.1.1 target uses the older `javax.*` / Servlet 4 generation
and cannot deploy this application. The repository descriptor is updated for
Jakarta package preferences, but a deployable WebLogic version certified for
JDK 25 must be selected and validated by the platform owner before production
deployment. This runtime certification/deployment was not available during the
Java upgrade verification.

WAR tetap dapat dijalankan dengan embedded Tomcat atau `java -jar`. Jika kelak
dideploy ke WebLogic Jakarta yang kompatibel, konfigurasi WAR berada di
`WEB-INF/classes/application-local.properties`, jadi **tidak perlu** Generic
Data Source maupun berkas konfigurasi di sisi server.

**Periksa dulu artefaknya menunjuk database mana:**

```bash
unzip -p boot/target/kpi.war WEB-INF/classes/application-local.properties \
  | grep -E 'datasource.(url|username)'
```

Lalu WebLogic Console -> **Deployments** -> Install -> pilih `kpi.war` ->
Install as application -> Finish -> Start -> *Servicing all requests*.
Aplikasinya ada di `http://<managed-server>:<port>/kpi`.

Yang mengatur perilakunya:

| Berkas / setelan | Efek |
|---|---|
| `boot/src/main/webapp/WEB-INF/weblogic.xml` | `<context-root>/kpi</context-root>` — inilah yang menentukan URL, **bukan** `server.servlet.context-path` (properti itu diabaikan WebLogic). Cookie session dinamai `SESSIONID_KPI` supaya tidak bertabrakan dengan aplikasi lain di domain yang sama |
| `prefer-application-packages` di berkas yang sama | Mengutamakan Spring, Hibernate, Jackson, Jakarta Persistence, dan Jakarta Validation milik aplikasi daripada salinan server yang berbeda versi |
| `BootApplication extends SpringBootServletInitializer` | titik masuk saat WAR dijalankan container. Diabaikan oleh `java -jar`, yang lewat `main()` |
| tidak ada `web.xml` | disengaja — bootstrap lewat SPI `ServletContainerInitializer` (Servlet 5.0+) |
| `finalName` = `kpi` | nama aplikasi di konsol WebLogic jadi `kpi`, bukan `boot-1.0.0-SNAPSHOT` |

> **`oracle.jdbc.*` sengaja TIDAK ada di `prefer-application-packages`.**
> WebLogic memuat ojdbc miliknya di system classloader sebelum aplikasi
> di-deploy; memaksa salinan aplikasi menghasilkan
> `LinkageError: loading constraint violation ... oracle/jdbc/internal/OracleBfile`.
> Driver disuplai container — itu sebabnya `ojdbc8` ber-scope `provided`.

**Yang perlu disetel per server:**

- **`kpi.root`** — direktori dokumen PDF. Bawaan `KpiProps` adalah path Linux
  `/home/it-project/kpi-portal/kpi/2025` milik layanan Python lama. Kalau
  WebLogic-nya Windows atau path-nya beda, dokumen tidak terbaca dan unggahan
  gagal. Setel di `application-local.properties` (baris `#kpi.root=` sudah
  disiapkan) dan pastikan akun yang menjalankan WebLogic punya izin tulis.
- **Timezone** — `-Duser.timezone=UTC -Doracle.jdbc.timezoneAsRegion=false`
  masuk ke `JAVA_OPTIONS` di `DOMAIN_HOME/bin/setDomainEnv.sh` (atau `.cmd`).
  Tanpa yang kedua, driver Oracle gagal me-resolve region timezone Windows --
  sama seperti saat menjalankan lokal.
- **Log** — `logging.file.name=logs/kpi.log` bersifat relatif, jadi berkasnya
  muncul di bawah `DOMAIN_HOME`. Setel absolut di
  `application-local.properties` bila ingin di tempat lain.

> Siapa pun yang bisa mengunduh WAR dari konsol WebLogic bisa membaca password
> di dalamnya, dan merotasi password berarti build + redeploy. Alternatifnya:
> kosongkan `spring.datasource.password` di `application-local.properties` dan
> taruh nilainya di `DOMAIN_HOME/config/application.properties` (presedensinya
> lebih tinggi daripada classpath).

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
mvn install -am
mvn spring-boot:run -pl ../kpi/boot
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
