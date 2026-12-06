# Menjalankan KPI Portal Secara Lokal (H2 Offline + Data Produksi)

Panduan ini menjelaskan cara menjalankan **KPI Portal** di komputer lokal **tanpa Docker dan tanpa jaringan kantor**, menggunakan database **H2 file-based (`MODE=Oracle`)** yang berisi **100% data & PDF BLOB hasil konversi 1x dari `kpi_scope.dmp`**, ditambah migrasi SQL terbaru (`01`–`17`) dan seeder demo.

---

## 1. Prasyarat

- **JDK 25** (otomatis dideteksi di `~/scoop/apps/temurin25-jdk` oleh skrip)
- **Apache Maven 3.6+**
- **Docker Desktop** — **hanya dibutuhkan 1 kali** saat menjalankan `convert-dmp-to-h2.ps1`

---

## 2. Langkah 1 — Konversi 1x dari `kpi_scope.dmp` (Sekali Saja)

Nyalakan **Docker Desktop**, lalu jalankan dari root repo:

```powershell
powershell -ExecutionPolicy Bypass -File local/scripts/convert-dmp-to-h2.ps1
```

Skrip ini akan:
1. Menyalakan container sementara Oracle XE 11g dan me-mount `kpi_scope.dmp` secara *read-only* dari `..\belva\KPI\portal-kpi-local\local\db-backup`.
2. Mengimpor seluruh 21 tabel (463 PDF BLOB `APP_FILE`, 104 BLOB `KPI_DOC_HISTORY_T`, 466 dokumen, 577 pegawai HR, 242 target 2022–2026).
3. Menyalin dan memverifikasi byte-exact ke `local/data/kpi.mv.db`.
4. Menerapkan view H2 (`APP_PERSON` -> `KPI_HR_EMPLOYEE_T`, `APP_MENU_VIEW`, dll.), migrasi `01`–`17`, serta seeder akun demo & sample `KPI_CAPAIAN_T` (TW1–TW4).
5. Menyimpan snapshot bersih `local/data/kpi.mv.db.clean` lalu **mematikan & menghapus container Oracle**.

Setelah langkah ini selesai, **Docker Desktop dapat dimatikan selamanya**.

---

## 3. Langkah 2 — Menjalankan Aplikasi Harian (Tanpa Docker)

```powershell
powershell -ExecutionPolicy Bypass -File local/scripts/run-h2.ps1
```

Opsi tambahan:
- `-Reset` : mengembalikan database ke snapshot bersih sebelum start
- `-Port 8088` : mengganti port HTTP (default `8119`)
- `-SkipCompile` : langsung jalankan tanpa `mvn compile`

Buka di browser:
- **Aplikasi**: [http://localhost:8119/kpi](http://localhost:8119/kpi)
- **H2 Console**: [http://localhost:8119/kpi/h2-console](http://localhost:8119/kpi/h2-console) (JDBC URL: `jdbc:h2:file:./local/data/kpi;MODE=Oracle;DATABASE_TO_UPPER=TRUE;DEFAULT_NULL_ORDERING=HIGH;AUTO_SERVER=TRUE`, user `sa`, password kosong)

---

## 4. Akun Demo Lokal

| Username | Password | Role | Kegunaan Uji |
|---|---|---|---|
| `admin` | `admin123` | `ADMIN` | Akses penuh: Dashboard, Upload, Capaian, Requested, PIC Management (577 pegawai HR) |
| `user` | `user123` | `USER` | Karyawan tanpa PIC — untuk menguji alur *Request PIC* |
| `pic` | `user123` | `USER` | Karyawan ber-PIC (`IT Section`, `Engineering & Comm`, `Constr & Pre-Com`) — untuk uji Upload & Capaian non-admin |

---

## 5. Reset Cepat Data Lokal (< 2 Detik)

Setelah melakukan uji coba upload, hapus, atau approval PIC:

```powershell
powershell -ExecutionPolicy Bypass -File local/scripts/reset-h2.ps1
```
