# Panduan Setup & Menjalankan KPI Portal di Local Browser

Dokumen ini berisi panduan lengkap untuk membangun (*build*), menjalankan (*run*), dan mengakses aplikasi **KPI Portal (Key Performance Indicator)** pada browser lokal.

---

## 1. Prasyarat Sistem (*Prerequisites*)

Pastikan perangkat lokal sudah terinstal:
- **Java Development Kit (JDK)**: Versi 17 (Cek: `java -version`)
- **Apache Maven**: Versi 3.6+ (Cek: `mvn -version`)
- **Web Browser Modern**: Google Chrome, Microsoft Edge, atau Mozilla Firefox

---

## 2. Pilihan Profil Aplikasi (*Spring Profiles*)

Aplikasi mendukung 2 profil utama untuk penggunaan lokal:

| Profil | Deskripsi | Database | LDAP |
|---|---|---|---|
| **`dev`** | Menggunakan koneksi database Oracle lokal/kantor | Oracle (JdbcTemplate) | Aktif (Fallback Local) |
| **`h2`** | Mode demo standalone tanpa perlu Oracle / jaringan kantor | In-Memory H2 (`MODE=Oracle`) | Dinonaktifkan (Local Auth) |

---

## 3. Langkah Build Proyek (*Packaging*)

Buka terminal (PowerShell atau Command Prompt) di direktori `portal-kpi`:

```powershell
cd "d:\KOD ING\KPI\portal-kpi"
```

### A. Build untuk Profil `dev` (Default / Oracle)
```powershell
mvn -Pdev clean package -DskipTests
```

### B. Build untuk Profil `h2` (Demo Standalone)
```powershell
mvn -Ph2 clean package -DskipTests
```

> File archive akan dihasilkan pada: `target/kpi.war`

---

## 4. Menjalankan Aplikasi (*Run Server*)

### A. Menjalankan di Terminal Aktif (Port `8088`)

**Opsi 1: Menjalankan dengan Profil `dev`**
```powershell
java -jar "target/kpi.war" --spring.profiles.active=dev --server.port=8088
```

**Opsi 2: Menjalankan dengan Profil `h2` (Stand-alone Demo)**
```powershell
java -jar "target/kpi.war" --spring.profiles.active=h2 --server.port=8088
```

> **Catatan Penting:** 
> - Jangan tutup jendela terminal setelah menjalankan perintah di atas agar server tetap berjalan (*keep terminal open*).
> - Tunggu hingga muncul log: `Started KpiApplication in XX.XXX seconds`.

---

## 5. URL Akses di Browser Lokal

Setelah server berjalan, buka URL berikut di browser:

### 🏠 Halaman Utama (KPI Grid)
- **Default / 2025**: [http://localhost:8088/kpi/2025/index.html](http://localhost:8088/kpi/2025/index.html) *(atau [http://localhost:8088/kpi/](http://localhost:8088/kpi/))*
- **Tahun 2026**: [http://localhost:8088/kpi/2026/index.html](http://localhost:8088/kpi/2026/index.html)
- **Tahun 2024**: [http://localhost:8088/kpi/2024/index.html](http://localhost:8088/kpi/2024/index.html)
- **Tahun 2023**: [http://localhost:8088/kpi/2023/index.html](http://localhost:8088/kpi/2023/index.html)
- **Tahun 2022**: [http://localhost:8088/kpi/2022/index.html](http://localhost:8088/kpi/2022/index.html)

### ⚙️ Halaman Pengaturan PIC (Person In Charge)
- **Pengaturan PIC 2025**: [http://localhost:8088/kpi/2025/pic.html](http://localhost:8088/kpi/2025/pic.html)
- **Pengaturan PIC 2026**: [http://localhost:8088/kpi/2026/pic.html](http://localhost:8088/kpi/2026/pic.html)
- **Pengaturan PIC 2022**: [http://localhost:8088/kpi/2022/pic.html](http://localhost:8088/kpi/2022/pic.html)

---

## 6. Kredensial & Autentikasi (*Login & Badges*)

| Tipe Akun | Username / Badge | Password | Keterangan |
|---|---|---|---|
| **Administrator** | `admin` | `admin123` | Hak akses penuh (Bypass ACL & manajemen) |
| **PIC / Staff** | Nomor Badge (mis. `132083`, `132247`, `132509`, `134448`, `133114`, `132885`, `132001`, `130938`, `132901`) | *Badge-Only* / LDAP | Upload/Delete dokumen sesuai section |

---

## 7. Fitur Utama yang Telah Diperbarui

1. **Pengaturan PIC Bersih & Terfokus (`pic.html`)**:
   - Bagian *"Akses Posisi (View)"* sudah dihapus total.
   - Fokus hanya pada Form Penetapan PIC dan Tabel Daftar PIC Terdaftar.
2. **Sinkronisasi Multi-Tahun (2022 s/d 2026)**:
   - Layout identik dan data tersinkronisasi antar tahun.
   - Deteksi tahun dinamis pada URL path dan navigasi menu samping (`go_menu2020.js`).
3. **Modal Upload Dokumen dengan Detail LDAP**:
   - Saat memasukkan nomor badge, card info LDAP otomatis menampilkan:
     - Nama Lengkap PIC
     - Nomor Badge / ID
     - Departemen / Unit Kerja
     - Jabatan / Posisi
4. **Hapus Dokumen Per-File & Modal PDF Viewer**:
   - Ikon tempat sampah (*trash icon*) pada setiap pill file dokumen untuk menghapus file secara spesifik.
   - Klik pada pill dokumen membuka pratinjau PDF langsung di dalam **Modal Dialog Viewer** tanpa membuka tab baru.

---

## 8. Pemecahan Masalah (*Troubleshooting*)

- **Port bentrok / `Address already in use`**:
  Hentikan proses yang berjalan di port 8088 via PowerShell:
  ```powershell
  Get-Process -Name java | Stop-Process -Force
  ```
- **Tampilan CSS/JS tidak terupdate di browser**:
  Lakukan *Hard Refresh* di browser: tekan `Ctrl + Shift + R` atau `Ctrl + F5`.
