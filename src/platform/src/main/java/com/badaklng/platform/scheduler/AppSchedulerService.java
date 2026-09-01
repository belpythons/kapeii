package com.badaklng.platform.scheduler;

import com.badaklng.platform.dto.SchedulerStatusRow;
import com.badaklng.platform.entity.system.AppCat;
import com.badaklng.platform.repository.system.AppJobRepository;
import com.badaklng.platform.service.system.AppCatService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.quartz.CronScheduleBuilder;
import org.quartz.Job;
import org.quartz.JobBuilder;
import org.quartz.JobDataMap;
import org.quartz.JobDetail;
import org.quartz.JobExecutionContext;
import org.quartz.JobKey;
import org.quartz.Scheduler;
import org.quartz.SchedulerException;
import org.quartz.Trigger;
import org.quartz.TriggerBuilder;
import org.quartz.TriggerKey;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Owns the lifecycle of every Quartz job/trigger registered for an AppCat
 * JOB_SCHEDULE row. Both startup (AppJobSchedulerConfig) and the Scheduler
 * Monitor UI go through this service so the build-and-schedule path is
 * defined exactly once.
 *
 * Stop = pauseJob (keeps the JobDetail + Trigger registered).
 * Start = resumeJob if already registered, otherwise build + schedule.
 * Start refuses if the job is currently executing.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AppSchedulerService {

    public static final String JOB_GROUP     = "appjob";
    public static final String TRIGGER_GROUP = "appjob";
    public static final String CAT_TYPE      = "JOB_SCHEDULE";

    /** Outcome codes returned by start/stop so the controller can flash a message. */
    public static final String OUTCOME_SCHEDULED       = "SCHEDULED";
    public static final String OUTCOME_RESUMED         = "RESUMED";
    public static final String OUTCOME_ALREADY_RUNNING = "ALREADY_RUNNING";
    public static final String OUTCOME_BUSY            = "BUSY";
    public static final String OUTCOME_PAUSED          = "PAUSED";
    public static final String OUTCOME_NOT_SCHEDULED   = "NOT_SCHEDULED";

    private static final Map<String, String> DEFAULT_CRON;
    static {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("MIN",     "0 * * * * ?");
        m.put("HOUR",    "0 0 * * * ?");
        m.put("DAILY",   "0 0 0 * * ?");
        m.put("WEEKLY",  "0 0 0 ? * MON");
        m.put("MONTHLY", "0 0 0 1 * ?");
        m.put("YEARLY",  "0 0 0 1 1 ?");
        DEFAULT_CRON = m;
    }

    private final Scheduler         scheduler;
    private final AppCatService     catService;
    private final AppJobRepository  jobRepository;

    /**
     * Per-schedule override for the Quartz Job class. Lets specialised jobs
     * (e.g. MailJob) ride on the same lifecycle plumbing while keeping the
     * default = AppJobRunner for catalog-driven SQL jobs.
     */
    private final Map<String, Class<? extends Job>> jobClassRegistry = new ConcurrentHashMap<>();

    public void registerJobClass(String scheduleKey, Class<? extends Job> jobClass) {
        jobClassRegistry.put(scheduleKey, jobClass);
        log.info("Registered Quartz job class for schedule '{}': {}", scheduleKey, jobClass.getSimpleName());
    }

    private Class<? extends Job> resolveJobClass(String scheduleKey) {
        return jobClassRegistry.getOrDefault(scheduleKey, AppJobRunner.class);
    }

    /* ---------------------------------------------------------------- */
    /*  Lifecycle                                                       */
    /* ---------------------------------------------------------------- */

    /**
     * Starts (or resumes) a schedule. Refuses if the runner is currently
     * inside execute(); does NOT delete-and-recreate when already scheduled.
     */
    public String start(String scheduleKey) throws SchedulerException {
        AppCat cat = findActiveCat(scheduleKey);
        JobKey jobKey = JobKey.jobKey(scheduleKey, JOB_GROUP);

        if (isExecutingNow(jobKey)) {
            return OUTCOME_BUSY;
        }

        if (scheduler.checkExists(jobKey)) {
            String state = triggerStateName(scheduleKey);
            if ("NORMAL".equals(state) || "BLOCKED".equals(state)) {
                return OUTCOME_ALREADY_RUNNING;
            }
            scheduler.resumeJob(jobKey);
            log.info("Resumed Quartz job '{}'", scheduleKey);
            return OUTCOME_RESUMED;
        }

        String cron = resolveCron(cat);
        scheduleNew(scheduleKey, cron);
        return OUTCOME_SCHEDULED;
    }

    /** Pauses the job — keeps definition so subsequent Start is a resume, not a recreate. */
    public String stop(String scheduleKey) throws SchedulerException {
        JobKey jobKey = JobKey.jobKey(scheduleKey, JOB_GROUP);
        if (!scheduler.checkExists(jobKey)) {
            return OUTCOME_NOT_SCHEDULED;
        }
        scheduler.pauseJob(jobKey);
        log.info("Paused Quartz job '{}'", scheduleKey);
        return OUTCOME_PAUSED;
    }

    /** Idempotent bulk-start — used at application startup. */
    public void startAll() {
        List<AppCat> cats = catService.findAll();
        for (AppCat c : cats) {
            if (!CAT_TYPE.equals(c.getCatType())) continue;
            if (!"Y".equalsIgnoreCase(c.getIsActive())) continue;
            try {
                start(c.getCatValue());
            } catch (Exception ex) {
                log.error("Failed to auto-start schedule '{}'", c.getCatValue(), ex);
            }
        }
    }

    /* ---------------------------------------------------------------- */
    /*  Read                                                            */
    /* ---------------------------------------------------------------- */

    public List<SchedulerStatusRow> snapshot() {
        Map<String, AppCat> catByKey = new LinkedHashMap<>();
        for (AppCat c : catService.findAll()) {
            if (CAT_TYPE.equals(c.getCatType()) && "Y".equalsIgnoreCase(c.getIsActive())) {
                catByKey.put(c.getCatValue(), c);
            }
        }

        // Count AppJob rows per schedule
        Map<String, Long> jobCounts = new HashMap<>();
        jobRepository.findAll().forEach(j -> {
            if (j.getJobSchedule() != null) {
                jobCounts.merge(j.getJobSchedule(), 1L, Long::sum);
            }
        });

        List<String> orderedKeys = new ArrayList<>(catByKey.keySet());

        // Surface any registered Quartz job whose AppCat row was deleted/inactivated
        try {
            for (JobKey jk : scheduler.getJobKeys(
                    org.quartz.impl.matchers.GroupMatcher.jobGroupEquals(JOB_GROUP))) {
                if (!catByKey.containsKey(jk.getName())) {
                    orderedKeys.add(jk.getName());
                }
            }
        } catch (SchedulerException e) {
            log.warn("Could not enumerate registered Quartz jobs", e);
        }

        List<SchedulerStatusRow> out = new ArrayList<>();
        for (String key : orderedKeys) {
            out.add(buildStatus(key, catByKey.get(key), jobCounts.getOrDefault(key, 0L)));
        }
        return out;
    }

    /* ---------------------------------------------------------------- */
    /*  Internals                                                       */
    /* ---------------------------------------------------------------- */

    private SchedulerStatusRow buildStatus(String key, AppCat cat, long matchingJobCount) {
        SchedulerStatusRow row = new SchedulerStatusRow();
        row.setScheduleKey(key);
        row.setScheduleLabel(cat != null ? cat.getCatLabel() : "(orphan — catalog row missing)");
        row.setMatchingJobCount(matchingJobCount);

        try {
            JobKey     jobKey     = JobKey.jobKey(key, JOB_GROUP);
            TriggerKey triggerKey = TriggerKey.triggerKey(key, TRIGGER_GROUP);

            if (!scheduler.checkExists(jobKey)) {
                row.setTriggerState("NONE");
            } else {
                row.setTriggerState(triggerStateName(key));
                Trigger t = scheduler.getTrigger(triggerKey);
                if (t != null) {
                    row.setPreviousFireTime(t.getPreviousFireTime());
                    row.setNextFireTime(t.getNextFireTime());
                    if (t instanceof org.quartz.CronTrigger) {
                        row.setCron(((org.quartz.CronTrigger) t).getCronExpression());
                    }
                }
            }

            row.setExecutingNow(isExecutingNow(jobKey));

            if (row.getCron() == null && cat != null) {
                row.setCron(resolveCron(cat));
            }
        } catch (SchedulerException e) {
            log.warn("Status lookup failed for '{}'", key, e);
            row.setTriggerState("ERROR");
        }
        return row;
    }

    private boolean isExecutingNow(JobKey jobKey) {
        try {
            for (JobExecutionContext ctx : scheduler.getCurrentlyExecutingJobs()) {
                if (jobKey.equals(ctx.getJobDetail().getKey())) return true;
            }
        } catch (SchedulerException e) {
            log.warn("Could not enumerate executing jobs", e);
        }
        return false;
    }

    private String triggerStateName(String key) throws SchedulerException {
        Trigger.TriggerState state = scheduler.getTriggerState(
                TriggerKey.triggerKey(key, TRIGGER_GROUP));
        return state != null ? state.name() : "NONE";
    }

    private void scheduleNew(String scheduleKey, String cron) throws SchedulerException {
        JobKey     jobKey     = JobKey.jobKey(scheduleKey, JOB_GROUP);
        TriggerKey triggerKey = TriggerKey.triggerKey(scheduleKey, TRIGGER_GROUP);

        JobDataMap data = new JobDataMap();
        data.put(AppJobRunner.SCHEDULE_KEY, scheduleKey);

        Class<? extends Job> jobClass = resolveJobClass(scheduleKey);

        JobDetail job = JobBuilder.newJob(jobClass)
                .withIdentity(jobKey)
                .withDescription("Quartz job for schedule=" + scheduleKey + " (" + jobClass.getSimpleName() + ")")
                .usingJobData(data)
                .storeDurably(true)
                .build();

        Trigger trigger = TriggerBuilder.newTrigger()
                .withIdentity(triggerKey)
                .forJob(jobKey)
                .withSchedule(CronScheduleBuilder.cronSchedule(cron)
                        .withMisfireHandlingInstructionDoNothing())
                .build();

        scheduler.scheduleJob(job, trigger);
        log.info("Scheduled Quartz trigger '{}' [cron: {}]", scheduleKey, cron);
    }

    private AppCat findActiveCat(String scheduleKey) {
        for (AppCat c : catService.findAll()) {
            if (CAT_TYPE.equals(c.getCatType())
                    && scheduleKey.equals(c.getCatValue())
                    && "Y".equalsIgnoreCase(c.getIsActive())) {
                return c;
            }
        }
        throw new NoSuchElementException(
                "Schedule '" + scheduleKey + "' is not defined in app_cat[" + CAT_TYPE + "] or is inactive");
    }

    private String resolveCron(AppCat cat) {
        if (cat.getCatOther1() != null && !cat.getCatOther1().trim().isEmpty()) {
            return cat.getCatOther1().trim();
        }
        String fallback = DEFAULT_CRON.get(cat.getCatValue());
        if (fallback == null) {
            throw new IllegalStateException(
                    "No cron defined (cat_other1) and no built-in default for '" + cat.getCatValue() + "'");
        }
        return fallback;
    }
}
