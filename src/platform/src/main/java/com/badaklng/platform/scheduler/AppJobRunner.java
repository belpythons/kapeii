package com.badaklng.platform.scheduler;

import com.badaklng.platform.entity.system.AppJob;
import com.badaklng.platform.service.system.AppErrorService;
import com.badaklng.platform.service.system.AppJobService;
import com.badaklng.platform.service.system.AppLogService;

import lombok.extern.slf4j.Slf4j;
import org.quartz.DisallowConcurrentExecution;
import org.quartz.Job;
import org.quartz.JobExecutionContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.List;

/**
 * Quartz job that executes every AppJob row whose job_schedule matches the
 * scheduleKey passed in via JobDataMap. One physical Quartz job is registered
 * per AppCat['JOB_SCHEDULE'] entry; AppJob rows are pure data picked up on each tick.
 */
@Slf4j
@DisallowConcurrentExecution
public class AppJobRunner implements Job {

    public static final String SCHEDULE_KEY = "scheduleKey";

    @Autowired private AppJobService    jobService;
    @Autowired private JdbcTemplate     jdbcTemplate;
    @Autowired private AppLogService    logService;
    @Autowired private AppErrorService  errorService;

    @Override
    public void execute(JobExecutionContext context) {
        String schedule = context.getMergedJobDataMap().getString(SCHEDULE_KEY);
        List<AppJob> jobs = jobService.findBySchedule(schedule);
        log.info("Quartz tick [{}] — {} matching AppJob row(s)", schedule, jobs.size());

        for (AppJob job : jobs) {
            String label = "AppJob#" + job.getJobId() + " (" + job.getJobDesc() + ")";
            try {
                jdbcTemplate.execute(job.getJobSyntax());
                logService.log("RUN", "AppJob",
                        "Executed " + label + " on " + schedule + " schedule");
            } catch (Exception ex) {
                log.error("AppJob execution failed: {}", label, ex);
                errorService.log(
                        "AppJob/" + schedule + "/" + ex.getClass().getName(),
                        label + "\nSyntax: " + job.getJobSyntax() + "\n\n" + stackTrace(ex),
                        "scheduler:" + schedule,
                        null);
            }
        }
    }

    private static String stackTrace(Throwable ex) {
        StringWriter sw = new StringWriter();
        try (PrintWriter pw = new PrintWriter(sw)) {
            ex.printStackTrace(pw);
        }
        return sw.toString();
    }
}
