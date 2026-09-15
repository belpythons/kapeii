package com.badaklng.kpi.scheduler;

import org.quartz.DisallowConcurrentExecution;
import org.quartz.Job;
import org.quartz.JobExecutionContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Year;

/**
 * Menyalin struktur department/section ({@code KPI_TARGET_T}) beserta
 * penanggungan PIC yang masih aktif ({@code KPI_ACL_TARGET_T}) ke tahun
 * kalender berjalan begitu tahun berganti — dengan susunan sama seperti
 * tahun sebelumnya. Sengaja TIDAK menyalin {@code KPI_DOC_T} (dokumen):
 * dokumen memang bukti per tahun, bukan sesuatu yang "dilanjutkan". PIC yang
 * ingin dicabut/diganti di tahun baru tetap bisa diubah lewat modul admin
 * "PIC Management" ({@link com.badaklng.kpi.service.KpiAdminPicService})
 * seperti biasa.
 *
 * <p>Cron dijadwalkan harian (lihat {@code sql/06_kpi_year_rollover_schedule.sql}),
 * bukan cuma sekali setahun, supaya kalau server mati tepat pergantian tahun,
 * job tetap menyusul di hari berikutnya — aman karena idempoten (skip kalau
 * tahun berjalan sudah punya baris).
 */
@DisallowConcurrentExecution
public class KpiYearRolloverJob implements Job {

    private static final Logger log = LoggerFactory.getLogger(KpiYearRolloverJob.class);

    /** Kunci katalog di app_cat[JOB_SCHEDULE] — juga nama Quartz JobKey-nya. */
    public static final String SCHEDULE_KEY = "KPI_YEAR_ROLLOVER";

    @Autowired
    private JdbcTemplate jdbc;

    @Override
    public void execute(JobExecutionContext context) {
        int currentYear = Year.now().getValue();

        Integer exists = jdbc.queryForObject(
                "SELECT COUNT(*) FROM KPI_TARGET_T WHERE KPI_YEAR = ?", Integer.class, currentYear);
        if (exists != null && exists > 0) {
            log.debug("KpiYearRolloverJob tick — KPI_TARGET_T tahun {} sudah ada, tidak melakukan apa-apa",
                    currentYear);
            return;
        }

        Integer sourceYear = jdbc.queryForObject(
                "SELECT MAX(KPI_YEAR) FROM KPI_TARGET_T WHERE KPI_YEAR < ?", Integer.class, currentYear);
        if (sourceYear == null) {
            log.warn("KpiYearRolloverJob: tidak ada tahun sebelumnya di KPI_TARGET_T untuk disalin ke {}",
                    currentYear);
            return;
        }

        int copied = jdbc.update(
                "INSERT INTO KPI_TARGET_T (KPI_YEAR, TARGET_NAME, ROW_LEVEL, PARENT_TARGET, DIVISION, "
                        + "DISPLAY_ORDER, ACTIVE, CREATED_BY, CREATED_DATE) "
                        + "SELECT ?, TARGET_NAME, ROW_LEVEL, PARENT_TARGET, DIVISION, DISPLAY_ORDER, ACTIVE, "
                        + "'SCHEDULER', SYSDATE FROM KPI_TARGET_T WHERE KPI_YEAR = ?",
                currentYear, sourceYear);

        log.info("KpiYearRolloverJob: menyalin {} baris struktur department/section dari tahun {} ke {}",
                copied, sourceYear, currentYear);

        int aclCopied = jdbc.update(
                "INSERT INTO KPI_ACL_TARGET_T (USERNAME, KPI_YEAR, TARGET_NAME, CAN_UPLOAD, CAN_DELETE, "
                        + "ACTIVE, CREATED_BY, CREATED_DATE) "
                        + "SELECT USERNAME, ?, TARGET_NAME, CAN_UPLOAD, CAN_DELETE, ACTIVE, 'SCHEDULER', SYSDATE "
                        + "FROM KPI_ACL_TARGET_T WHERE KPI_YEAR = ? AND ACTIVE = 'Y'",
                currentYear, sourceYear);

        log.info("KpiYearRolloverJob: menyalin {} penanggungan PIC aktif dari tahun {} ke {}",
                aclCopied, sourceYear, currentYear);
    }
}
