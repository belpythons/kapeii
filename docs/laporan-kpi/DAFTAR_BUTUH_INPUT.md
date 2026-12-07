# Daftar [BUTUH INPUT] — Laporan KP KPI Portal

Naskah memuat **3 penanda** (hasil `cek_kepatuhan.py`, 37/37 lulus), seluruhnya berupa berkas pindaian/foto fisik dari penulis.

## A. Bahan dari penulis (tidak dapat dihasilkan AI)
| Bahan | Tempat | Berkas yang diharapkan |
|---|---|---|
| Tanda tangan, materai, tanggal pada halaman persetujuan, pengesahan, pernyataan, kata pengantar | Bagian awal | diisi manual setelah cetak |
| Surat keterangan telah melaksanakan KP | Lampiran 1 | pindaian |
| Form Penilaian Lapangan (TI-SOP-17/FM-02) | Lampiran 3 | pindaian |
| Foto kegiatan | Lampiran 4 | `gambar/kegiatan-kpi-01.jpg` dst. |
| Halaman pembatas hijau berlogo STITEK | Pencetakan | manual |

## B. Sudah selesai pada tahap penyusunan ini
- **Lampiran 2**: 21 halaman pindaian `gambar/logbook-01.jpg` .. `logbook-21.jpg` disalin dari laporan SES (`docs/laporan/hasil/`). Penanda kegiatan Agustus di Bab I.4 dan IV.1.2 sudah disesuaikan ke Lampiran 2.
- **Tangkapan layar aplikasi baru (15 berkas)**: `ss-login.png`, `ss-dashboard-publik.png`, `ss-dashboard-pohon.png`, `ss-viewer-modal.png`, `ss-viewer-sidebar.png`, `ss-upload.png`, `ss-upload-ditolak.png`, `ss-hapus.png`, `ss-capaian.png`, `ss-pic-request.png`, `ss-admin-request.png`, `ss-penolakan-popup.png`, `ss-admin-pic.png` (Subbab 4.2.4), serta `ss-dashboard-sempit.png` dan `ss-galat.png` (Lampiran 7), seluruhnya telah diambil dari aplikasi H2 berjalan dan disamarkan dengan Pillow.
- **Build & uji dinamis**: `mvn -Ph2 test` pada modul `boot` (JDK 25 + `platform` 2.0.0) lulus 13/13 uji (`bukti/mvn-test.txt`), dan uji rute HTTP pada aplikasi berjalan tersimpan di `bukti/uji-rute.txt`.
- **Sitasi jurnal *open access***: 18 artikel jurnal terverifikasi *open access* (`is_oa = true` di OpenAlex + Crossref + `periksa_sitasi.py` lulus, `bukti/periksa-sitasi.txt`).
