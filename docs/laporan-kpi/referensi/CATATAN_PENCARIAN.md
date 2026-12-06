# Catatan pencarian pustaka — Laporan KP KPI Portal

**Status: 0 referensi jurnal terverifikasi. Tidak ada artikel yang boleh disitasi sampai halamannya benar-benar dapat dibuka.**

## Cara kerja yang ditetapkan
Pencarian manual lewat WebSearch dan WebFetch; tanpa MCP, tanpa skrip API (Crossref/OpenAlex/DOAJ). Hanya jurnal akses terbuka, terbit 2016 ke atas.
Metadata (judul, penulis, tahun, volume, halaman, DOI) hanya boleh diambil dari halaman artikel yang benar-benar terbuka. Tidak diketik dari ingatan.

## Yang terjadi
| Percobaan | Hasil |
|---|---|
| WebSearch (standar) untuk topik KPI, RBAC, LDAP, Spring Boot, DMS, PDF viewer, Quartz, BPMN/DFD/ERD, pengujian | Berhasil menghasilkan tautan kandidat (judul dan host), tetapi isi tidak dapat diverifikasi |
| WebFetch ke halaman artikel (doi.org, doaj.org, jurnal OJS nasional, arxiv.org, redalyc, core.ac.uk, neliti, garuda, dan lain-lain) | **Gagal `ENOTFOUND` pada semua host jurnal**; proxy lingkungan hanya mengizinkan host tertentu |
| Tiga sub-agen pencari paralel | Sama: 0 halaman terbuka, tidak ada `kandidat_*.json` |

Akibatnya `terverifikasi.json`, `referensi.bib`, `referensi.ris` kosong, dan Daftar Pustaka naskah memakai penanda `[BUTUH INPUT: sitasi ...]`.

## Host yang perlu diizinkan (lewat pengaturan environment)
doi.org, doaj.org, journal.isas.or.id, jurnal.umk.ac.id, jutif.if.unsoed.ac.id, ejurnal.stmik-budidarma.ac.id, arxiv.org, ph.pollub.pl, www.redalyc.org, garuda.kemdiktisaintek.go.id, jurnal.unimed.ac.id, journal.unesa.ac.id, ejurnal.itats.ac.id, media.neliti.com, core.ac.uk, jurnal.politeknik-kebumen.ac.id, jtiik.ub.ac.id, journal.trunojoyo.ac.id, journal.uii.ac.id, ejournal.unama.ac.id, ejournal.uin-suska.ac.id, ejournal.itn.ac.id, jtit.polije.ac.id, urj.uin-malang.ac.id, ejournal.itenas.ac.id, publisher.uthm.edu.my, ejournal.instiki.ac.id, ejournal.um-sorong.ac.id, jurnal.umb.ac.id, jurnal.unai.edu.

## Petunjuk topik (BELUM terverifikasi, dilarang disitasi)
Spring Boot pada sistem informasi (JATISI, JACOST, Simetris, Jutif); Hibernate vs akses data lain; dasbor KPI (CESS, JISICS, JATI ITN); RBAC (JAIR, UTHM); LDAP (RESISTOR, KERNEL, INSECT); audit trail (JATI ITN, JTIIK); prototyping (J-TIT, JSAI); DFD (E-Komtek); use case (JTIIK UB); BPMN (SimanteC, TeIKa); ERD (CoreIT, CoSciTech); pengujian (JATI ITN, AUTOMATA UII, MIJ).

## Kueri yang dipakai
key performance indicator information system; balanced scorecard digitalization; document management system access control; role-based access control web application; LDAP authentication; Spring Boot Hibernate; migrasi aplikasi legacy; Oracle migration; PDF viewer web; Quartz scheduler; pengujian perangkat lunak; prototyping; DFD/UML/BPMN/ERD.
