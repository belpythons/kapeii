package com.badaklng.platform.dto;

import lombok.Getter;
import lombok.Setter;

import java.util.Date;

@Getter
@Setter
public class SchedulerStatusRow {
    /** AppCat.cat_value (MIN, HOUR, DAILY, …). */
    private String scheduleKey;
    /** AppCat.cat_label (display name). */
    private String scheduleLabel;
    /** Cron expression currently bound to the trigger; null if not scheduled. */
    private String cron;
    /** NORMAL | PAUSED | COMPLETE | ERROR | BLOCKED | NONE. */
    private String triggerState;
    /** True if the runner is currently inside execute() right now. */
    private boolean executingNow;
    private Date previousFireTime;
    private Date nextFireTime;
    /** Count of AppJob rows whose job_schedule matches scheduleKey. */
    private long matchingJobCount;
}
