# Dokumentasi Proses — Laporan KP KPI Portal

## Mengulang dari nol
```bash
cd docs/laporan-kpi
python3 diagram/gen_diagram_kpi.py     # KPI.drawio, KPI-LENGKAP.drawio, diagram/svg/*.svg
node diagram/render_png.js             # PNG skala 2
python3 build_laporan.py               # LAPORAN_KP_BELVA_202312066_KPI.docx (pandoc dari PATH, LibreOffice untuk daftar isi)
python3 cek_kepatuhan.py               # 37 pemeriksaan, tulis CEK_KEPATUHAN_PANDUAN.md
```
Pustaka: `python3 referensi/cari_pustaka.py` (pencarian Crossref/OpenAlex/DOAJ), `python3 referensi/verifikasi_pustaka.py` (18 DOI terpilih menjadi `terverifikasi.json`, `.bib`, `.ris`), `python3 referensi/abstrak.py` (abstrak untuk mencocokkan klaim).
Uji dinamis: `cd uji && mvn test` (11 uji JUnit 5 pada salinan H2; membutuhkan `local/data/kpi.mv.db.clean` dari `git lfs pull`).
Pemeriksaan data H2: salin `local/data/kpi.mv.db.clean` ke direktori kerja sebagai `kpi.mv.db`, jalankan `cek_data_h2.sql` dengan `org.h2.tools.RunScript` (H2 2.3.232, `MODE=Oracle`).

## Berkas
| Berkas | Fungsi |
|---|---|
| `FAKTA_VERIFIKASI.md`, `KERANGKA_LAPORAN.md` | Fakta terverifikasi dan kerangka (Fase 0–1) |
| `diagram/kit.py`, `ddl.py`, `gen_diagram_kpi.py`, `render_png.js` | Satu model menjadi `.drawio`, SVG, dan PNG; ERD dibaca dari `sql/11`, `13`, `14` |
| `naskah/*.md` | Awal, bab I–V, lampiran; Bab II disalin dari SES dengan penyesuaian |
| `build_laporan.py`, `cek_kepatuhan.py`, `perbarui_toc_lo.py` | Salinan skrip SES yang disesuaikan |
| `referensi/` | Cangkang `.docx`, `referensi_web.json` (14 sumber web), `terverifikasi.json` (18 jurnal), `.bib`, `.ris`, skrip pencarian dan verifikasi |
| `uji/` | Harness Maven: JUnit 5 + H2 terhadap kode repositori, service akses, dan rollover |
| `DAFTAR_BUTUH_INPUT.md` | Bahan yang harus disediakan penulis |

## Penyesuaian dari skrip SES
- pandoc dicari dari PATH (SES: jalur Windows tetap).
- Daftar isi diperbarui lewat LibreOffice UNO (SES: Word/pywin32). LibreOffice menggabungkan satu section kosong dan mengubah format nomor halaman menjadi desimal, sehingga `build_laporan.py` memulihkan format romawi/latin/lampiran sesudahnya (`_pulihkan_nomor`). Variabel `SKIP_LO=1` melewati langkah ini.
- Sumber gambar hanya `gambar/` (SES: tiga folder).

## Pembaruan lanjutan (7 Des 2026)
- **Lampiran 2**: Disalin dari SES (`logbook-01.jpg`..`logbook-21.jpg`); tabel logbook mingguan tulisan agen dihapus dan `Tabel L.n` dinomori ulang (`Tabel L.1`..`L.5`).
- **Build & Uji Dinamis**: `mvn -Ph2 test` dijalankan di modul `boot` dengan JDK 25.0.2 dan `platform` 2.0.0 (13/13 lulus, `bukti/mvn-test.txt`), ditambah uji rute HTTP (`bukti/uji-rute.txt`).
- **Tangkapan layar**: `tangkap_layar.js` (Playwright Chromium, `1366x768` skala 2 + `390x844`) menghasilkan 15 tangkapan layar yang disamarkan dengan Pillow dan disisipkan ke Subbab 4.2.4 dan Lampiran 7.
- **Pustaka & Sitasi**: 2 entri tertutup (`vial2019`, `gupta2018`) diganti dengan entri *open access* (`riyanto2023`, `adiatma2026`); pemeriksaan otomatis lewat `python docs/laporan-kpi/periksa_sitasi.py` (`bukti/periksa-sitasi.txt`).
- **Build akhir**: `python docs/laporan-kpi/build_laporan.py` (Word memperbarui Daftar Isi), `python docs/laporan-kpi/cek_kepatuhan.py` -> **37/37 lulus**, PDF Word **135 halaman**.
| Hook privasi menolak skrip SES yang memuat surel | Skrip tidak disalin | Skrip pustaka ditulis ulang tanpa data pribadi |
| Aplikasi utuh tidak dapat dijalankan (platform jar internal, JDK 25) | Tanpa tangkapan layar aplikasi baru, tanpa uji Playwright, tanpa uji persetujuan PIC dan Quartz | Dilaporkan; uji dinamis memakai harness H2 |
| Snapshot H2 berupa penunjuk LFS | Data tidak terbaca | `git lfs pull` (570 MB) |

## Keputusan
Judul "Pengembangan Aplikasi KPI Portal Mandiri Berbasis Spring Boot pada PT Badak NGL"; aplikasi lama hanya dinarasikan (tanpa tangkapan layar); hitungan "maksimal 20 jurnal" hanya artikel jurnal (18), 14 sumber web Bab II dihitung terpisah (32 entri Daftar Pustaka); logbook Lampiran 2 disusun dari git log, minggu tanpa komit ditandai; kode KPI ditulis apa adanya (`JdbcTemplate`, bukan Hibernate); kondisi portal lama ditulis sebagai keterangan pengguna tanpa angka; `DDL_*.sql` dan `INSERT_TABLE.sql` di akar dikecualikan; foto kegiatan dan lampiran resmi diisi penulis.

## Keterbatasan diagram
Diagram (19 halaman, BPMN dihapus atas permintaan) ditata ulang agar huruf pada cetakan di atas 8 pt. Versi resolusi penuh ada di `gambar/` dan `KPI-LENGKAP.drawio`.

## Skrip pengujian
- `python3 uji_statik.py` : pengujian statik penjaga rute (Subbab 4.2.6).
- `uji_rollover_h2.sql` : simulasi pergantian tahun; jalankan HANYA pada salinan H2 (bukan berkas asli).
