package com.badaklng.platform.scheduler;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.ContextRefreshedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Auto-registers all active JOB_SCHEDULE entries as Quartz jobs at startup.
 * Build-and-schedule logic lives in AppSchedulerService so the runtime
 * Scheduler Monitor uses the exact same code path.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AppJobSchedulerConfig {

    private final AppSchedulerService schedulerService;
    private final AtomicBoolean       registered = new AtomicBoolean(false);

    /**
     * ContextRefreshedEvent fires once on startup (and again on devtools reload).
     * The AtomicBoolean guard makes the registration idempotent so a refresh
     * doesn't double-schedule.
     */
    @EventListener(ContextRefreshedEvent.class)
    public void register() {
        if (!registered.compareAndSet(false, true)) return;
        schedulerService.startAll();
    }
}
