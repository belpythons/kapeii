# Daftar [BUTUH INPUT] — Laporan KP KPI Portal

Naskah memuat 56 penanda (hasil `cek_kepatuhan.py`). Dikelompokkan menurut siapa yang harus mengisi.

## A. Bahan dari penulis (tidak dapat dihasilkan AI)
| Bahan | Tempat | Berkas yang diharapkan |
|---|---|---|
| Tanda tangan, materai, tanggal pada halaman persetujuan, pengesahan, pernyataan, kata pengantar | Bagian awal | diisi manual setelah cetak |
| Surat keterangan telah melaksanakan KP | Lampiran 1 | pindaian |
| Logbook mingguan: isi minggu 1-4 dan 10-18, paraf pembimbing tiap baris; pindaian formulir harian (opsional) | Lampiran 2 | `gambar/logbook-01.jpg` dst. |
| Form Penilaian Lapangan (TI-SOP-17/FM-02) | Lampiran 3 | pindaian |
| Foto kegiatan | Lampiran 4 | `gambar/kegiatan-kpi-01.jpg` dst. |
| Halaman pembatas hijau berlogo STITEK | Pencetakan | manual |

## B. Tangkapan layar aplikasi baru (aplikasi tidak dapat dibangun di lingkungan penyusunan: pustaka `platform` hanya di Gitea internal dan JDK 25 tidak tersedia)
`ss-login.png`, `ss-dashboard-publik.png`, `ss-dashboard-pohon.png`, `ss-viewer-modal.png`, `ss-viewer-sidebar.png`, `ss-upload.png`, `ss-upload-ditolak.png`, `ss-hapus.png`, `ss-capaian.png`, `ss-pic-request.png`, `ss-admin-request.png`, `ss-penolakan-popup.png`, `ss-admin-pic.png` (Bab IV.2.4)(aplikasi lama tidak ditangkap layar; dibahas naratif). Letakkan di `docs/laporan-kpi/gambar/`, samarkan nama pegawai dan nama dokumen internal, lalu jalankan ulang `python3 build_laporan.py`.

## C. Keterangan penulis atas hal yang belum terbukti
1. Kegiatan 3-30 Agustus 2026 (minggu 1-4 pada logbook) dan minggu 10-18 (5 Oktober-30 November; tidak ada komit) — Lampiran 2, Bab I.1.4, dan IV.4.1.
2. Status satu komit 7 Desember (setelah 30 November) — Bab I.1.4 dan IV.4.1.
3. Paraf Pembimbing Lapangan pada tiap baris logbook — Lampiran 2.

Catatan: keterangan tentang aplikasi lama (portal 8117 atau modul portal utama; siapa yang dapat menghapus) tidak lagi diminta; dibahas sebagai catatan naratif pada Bab IV.2.1.

## D. Sitasi jurnal — selesai
18 artikel jurnal terverifikasi (Crossref + OpenAlex) dan seluruhnya disitasi; tidak ada penanda sitasi tersisa. Lihat `referensi/CATATAN_PENCARIAN.md`, `JURNAL_DIPAKAI.md`, dan `RINGKASAN_RELEVANSI.md`. Dukungan klaim ditinjau dari abstrak; penulis dapat membaca artikel lengkap bila diperlukan.
