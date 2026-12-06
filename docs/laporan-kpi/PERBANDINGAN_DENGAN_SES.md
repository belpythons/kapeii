# Perbandingan Laporan KPI dengan Laporan SES (acuan)

Diukur ulang 6 Des 2026 dari `docs/laporan/hasil` (SES) dan `docs/laporan-kpi` (KPI).

## 1. Angka

| Ukuran | SES | KPI | Catatan |
|---|---|---|---|
| Halaman PDF (LibreOffice) | 168 | 106 | Selisih terutama lampiran (pindaian logbook, foto, tangkapan layar) |
| Kata naskah | 15.032 | 15.618 | KPI sudah setara |
| Kata Bab IV | 6.901 | 6.794 | Setara |
| Tabel | 20 | 27 | Melebihi |
| Gambar bercaption | 140 (60 di Bab IV, 77 di lampiran) | 41 (11 di antaranya penanda tangkapan layar) | Kurang tangkapan layar |
| Modul Program | 8 | 9 | Setara |
| Jurnal terverifikasi | 22 jurnal + web | 18 jurnal + 14 web = 32 entri | Dalam batas maksimal 20 jurnal |
| `[BUTUH INPUT]` | 2 | 56 | Bahan yang hanya penulis punya |
| Kepatuhan Panduan | 37/37 | 37/37 | Sama |

## 2. Yang sudah setara
Persona dan identitas, bagian awal, Bab II, format `.docx` dari cangkang sama, 37 pemeriksaan, penomoran otomatis, daftar isi, draw.io dua berkas (19 halaman, huruf cetak di atas 8 pt), pola sitasi (18 jurnal dinomori menurut kemunculan, tanpa sitasi yatim), dokumen pustaka (`terverifikasi.json`, `.bib`, `.ris`, `RINGKASAN_RELEVANSI`, `JURNAL_DIPAKAI`, `CATATAN_PENCARIAN`), logbook mingguan Lampiran 2 dari git log, pengujian dinamis (11 uji JUnit pada salinan H2), batasan jujur dan atribusi kontributor.

## 3. Perbedaan yang disengaja
- BPMN dihapus (permintaan penulis); SES memilikinya.
- Aplikasi lama hanya narasi, tanpa tangkapan layar (permintaan penulis).
- Tanpa bab perbaikan kinerja dan pengukuran: KPI tidak punya data ukur.

## 4. Yang belum selesai
| Bagian | Alasan | Diperlukan |
|---|---|---|
| Tangkapan layar aplikasi baru (11 penanda) | Platform jar internal dan JDK 25 tidak ada di lingkungan ini | Jar `platform` 2.0.0 + JDK 25, atau tangkapan layar dari penulis |
| Uji antarmuka Playwright, persetujuan ajuan PIC, pemicu Quartz, FK Oracle | Bergantung aplikasi utuh atau Oracle | Aplikasi berjalan |
| Jumlah uji | SES 122+38+115 uji; KPI 11 | Aplikasi berjalan untuk uji sistem |
| Pengukuran kinerja | Tidak ada pengukuran | Opsional |
| Logbook minggu 1–4 dan 10–18, paraf pembimbing | Tidak ada komit pada minggu itu; bukan dari logbook SES | Isi penulis |
| Surat keterangan, penilaian lapangan, foto, status komit 7 Desember | Hanya penulis | Isi penulis |
| Dukungan sitasi | Hanya dari abstrak, bukan teks penuh | Bacaan penulis bila ingin lebih kuat |
