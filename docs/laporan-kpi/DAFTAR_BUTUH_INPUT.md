# Daftar [BUTUH INPUT] — Laporan KP KPI Portal

Naskah memuat 38 penanda (hasil `cek_kepatuhan.py`). Dikelompokkan menurut siapa yang harus mengisi.

## A. Bahan dari penulis (tidak dapat dihasilkan AI)
| Bahan | Tempat | Berkas yang diharapkan |
|---|---|---|
| Tanda tangan, materai, tanggal pada halaman persetujuan, pengesahan, pernyataan, kata pengantar | Bagian awal | diisi manual setelah cetak |
| Surat keterangan telah melaksanakan KP | Lampiran 1 | pindaian |
| Form Kehadiran dan Aktivitas KP | Lampiran 2 | `gambar/logbook-01.jpg` dst. |
| Form Penilaian Lapangan (TI-SOP-17/FM-02) | Lampiran 3 | pindaian |
| Foto kegiatan | Lampiran 4 | `gambar/kegiatan-kpi-01.jpg` dst. |
| Halaman pembatas hijau berlogo STITEK | Pencetakan | manual |

## B. Tangkapan layar (aplikasi tidak dapat dibangun di lingkungan penyusunan: pustaka `platform` hanya di Gitea internal)
`ss-login.png`, `ss-dashboard-publik.png`, `ss-dashboard-pohon.png`, `ss-viewer-modal.png`, `ss-viewer-sidebar.png`, `ss-upload.png`, `ss-upload-ditolak.png`, `ss-hapus.png`, `ss-capaian.png`, `ss-pic-request.png`, `ss-admin-request.png`, `ss-penolakan-popup.png`, `ss-admin-pic.png` (Bab IV.2.4); `ss-portal-lama.png` (Lampiran 7). Letakkan di `docs/laporan-kpi/gambar/`, samarkan nama pegawai dan nama dokumen internal, lalu jalankan ulang `python3 build_laporan.py`.

## C. Keterangan penulis atas hal yang tidak selaras atau belum terbukti
1. Aplikasi KPI lama yang dimaksud: modul pada portal utama atau portal 8117 (dokumen penulis menyebut WAR + Oracle XE, bukan PHP dengan penyimpanan lokal) — Bab IV.2.1.
2. Siapa yang dapat menghapus dokumen pada aplikasi lama (data lama memuat 80 dokumen terhapus) — Bab IV.2.1.
3. Kegiatan 3–31 Agustus 2026 (tidak ada komit) dan status dua komit 6–7 Desember (setelah 30 November) — Bab I.1.4 dan IV.4.1.

## D. Sitasi jurnal (belum ada yang terverifikasi) — 12 penanda
Bab I (2), Bab III (10): KPI/BSC, kontrol akses dan RBAC, Spring Boot, ORM versus SQL langsung, migrasi basis data, LDAP, penampil dokumen, penjadwalan, DFD/UC/ERD, pengujian, pengembangan iteratif. Lihat `referensi/CATATAN_PENCARIAN.md`. Setelah host jurnal diizinkan, pencarian manual diulang dan hasilnya dimasukkan ke `referensi/terverifikasi.json` beserta `JURNAL_DIPAKAI.md`.
