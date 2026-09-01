# KPI Portal — THIRD-PARTY-NOTES · Lisensi BLOB Oracle (BASICFILE vs SECUREFILE)

> Ringkasan keputusan lisensi untuk penyimpanan PDF di `KPI_DOC_T.DOC_FILE`.
> Referensi: master plan §7 №7; keputusan final ada di `KPI-STAGE3-DECISIONS.md`.

## Latar belakang

Oracle menyimpan nilai LOB (BLOB/CLOB) di kolom dengan salah satu dari dua format:

| Format | Deskripsi | Lisensi |
|---|---|---|
| **BASICFILE** | Format LOB klasik/legacy. Tanpa fitur kompresi/dedup/encryption tambahan. | Termasuk di lisensi Oracle standar (Database Enterprise/Standard) — **tidak butuh opsi tambahan**. |
| **SECUREFILE** | Format LOB modern (Oracle 11g+). Mendukung kompresi LOB, deduplikasi, dan enkripsi LOB (tiap fitur butuh opsi lisensi tambahan). | **Kompresi/deduplikasi/enkripsi** memerlukan *Advanced Compression* / *Advanced Security* / *Advanced Data Protection* — opsi berbayar. **Memakai SECUREFILE tanpa fitur tersebut tidak menambah lisensi**, tapi administrasi & best-practice cenderung mengaktifkan fitur → perlu kehati-hatian. |

## Keputusan (✅ diputuskan di Stage 3)

**Pakai `BASICFILE`** untuk `KPI_DOC_T.DOC_FILE`.

Alasan:
1. Volume KPI kecil: ±141 PDF (mirror statis `kpi/2025/`), masing-masing umumnya
   <1–2 MB → total orde puluhan MB. Manfaat kompresi SECUREFILE marginal.
2. Menghindari keputusan lisensi Advanced Compression yang bisa menunda go-live.
3. Paritas dengan skema hybrid (`sql/02_kpi_tables.sql` mendefinisikan
   `DOC_FILE BLOB` tanpa klausa `STORAGE` khusus → default BASICFILE).

### Cara memastikan (verifikasi DBA)

DDL di `sql/02_kpi_tables.sql` tidak menyertakan `LOB (DOC_FILE) STORE AS SECUREFILE`,
maka kolom tersebut BASICFILE secara default. Verifikasi produksi:

```sql
SELECT table_name, column_name, securefile
FROM user_lobs
WHERE table_name = 'KPI_DOC_T';
-- securefile = 'NO' → BASICFILE (sesuai keputusan)
```

### Migrasi masa depan (jika volume membesar)

Mengganti ke SECUREFILE bukan perubahan struktural besar:

```sql
ALTER TABLE KPI_DOC_T MOVE LOB (DOC_FILE) STORE AS SECUREFILE (TABLESPACE ...);
```

Lakukan hanya jika (a) volume benar-benar tumbuh signifikan dan (b) opsi lisensi
Advanced Compression sudah dimiliki/diputuskan secara legal.

## Catatan lisensi lain

- Aplikasi tidak bergantung pada fitur Oracle berlisensi lain (partitioning, RAC, dll.).
- Database target: Oracle 21c+ (FREEPDB1/dev) / produksi di-host IT (versi diverifikasi
  saat Stage 4). Perilaku BASICFILE identik di semua versi.
- Ini dokumen keputusan internal, bukan nasihat legal; konfirmasi final ke pihak legal
  bila perusahaan punya kebijakan lisensi ketat.
