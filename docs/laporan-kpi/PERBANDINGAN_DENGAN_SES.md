# Perbandingan Laporan KPI dengan Laporan SES (acuan)

Diukur ulang 7 Des 2026 dari `docs/laporan/hasil` (SES) dan `docs/laporan-kpi` (KPI).

## 1. Angka

| Ukuran | SES | KPI | Catatan |
|---|---|---|---|
| Halaman PDF (Word) | 168 | 135 | Selisih terutama lampiran foto kegiatan, surat/penilaian, dan tidak adanya BPMN/uji kinerja |
| Tabel | 20 | 21 | Melebihi (setelah penambahan Tabel 4.10–4.11 & penomoran ulang Lampiran) |
| Gambar bercaption | 140 | 58 | Seluruh 15 tangkapan layar aplikasi KPI sudah terisi (tanpa penanda butuh input) |
| Modul Program | 8 | 9 | Setara |
| Jurnal terverifikasi | 22 jurnal + web | 18 jurnal *open access* + 14 web = 32 entri | Dalam batas maksimal 20 jurnal |
| `[BUTUH INPUT]` | 2 | 3 | Hanya bahan fisik penulis (Lampiran 1, 3, 4) |
| Kepatuhan Panduan | 37/37 | 37/37 | Sama |

## 2. Yang sudah setara
- Bagian awal (sampul, persetujuan, pengesahan, pernyataan, kata pengantar, margin, font, logo, penomoran Romawi) identik tata letaknya dengan SES (hanya judul dan ringkasan proyek di Kata Pengantar yang disesuaikan).
- Bab II disalin dari SES beserta gambar (`logo-badak.jpeg`, `struktur-badak.jpeg`, `unit-kerja-kp.png`) dan sitasi webnya; 4 kalimat konteks proyek disesuaikan ke KPI Portal (sesuai aturan A.4).
- Lampiran 2 menyalin 21 halaman `logbook-01.jpg`..`logbook-21.jpg` dan caption `Gambar L.1`..`L.21` dari SES apa adanya. **Catatan**: isi pindaian `logbook-01..21.jpg` masih menyebut kegiatan proyek SES — tidak diubah sesuai aturan A.4.
- Pengujian dinamis berjalan penuh pada aplikasi profil H2 (13/13 uji JUnit 5 lulus + uji rute HTTP), ditambah 15 tangkapan layar aplikasi berjalan yang disamarkan.
- Daftar Pustaka gaya IEEE (18 jurnal *open access* terverifikasi + 14 web, tanpa sitasi yatim).

## 3. Perbedaan yang disengaja
- BPMN dihapus (permintaan penulis); SES memilikinya.
- Aplikasi lama hanya narasi, tanpa tangkapan layar (permintaan penulis).
- Tanpa bab perbaikan kinerja dan pengukuran: KPI tidak punya data ukur.
- Bab II menyesuaikan 4 kalimat konteks proyek dari Security Suite (SES) ke KPI Portal.

## 4. Yang belum selesai (lingkungan produksi / bahan fisik)
| Bagian | Alasan | Diperlukan |
|---|---|---|
| Uji pada Oracle 19c penuh, LDAP perusahaan, Quartz 01.00, rilis ELLPRD | Verifikasi dilakukan pada H2 lokal (`MODE=Oracle`, 2 FK) | Lingkungan kantor / ELLPRD |
| Surat keterangan (Lampiran 1), Form Penilaian (Lampiran 3), Foto kegiatan (Lampiran 4) | Bahan fisik dari penulis | Pindaian/foto dari penulis |
| Pindaian `logbook-01..21.jpg` di Lampiran 2 | Disalin dari SES (menyebut kegiatan SES) | Konfirmasi penulis bila ingin diganti pindaian khusus KPI |
