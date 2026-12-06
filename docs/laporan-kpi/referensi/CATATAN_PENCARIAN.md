# Catatan pencarian pustaka — Laporan KP KPI Portal

**Status: 18 referensi jurnal terverifikasi** (`terverifikasi.json`, `referensi.bib`, `referensi.ris`). Batas atas 20; acuan jumlah SES: 22.

## Cara kerja
1. `cari_pustaka.py`: 19 topik, tiga sumber publik tanpa kunci API (Crossref, OpenAlex, DOAJ), terbitan 2016 ke atas. Pengenal klien generik, tanpa alamat surel atau data pribadi. Hasil mentah dicetak dan dapat diulang; berkas mentah tidak disimpan di repositori.
2. Kueri tambahan lewat `abstrak.py -q` untuk LDAP, Spring Boot, Quartz, pdf.js, migrasi basis data, dan modal/panel samping.
3. `abstrak.py DOI ...`: mencetak abstrak OpenAlex tiap kandidat. Hanya kandidat yang abstraknya mendukung klaim yang dipilih.
4. `verifikasi_pustaka.py`: menarik metadata tiap DOI dari API Crossref dan mencocokkan tahun terbit dengan OpenAlex; entri gagal dibuang. Metadata tidak diketik tangan. Membuat entri IEEE tanpa nomor, `.bib`, dan `.ris`.

## Batas verifikasi
- Resolusi `doi.org` tidak terjangkau dari lingkungan penyusunan; verifikasi memakai API Crossref (agen registrasi DOI) dan OpenAlex. Tiap entri memiliki DOI yang terdaftar di Crossref.
- Dukungan klaim ditinjau dari abstrak, bukan isi lengkap artikel.
- Tidak ditemukan artikel yang memadai untuk Quartz, *use case diagram*, dan pengembangan iteratif; ketiganya ditulis tanpa sitasi. Satu kandidat (*Analysis of Different ORM Tools...*, DOI 10.15379/ijmst.v10i1.2842) dibuang karena terbit pada jurnal dengan lingkup (ilmu membran) yang tidak sesuai dengan topiknya.
- SINTA dan Garuda tidak dipakai langsung; jurnal nasional yang dipakai ditemukan lewat Crossref dan OpenAlex.

## Kueri yang dipakai
key performance indicator; sistem informasi KPI; RBAC; document management access control; LDAP; Spring Boot; ORM vs JDBC; migrasi Oracle; PDF viewer; Quartz; DFD/UML; ERD; pengujian statik/dinamis; regresi; prototyping; audit trail; migrasi PHP ke Java; design system; modal dan sidebar.
