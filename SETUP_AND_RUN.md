# Panduan Setup & Menjalankan Project KPI Portal (Database Oracle ELLDEV)

Dokumen ini berisi rangkuman langkah-langkah dan konfigurasi esensial yang dilakukan agar aplikasi **KPI Portal** berhasil dijalankan dan diakses melalui browser lokal.

---

## 1. Data Konfigurasi Database (Oracle ELLDEV)

Aplikasi dikonfigurasi untuk terhubung ke database Oracle dengan spesifikasi:

| Parameter | Nilai |
|---|---|
| **Engine** | Oracle Database 19c |
| **Hostname / IP** | `10.10.214.48` |
| **Port** | `1521` |
| **Service Name** | `ELLDEV` |
| **Username** | `kpi` |
| **Password** | `Kpidev26!!` |
| **JDBC URL** | `jdbc:oracle:thin:@//10.10.214.48:1521/ELLDEV` |
| **Spring Profile** | `elldev` (`boot/src/main/resources/application-elldev.properties`) |

---

## 2. Langkah Setup & Eksekusi

### Langkah 1: Kompilasi Dependency & Project
Pastikan seluruh source code dan dependency terkompilasi dengan baik:
```powershell
mvn clean compile
```

### Langkah 2: Set Environment Variable Kredensial Database
Aplikasi membaca kredensial database dari Environment Variable `DB_USERNAME` dan `DB_PASSWORD`.

### Langkah 3: Menjalankan Aplikasi

Aplikasi dijalankan menggunakan modul `boot`, profil `elldev`, dan JVM flags khusus Oracle JDBC timezone handling (`-Duser.timezone=UTC -Doracle.jdbc.timezoneAsRegion=false`).

#### Opsi A: Menggunakan Windows PowerShell (Rekomendasi)
> *Catatan: Pada PowerShell, argumen `-D` yang mengandung tanda `-` wajib diapit tanda kutip tunggal (`'...'`) agar tidak diinterpretasikan sebagai parameter switch PowerShell.*

```powershell
# Set environment variables
$env:DB_USERNAME="kpi"
$env:DB_PASSWORD="Kpidev26!!"

# Jalankan Spring Boot
mvn spring-boot:run -pl boot '-Dspring-boot.run.profiles=elldev' '-Dspring-boot.run.jvmArguments=-Duser.timezone=UTC -Doracle.jdbc.timezoneAsRegion=false'
```

#### Opsi B: Menggunakan Windows Command Prompt (CMD)
```cmd
:: Set environment variables
set DB_USERNAME=kpi
set DB_PASSWORD=Kpidev26!!

:: Jalankan Spring Boot
mvn spring-boot:run -pl boot -Dspring-boot.run.profiles=elldev -Dspring-boot.run.jvmArguments="-Duser.timezone=UTC -Doracle.jdbc.timezoneAsRegion=false"
```

#### Opsi C: Menggunakan Bash (Linux / macOS)
```bash
# Set environment variables
export DB_USERNAME=kpi
export DB_PASSWORD='Kpidev26!!'

# Jalankan Spring Boot
mvn spring-boot:run -pl boot \
  -Dspring-boot.run.profiles=elldev \
  -Dspring-boot.run.jvmArguments="-Duser.timezone=UTC -Doracle.jdbc.timezoneAsRegion=false"
```

---

## 3. Hasil & Akses di Browser

Setelah aplikasi berhasil start (muncul log `Started BootApplication in ... seconds`):

- **URL Lokal**: [http://localhost:8119/kpi](http://localhost:8119/kpi)
- **Redirect Path**: `http://localhost:8119/kpi/dashboard`
- **Port Server**: `8119`
- **Context Path**: `/kpi`

### Akun Login Demo:
- **Admin**: Username `admin` | Password `admin123` (Role: ADMIN)
- **User**: Username `user` | Password `user123` (Role: USER)
