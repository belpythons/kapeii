package com.badaklng.platform.scheduler;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;

/**
 * Single registration point for every native (Java-coded) Quartz job that
 * should ride on AppSchedulerService's lifecycle.
 *
 * Background:
 *   AppSchedulerService.scheduleNew(...) consults a registry map to decide
 *   which Quartz Job class to bind to a given JOB_SCHEDULE catalog key.
 *   Schedules without an explicit mapping fall back to AppJobRunner (which
 *   executes catalog-driven SQL from the AppJob table). To plug in a custom
 *   Job class — one that does Java work rather than running SQL — register
 *   the (scheduleKey, JobClass) pair here.
 *
 * To add a new native job:
 *   1. Implement org.quartz.Job in com.badaklng.platform.scheduler.
 *      Expose a public static final String SCHEDULE_KEY constant on it.
 *   2. Add a corresponding row to app_cat[JOB_SCHEDULE] with the cron in
 *      cat_other1 (so Scheduler Monitor can show / pause / resume it).
 *   3. Append one line to register() below:
 *          schedulerService.registerJobClass(MyJob.SCHEDULE_KEY, MyJob.class);
 *
 * Runs in @PostConstruct so all mappings are in place before
 * AppJobSchedulerConfig fires startAll() on ContextRefreshedEvent.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AppNativeJobRegistration {

    private final AppSchedulerService schedulerService;

    @PostConstruct
    public void register() {
        // --- Native job registrations ------------------------------------
        schedulerService.registerJobClass(MailJob.SCHEDULE_KEY, MailJob.class);
        // schedulerService.registerJobClass(ReportJob.SCHEDULE_KEY, ReportJob.class);
        // schedulerService.registerJobClass(CleanupJob.SCHEDULE_KEY, CleanupJob.class);
        // -----------------------------------------------------------------
    }
}
