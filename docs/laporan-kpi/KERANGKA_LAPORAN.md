# Kerangka Laporan KP — KPI Portal (Platform Indikator Kinerja Utama)

**Penyusun**: Belva Pranama Sriwibowo (202312066) · Teknik Informatika STITEK Bontang
**Tempat KP**: PT Badak NGL — Dept. Business Support, Section Information Technology
**Periode**: 3 Agustus – 30 November 2026 · **Bidang**: Web Programmer
**Acuan format**: *Panduan KP Untuk Mahasiswa — Jalur Magang 2021* (sama dengan laporan SES)
**Judul usulan**: *Pengembangan Aplikasi KPI Portal Mandiri Berbasis Spring Boot pada PT Badak NGL*

> **GATE A.** Dokumen ini harus disetujui sebelum naskah ditulis. Fase 0 selesai; bukti ada di `FAKTA_VERIFIKASI.md`.

---

## 1. Angka kunci terverifikasi

| Fakta | Nilai | Sumber |
|---|---|---|
| Stack | Java 25, Spring Boot 3.5.16, parent `skeleton`, pustaka `platform` 2.0.0, Thymeleaf, Quartz, Spring Security + LDAP, Oracle (ojdbc8) | `pom.xml`, `boot/pom.xml` |
| Kode KPI | 9 controller, 13 service, 7 model, ±5.531 baris Java | `wc -l` |
| Tabel | 13 tabel `KPI_*` + 15 tabel `APP_*` platform = 28 (H2) + 7 view | kueri H2 |
| Tabel baru oleh penulis | `KPI_PIC_REQUEST_T`, `KPI_PIC_REQUEST_D_T`, `KPI_CAPAIAN_T` | `sql/03`, `14`, `16` |
| Skrip migrasi | `sql/00`–`17` (17 berkas bernomor, ditambah SyncElldev.java, SyncElprd.java, elldev_views_backup.sql) | `ls sql` |
| Data hasil migrasi (lokal) | 466 dokumen (463 aktif, 3 terhapus), 577 pegawai, 262 target 2022–2026, 511 hak PIC, 10 capaian | kueri H2 |
| Data portal lama (3 Sep) | 506 dokumen (80 dihapus), 242 target, 483 hak PIC, 26 PIC, 2.196 MB BLOB | `sql/DATABASE.md` |
| Pindah DB | Oracle 11g XE schema bersama `BADAK_UTIL` → Oracle 19c schema khusus `KPI@ELLDEV` | `sql/DATABASE.md` |
| Rilis ELLPRD | **belum dijalankan** | `sql/README.md` |
| Commit | 34 (1 Sep – 7 Des 2026): penulis 30, `umrhkm` 4 | `git log` |

## 2. Konflik brief vs kode — keputusan Anda

| # | Masalah | Pilihan |
|---|---|---|
| K1 | **Hibernate**: kode KPI memakai `JdbcTemplate`, bukan JPA | (a) tulis apa adanya: Hibernate/JPA disediakan skeleton, akses data KPI via JdbcTemplate **[disarankan]**; (b) migrasikan ke JPA dulu (di luar laporan) |
| K2 | **Portal lama PHP native & penyimpanan lokal tanpa database**: dokumen Anda sendiri (`sql/DATABASE.md`) menulis portal 8117 = WAR + Oracle XE (BLOB di `APP_FILE`) | Jelaskan: apakah "KPI di portal" yang dimaksud berbeda dari 8117? Tanpa penjelasan, naskah hanya menulis yang terbukti dan menandai sisanya "keterangan pengguna" |
| K3 | **Tidak bisa hapus** setelah unggah: data lama punya 80 dokumen berstatus `D` | Tulis sebagai keterangan pengguna, atau beri penjelasan (mis. hanya DBA/admin yang bisa) |
| K4 | `DDL_*.sql`/`INSERT_TABLE.sql` di akar repo kelihatan bukan milik KPI | Dikecualikan dari laporan kecuali Anda bilang lain |

## 3. Alur argumen

```
Masalah portal KPI lama (6 butir brief)           → BAB I.1, BAB IV.2.1
  ketergantungan portal · non-standar IT · akses terbuka tanpa batas tanggung jawab
  · tak bisa hapus · desain tak konsisten antar tahun · hitung manual & dokumen buka tab baru
          ↓
Analisis keadaan awal                              → BAB IV.2.1 (a–f)
          ↓
Solusi: aplikasi mandiri, stack standar IT Badak   → BAB IV.2.2 – 2.5
  1. Spring Boot di atas skeleton + platform, DB Oracle schema khusus KPI
  2. Login LDAP + ACL per unit kerja; unggah/hapus hanya PIC pemilik
  3. Landing publik + katalog + viewer modal↔sidebar
  4. Tab Capaian (input manual) · Request PIC · pelepasan PIC oleh admin · rollover tahun (Quartz)
          ↓
Pengujian & hasil → BAB IV.2.6–2.7 → Batasan jujur (ELLPRD belum, uji lokal H2) → BAB V
```

## 4. Kerangka rinci + target halaman (isi ≥ 40 halaman)

**Bagian awal (romawi)** ±12 hlm: Sampul · Persetujuan Dosen · Pengesahan · Pernyataan Keaslian · Kata Pengantar (salin SES, ganti judul) · Daftar Isi/Tabel/Gambar/Modul Program/Lampiran.

| Bab | Isi | Target |
|---|---|---|
| **I** Pendahuluan | 1.1 Latar belakang (objek vital → KPI objektif → enam masalah + sitasi) · 1.2 Tujuan/Manfaat · 1.3 Lingkup (Web Programmer; dibatasi pada KPI Portal) & batasan · 1.4 Waktu/tempat (Tabel 1.1) | ±5 |
| **II** Gambaran Umum | Salin dari SES (sejarah, struktur, visi-misi, budaya, logo, teknologi). Hanya 2.6 ditambah satu paragraf KPI Portal | ±6 |
| **III** Metodologi | 3.1 Landasan teori: KPI/BSC · MVC & Spring Boot · akses data (JdbcTemplate vs ORM, sesuai K1) · Oracle & migrasi skema · LDAP & RBAC · PDF.js/viewer · Quartz · BPMN/DFD/UC/FOD/ERD · pengujian statik/dinamis/otomatis. 3.2 Metode pengumpulan informasi. 3.3 Metode pengembangan (sesuai bukti git: iteratif per fitur + migrasi SQL bernomor) | ±9 |
| **IV** Hasil & Kegiatan | **4.1** Deskripsi kegiatan + kronologi (Tabel dari git, atribusi `umrhkm`) · **4.2.1** Analisis keadaan awal (a–f = enam masalah) · **4.2.2** Perancangan (arsitektur, BPMN, DFD 0–2, UC, FOD, status Request PIC, ERD) · **4.2.3** Implementasi basis data (migrasi 8117→ELLDEV, skrip 00–17, H2 lokal) · **4.2.4** Implementasi web per modul (auth+LDAP, dashboard & katalog, unggah/hapus per PIC, viewer modal/sidebar, capaian, Request PIC, admin PIC, rollover) + cuplikan kode · **4.2.5** Keamanan & audit · **4.2.6** Pengujian · **4.2.7** Pembahasan sebelum/sesudah (6 masalah) · **4.2.8** Batasan | ±25 |
| **V** Penutup | Kesimpulan (jawab tujuan satu per satu); saran **untuk mahasiswa KP berikutnya** | ±3 |
| Daftar Pustaka | ≥ 24 referensi IEEE, terverifikasi DOI, urut kemunculan | ±3 |
| Lampiran | L1 Surat keterangan · L2 Form kehadiran · L3 Penilaian lapangan · L4 Foto kegiatan · L5 Kode sumber · L6 Diagram lengkap · L7 Tangkapan layar · L8 Tabel skema · L9 Berkas pendukung | — |

## 5. Daftar gambar dan cara pembuatan

| Gambar | Cara | Status |
|---|---|---|
| Arsitektur sebelum vs sesudah | draw.io | saya buat |
| BPMN proses KPI | draw.io | saya buat |
| DFD 0, 1, 2 (per proses) | draw.io | saya buat |
| Use Case (persona: publik, karyawan, PIC, admin) | draw.io | saya buat |
| FOD per modul (unggah, request PIC, capaian, rollover) | draw.io | saya buat |
| Status Request PIC & dokumen | draw.io | saya buat |
| ERD sesudah (dari `sql/11` + `14`) | draw.io, dibangkitkan dari DDL | saya buat |
| ERD sebelum (BADAK_UTIL) | dari `sql/DATABASE.md` | saya buat bila data cukup; kalau tidak, ditandai |
| Perbandingan alur sebelum/sesudah | draw.io | saya buat |
| Screenshot aplikasi (±16 halaman) | Playwright | **BLOKIR**, lihat §6 |
| Screenshot portal lama | — | **[BUTUH INPUT]** |

## 6. Blokir dan [BUTUH INPUT]

**Blokir teknis (Fase 4 screenshot):** `com.badaklng:platform` 2.0.0 hanya ada di `gitea.badaklng.com`, yang tidak terjangkau dari sini, dan `~/.m2` kosong. Tanpa jar itu aplikasi tidak dapat dibangun. Opsi:
 (a) Anda unggah `platform-2.0.0.jar` + `ojdbc8-19.3.0.0.jar` (atau `~/.m2` terkompres) ke repo/sesi;
 (b) Anda jalankan skrip tangkap layar (saya buatkan) di komputer Anda, lalu kirim PNG-nya;
 (c) laporan memakai diagram dan cuplikan kode saja, lalu bagian screenshot ditandai `[BUTUH INPUT]`.

**[BUTUH INPUT] seperti SES:** tanda tangan & materai, tanggal, foto kegiatan, surat keterangan, form kehadiran, penilaian lapangan, screenshot portal lama, bukti kondisi portal lama (K2/K3), foto kegiatan SES di `docs/laporan/kegiatan/` hanya bila relevan.

**Privasi:** 577 nama pegawai dan nama dokumen internal pada screenshot akan disamarkan.

## 7. Keputusan yang saya minta

1. Judul usulan di atas: setuju atau ganti?
2. K1–K3: pilih penanganan (rekomendasi saya: K1(a), K2/K3 ditulis sebagai keterangan pengguna sampai Anda beri bukti).
3. Screenshot: pilih (a), (b), atau (c).
4. Boleh foto kegiatan SES dipakai ulang?
5. Pustaka: pakai jalur Crossref/OpenAlex/DOAJ (tidak ada MCP Publish or Perish di sesi ini)? Bila Anda punya MCP PoP di komputer lain, beri tahu.
