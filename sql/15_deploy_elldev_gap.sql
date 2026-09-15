-- ============================================================================
-- 15_deploy_elldev_gap.sql — deployment SEKALI JALAN untuk kpi@ELLDEV (production).
--
-- Menjalankan tiga skrip yang sudah ada & idempoten, yang belum ter-apply ke
-- ELLDEV sejak SyncElldev.java terakhir jalan (3 Sep 2026): PIC Management,
-- jadwal Quartz rollover tahun, dan modul Capaian KPI. Aman dijalankan
-- berulang -- ketiganya memakai WHERE NOT EXISTS / EXECUTE IMMEDIATE yang
-- menelan ORA-00955/01408.
--
-- Tidak menduplikasi isi SQL (menghindari drift dari sumber aslinya) --
-- murni orkestrasi urutan. Id halaman/menu sudah dipastikan tidak bentrok:
-- 05 pakai page 108/109 + menu '105', 14 pakai page 110/111 + menu '106'.
--
-- Jalankan (kredensial diisi interaktif, JANGAN ditulis ke berkas mana pun):
--   sqlplus kpi@//10.10.214.48:1521/ELLDEV @sql/15_deploy_elldev_gap.sql
-- ============================================================================
@@05_kpi_admin_pic.sql
@@06_kpi_year_rollover_schedule.sql
@@14_kpi_capaian.sql
