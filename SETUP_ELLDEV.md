# Panduan Setup & Menjalankan KPI Portal (Oracle ELLDEV)

Dokumen ini berisi panduan lengkap langkah demi langkah untuk menjalankan aplikasi **KPI Portal** di komputer lokal setelah repositori baru saja di-*clone*, menggunakan koneksi database pengembangan **Oracle ELLDEV**.

---

## 1. Spesifikasi Koneksi Database

| Parameter | Nilai |
|---|---|
| **Database Engine** | Oracle Database 19c |
| **Hostname / IP** | `10.10.214.48` |
| **Port** | `1521` |
| **Service Name** | `ELLDEV` |
| **Username** | `kpi` |
| **Password** | *minta ke admin DB* — jangan ditulis di berkas mana pun dalam repo |
| **JDBC URL** | `jdbc:oracle:thin:@//10.10.214.48:1521/ELLDEV` |

> [!NOTE]
> [!WARNING]
> **Password tidak dicantumkan di dokumen ini dan tidak boleh ditulis di berkas
> mana pun dalam repo.** Kredensial `kpi@ELLDEV` diminta ke admin database, lalu
> diisikan lewat environment variable `DB_USERNAME` / `DB_PASSWORD` seperti pada
> Bab 4. Sekali sebuah password masuk ke git history, mencabutnya butuh rewrite
> history atau rotasi password — `git rm` saja tidak cukup.

> Profil konfigurasi bawaan aplikasi (`elldev`) di [`boot/src/main/resources/application-elldev.properties`](file:///d:/Projects/Gitea/kpi%20new%20platform/boot/src/main/resources/application-elldev.properties) sudah dikonfigurasi menggunakan URL JDBC di atas. Kredensial dibaca dari Environment Variable / System Property demi keamanan.

---

## 2. Prasyarat Lingkungan (Prerequisites)

Pastikan perkakas berikut telah terpasang di komputer:

1. **Java JDK**: Versi 8 atau lebih baru (OpenJDK / Temurin / Oracle JDK).
   ```powershell
   java -version
   ```
2. **Apache Maven**: Versi 3.6 ke atas.
   ```powershell
   mvn -version
   ```
3. **Oracle JDBC Driver (`ojdbc8`)**:
   Tersedia di repositori lokal Maven (`~/.m2/repository/com/oracle/database/jdbc/ojdbc8/19.3.0.0/ojdbc8-19.3.0.0.jar`).
   *Jika belum ada di Maven lokal, pasang sekali dengan:*
   ```powershell
   mvn install:install-file -Dfile=ojdbc8.jar -DgroupId=com.oracle.database.jdbc -DartifactId=ojdbc8 -Dversion=19.3.0.0 -Dpackaging=jar
   ```
4. **Token Akses Gitea Packages (`com.badaklng:platform`)**:
   Aplikasi membutuhkan library inti `platform` yang di-host di Gitea Packages internal PT Badak.
   Pastikan berkas `~/.m2/settings.xml` (di Windows: `C:\Users\<Username>\.m2\settings.xml`) sudah berisi server id `gitea` dengan token Gitea Anda:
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

## 3. Langkah Setup Setelah Repo Di-Clone

### Langkah 3.1: Clone & Buka Direktori Project
```powershell
git clone https://gitea.badaklng.com/PTB_IT/kpi.git "kpi new platform"
cd "kpi new platform"
```

### Langkah 3.2: Kompilasi & Verifikasi Dependency
Lakukan kompilasi awal untuk memastikan seluruh dependensi Spring Boot dan library platform terunduh dengan baik:
```powershell
mvn clean compile
```
*Hasil yang diharapkan: `BUILD SUCCESS`.*

---

## 4. Menjalankan Aplikasi ke Database ELLDEV

### Opsi A: Menggunakan Windows PowerShell (Rekomendasi)

> [!IMPORTANT]
> Pada PowerShell, argumen `-D` yang mengandung tanda hubung (`-`) atau spasi harus diapit tanda kutip tunggal (`'...'`) agar tidak diinterpretasikan sebagai flag PowerShell.

Jalankan perintah berikut di terminal PowerShell:

```powershell
# 1. Set environment variable kredensial database
$env:DB_USERNAME="kpi"
$env:DB_PASSWORD="<password>"

# 2. Jalankan Spring Boot dengan profil ELLDEV & flag JVM timezone
mvn spring-boot:run -pl boot '-Dspring-boot.run.jvmArguments=-Duser.timezone=UTC -Doracle.jdbc.timezoneAsRegion=false'
```

---

### Opsi B: Menggunakan Windows Command Prompt (CMD)

```cmd
:: 1. Set environment variable kredensial database
set DB_USERNAME=kpi
set DB_PASSWORD=<password>

:: 2. Jalankan Spring Boot
mvn spring-boot:run -pl boot -Dspring-boot.run.jvmArguments="-Duser.timezone=UTC -Doracle.jdbc.timezoneAsRegion=false"
```

---

### Opsi C: Menggunakan Linux / macOS (Bash)

```bash
# 1. Set environment variable
export DB_USERNAME=kpi
export DB_PASSWORD='<password>'

# 2. Jalankan Spring Boot
mvn spring-boot:run -pl boot \
  -Dspring-boot.run.jvmArguments="-Duser.timezone=UTC -Doracle.jdbc.timezoneAsRegion=false"
```

---

## 5. Indikator Aplikasi Berhasil Berjalan

Perhatikan log pada konsol terminal. Aplikasi berjalan sukses jika menampilkan tahapan:

1. **Profile Aktif**:
   ```text
   The following 1 profile is active: "elldev"
   ```
2. **Koneksi HikariCP ke Oracle**:
   ```text
   com.zaxxer.hikari.HikariDataSource : KpiElldevPool - Starting...
   com.zaxxer.hikari.HikariDataSource : KpiElldevPool - Start completed.
   ```
3. **Tomcat Server Port**:
   ```text
   Tomcat started on port(s): 8119 (http) with context path '/kpi'
   ```
4. **BootApplication Started**:
   ```text
   Started BootApplication in XX.XXX seconds
   ```

---

## 6. Mengakses Aplikasi di Browser

Buka peramban web (Google Chrome, Edge, Firefox) dan akses alamat:

👉 **[http://localhost:8119/kpi](http://localhost:8119/kpi)**

### Akun Login Demo Tersedia:

| Akun | Password | Role | Keterangan |
|---|---|---|---|
| **`admin`** | `admin123` | **ADMIN** | Memiliki akses penuh ke seluruh menu, approval permohonan PIC, manajemen data, dan pengelolaan dokumen semua unit kerja. |
| **`user`** | `user123` | **USER** | Akun karyawan biasa tanpa penanggungan PIC awal. Digunakan untuk mendemokan alur *Request Person In Charge* ke Admin. |

---

## 7. Catatan Penting & Troubleshooting

1. **Error: `Unknown lifecycle phase ".run.jvmArguments=..."` (PowerShell)**:
   - Terjadi karena PowerShell memecah argumen `-Dspring-boot.run.jvmArguments`.
   - **Solusi**: Bungkus seluruh parameter dengan kutip tunggal: `'-Dspring-boot.run.jvmArguments=-Duser.timezone=UTC -Doracle.jdbc.timezoneAsRegion=false'`.

2. **Kenapa butuh `-Doracle.jdbc.timezoneAsRegion=false` & `-Duser.timezone=UTC`?**:
   - Driver JDBC Oracle memerlukan flag ini pada sistem operasi Windows agar tidak gagal saat memetakan timezone region lokal ke timezone Oracle.

3. **Port yang Digunakan**:
   - Port web lokal: `8119` (Context Path: `/kpi`).
   - Port Oracle ELLDEV: `1521`.
