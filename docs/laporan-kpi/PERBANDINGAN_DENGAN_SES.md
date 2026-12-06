# Perbandingan Laporan KPI dengan Laporan SES (acuan)

Diukur pada 6 Des 2026 dari `docs/laporan/hasil` (SES) dan `docs/laporan-kpi` (KPI).

## 1. Angka

| Ukuran | SES (acuan) | KPI | Selisih |
|---|---|---|---|
| Halaman PDF (hasil konversi LibreOffice) | 168 | 79 | -89 |
| Kata naskah | 15.032 | 8.927 | -41% |
| Kata Bab IV | 6.901 | 3.588 | -48% |
| Gambar bercaption | 136 | 31 (semua diagram; 13 tangkapan layar belum ada) | -105 |
| Tabel | 20 | 13 | -7 |
| Modul Program (kode) | 8 | 4 | -4 |
| Sitasi jurnal terverifikasi | 22 jurnal + web (37 kunci unik) | 0 jurnal; 14 web | -22 |
| Penanda `[BUTUH INPUT]` | 2 | 29 | +27 |
| Kepatuhan Panduan | 37/37 | 37/37 | sama |
| Dokumen pustaka (`terverifikasi.json`, `.bib`, `.ris`, `RINGKASAN_RELEVANSI`, `CATATAN`) | lengkap | kerangka kosong | belum |

## 2. Bagian yang SAMA (setara acuan)
Persona dan identitas, bagian awal (sampul, persetujuan, pengesahan, pernyataan, kata pengantar), Bab II (disalin), format `.docx` dari cangkang yang sama, 37 pemeriksaan kepatuhan, caption/penomoran/sitasi otomatis, daftar isi, tabel, gambar, modul, lampiran, draw.io dua berkas, dokumentasi proses, atribusi kontributor lain, subbab batasan.

## 3. Bagian yang BELUM ADA (terblokir, butuh Anda atau akses)
| Bagian | Di SES | Di KPI | Yang diperlukan |
|---|---|---|---|
| Sitasi jurnal (Bab I, III) | 22 jurnal terverifikasi DOI | 12 penanda kosong | izinkan host jurnal (daftar di `referensi/CATATAN_PENCARIAN.md`) lalu pencarian manual diulang |
| Tangkapan layar aplikasi | ±60 gambar | 0 | jalankan aplikasi di komputer kantor; atau berikan `platform-2.0.0.jar` agar saya yang menangkap |
| Tangkapan layar portal lama | ada | 0 | dari jaringan kantor (10.10.1.187) |
| Pengujian fungsional | 122+38+115 uji lulus, 30 temuan | tidak ada (repo tanpa `src/test`) | uji perlu dibuat dan dijalankan pada aplikasi yang berjalan |
| Pengukuran kinerja | muatan 2,93→0,5 MB, waktu muat | tidak ada | ukur pada aplikasi lama dan baru |
| Lampiran 1–4 | surat, 21 logbook, penilaian, 9 foto | penanda kosong | bahan Anda |
| BPMN | ada | **belum dibuat** | dapat saya buat |
| DFD level 2 per proses | ada | **belum dibuat** | dapat saya buat |
| ERD sebelum | 2 ERD lama | tidak digambar (nama tabel identik, kata `DATABASE.md`) | dapat dibuat bila ada skema lama |

## 4. Bagian yang bisa DIMAKSIMALKAN tanpa blokir (usulan saya kerjakan)
1. **Bab IV diperdalam:** SES punya 4.1.1–4.1.2 (posisi, titik berangkat), analisis per keluhan a–e dengan bukti, perancangan a–g (termasuk BPMN), 4.2.7 pengujian 7 subbagian, 4.2.8 rekapitulasi temuan + dua tabel perbandingan. KPI hanya garis besar. Dapat ditambah: BPMN, DFD level 2, uraian tiap controller/service dan tabel kolom, rincian kronologi per komit, penelusuran tiap rute.
2. **Bab III diperluas:** SES punya 9 subbab teori (termasuk BPMN, pengujian statik/dinamis/tingkatan, otomasi); KPI 9 subbab tipis tanpa sitasi. Tambah BPMN, pengujian statik/dinamis dan tingkatan, uji antarmuka otomatis (Playwright).
3. **Pengujian nyata yang dapat saya jalankan:** pemeriksaan statik kode (grep aturan hak akses: setiap POST terlindungi, `canUpload` dipanggil sebelum tulis), analisis skema (FK, indeks), pemeriksaan DDL; pemeriksaan data H2 diperluas (rollover disimulasikan di H2 lalu hasilnya dihitung, ACL per PIC).
4. **Lampiran 5 dan 8:** potongan kode lebih banyak; tabel kolom lengkap tiap tabel KPI; daftar rute dan endpoint.
5. **Tabel dan gambar:** 7 tabel lagi dan lebih banyak modul program (target setara SES: ≥ 8).
6. **Tampilan diagram:** huruf pada cetakan ±5 pt (diputar); dapat dibesarkan dengan memperbesar fonta di `kit.py` dan menata ulang.
7. **ERD bersama platform** (APP_*) seperti SES `erd-bersama`.

## 5. Rekomendasi urutan
(1) izinkan host jurnal atau kirim PDF jurnal sendiri; (2) kirim jar `platform` atau tangkapan layar; (3) saya kerjakan butir 4.1–4.7 (BPMN, DFD-2, Bab III/IV diperdalam, uji statik) sekarang.

## Pembaruan setelah butir 4.1-4.7 dikerjakan

Dikerjakan: BPMN dan DFD level 2 (3 diagram baru, total 20 halaman draw.io); Bab III diperluas (Tabel 3.1 sumber informasi, Subbab 3.5 rancangan pengujian, BPMN/DFD-2 pada teori); Bab IV diperdalam (4.1.1/4.1.2, analisis a-f, inventaris komponen, sistem desain, perilaku `KpiFileController`, 4.2.6 dipecah menjadi uji statik, data, simulasi rollover, analisis skema, rekap temuan); lampiran bertambah (Tabel L.3 kolom lengkap, Lampiran 10 daftar 34 komit, 2 modul kode). Hasil build: 100 halaman, 37/37 pemeriksaan, 12 tabel dan 7 modul program pada Bab IV.

Tetap terblokir: pustaka jurnal, tangkapan layar, uji dinamis (aplikasi tidak dapat dibangun). Pengujian statik hanya memeriksa teks; simulasi rollover memakai SQL pada salinan H2, bukan job Quartz. Huruf diagram besar masih kecil saat dicetak (butir opsional 4.8 belum dikerjakan); ERD APP_* bersama (4.9) tidak dibuat karena sudah tercakup pada ERD-4.
