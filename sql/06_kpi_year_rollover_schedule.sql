-- ============================================================================
-- 06_kpi_year_rollover_schedule.sql — jadwal Quartz untuk KpiYearRolloverJob.
--
-- Menyalakan job yang menyalin struktur department/section (KPI_TARGET_T)
-- beserta penanggungan PIC yang masih aktif (KPI_ACL_TARGET_T) ke tahun
-- kalender berjalan begitu tahun berganti, dengan susunan sama seperti
-- tahun sebelumnya (tanpa dokumen -- itu tetap per tahun). Lihat
-- KpiYearRolloverJob dan KpiNativeJobRegistration.
--
-- Cron harian (01:00), bukan cuma sekali setahun -- kalau server mati tepat
-- 1 Januari, job tetap menyusul di hari berikutnya; aman karena idempoten
-- (job sendiri skip kalau tahun berjalan sudah punya baris KPI_TARGET_T).
-- Ubah CAT_OTHER1 lewat UI Scheduler Monitor platform bila cron perlu ditata
-- ulang.
--
-- Idempoten: aman dijalankan berulang kali.
-- ============================================================================
SET DEFINE OFF

INSERT INTO app_cat (cat_type, cat_value, cat_label, cat_other1, is_active, order_by)
SELECT 'JOB_SCHEDULE', 'KPI_YEAR_ROLLOVER', 'Rollover Tahun KPI', '0 0 1 * * ?', 'Y', 8
  FROM dual
 WHERE NOT EXISTS (SELECT 1 FROM app_cat
                    WHERE cat_type = 'JOB_SCHEDULE' AND cat_value = 'KPI_YEAR_ROLLOVER');

COMMIT;
