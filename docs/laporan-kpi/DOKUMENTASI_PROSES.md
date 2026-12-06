# Dokumentasi Proses — Laporan KP KPI Portal

## Mengulang dari nol
```bash
cd docs/laporan-kpi
python3 diagram/gen_diagram_kpi.py     # KPI.drawio, KPI-LENGKAP.drawio, diagram/svg/*.svg
node diagram/render_png.js             # PNG skala 2
python3 build_laporan.py               # LAPORAN_KP_BELVA_202312066_KPI.docx (pandoc dari PATH, LibreOffice untuk daftar isi)
python3 cek_kepatuhan.py               # 37 pemeriksaan, tulis CEK_KEPATUHAN_PANDUAN.md
```
Pemeriksaan data H2: salin `local/data/kpi.mv.db.clean` ke direktori kerja sebagai `kpi.mv.db`, jalankan `cek_data_h2.sql` dengan `org.h2.tools.RunScript` (H2 2.3.232, `MODE=Oracle`).

## Berkas
| Berkas | Fungsi |
|---|---|
| `FAKTA_VERIFIKASI.md`, `KERANGKA_LAPORAN.md` | Fakta terverifikasi dan kerangka (Fase 0–1) |
| `diagram/kit.py`, `ddl.py`, `gen_diagram_kpi.py`, `render_png.js` | Satu model menjadi `.drawio`, SVG, dan PNG; ERD dibaca dari `sql/11`, `13`, `14` |
| `naskah/*.md` | Awal, bab I–V, lampiran; Bab II disalin dari SES dengan penyesuaian |
| `build_laporan.py`, `cek_kepatuhan.py`, `perbarui_toc_lo.py` | Salinan skrip SES yang disesuaikan |
| `referensi/` | Cangkang `.docx`, `referensi_web.json` (sumber web perusahaan), dokumen pustaka (kosong terverifikasi) |
| `DAFTAR_BUTUH_INPUT.md` | Bahan yang harus disediakan penulis |

## Penyesuaian dari skrip SES
- pandoc dicari dari PATH (SES: jalur Windows tetap).
- Daftar isi diperbarui lewat LibreOffice UNO (SES: Word/pywin32). LibreOffice menggabungkan satu section kosong dan mengubah format nomor halaman menjadi desimal, sehingga `build_laporan.py` memulihkan format romawi/latin/lampiran sesudahnya (`_pulihkan_nomor`). Variabel `SKIP_LO=1` melewati langkah ini.
- Sumber gambar hanya `gambar/` (SES: tiga folder).

## Blokir yang ditemui
| Blokir | Dampak | Penanganan |
|---|---|---|
| Proxy lingkungan: WebFetch `ENOTFOUND` untuk seluruh host jurnal | 0 pustaka terverifikasi | Penanda `BUTUH INPUT`; daftar host di `referensi/CATATAN_PENCARIAN.md` |
| `com.badaklng:platform` 2.0.0 hanya di Gitea internal (tidak terjangkau); `kpi.war` hanya penunjuk LFS | Aplikasi tidak dapat dibangun, tanpa tangkapan layar dan uji fungsional | Dilaporkan sebagai batasan; pemeriksaan data memakai H2 |
| Hook privasi menolak perintah yang memuat data pengguna pada skrip | Skrip SES (`verifikasi_pustaka.py`, `cari_pustaka.py`) tidak disalin | Pustaka dikerjakan manual, tanpa skrip API |
| Snapshot H2 berupa penunjuk LFS | Data tidak terbaca | `git lfs pull` (570 MB) |

## Keputusan
Judul "Pengembangan Aplikasi KPI Portal Mandiri Berbasis Spring Boot pada PT Badak NGL"; kode KPI ditulis apa adanya (`JdbcTemplate`, bukan Hibernate); kondisi portal lama ditulis sebagai keterangan pengguna tanpa angka; `DDL_*.sql` dan `INSERT_TABLE.sql` di akar dikecualikan; foto kegiatan dan lampiran resmi diisi penulis.

## Keterbatasan diagram
Diagram lebar diputar 90 derajat pada halaman agar muat; ukuran huruf pada cetakan sekitar 5 pt. Versi resolusi penuh ada di `gambar/` dan `KPI-LENGKAP.drawio`.

## Skrip pengujian
- `python3 uji_statik.py` : pengujian statik penjaga rute (Subbab 4.2.6).
- `uji_rollover_h2.sql` : simulasi pergantian tahun; jalankan HANYA pada salinan H2 (bukan berkas asli).
