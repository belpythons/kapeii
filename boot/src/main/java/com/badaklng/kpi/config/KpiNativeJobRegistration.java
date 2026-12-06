package com.badaklng.kpi.config;

import com.badaklng.kpi.scheduler.KpiYearRolloverJob;
import com.badaklng.platform.scheduler.AppSchedulerService;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;

/**
 * Registrasi job Quartz native milik modul KPI, mengikuti pola ekstensi
 * resmi {@code com.badaklng.platform.scheduler.AppNativeJobRegistration}
 * (dijelaskan di doc-comment kelas itu) — tapi ditaruh di kode aplikasi ini
 * karena kelas platform tidak boleh diedit dari luar jar-nya.
 *
 * <p>Berjalan di {@code @PostConstruct}, independen dari
 * {@code AppNativeJobRegistration} milik platform (yang mendaftarkan
 * {@code MailJob}) — keduanya hanya mengisi map registry yang sama sebelum
 * {@code AppJobSchedulerConfig} memanggil {@code startAll()} saat
 * {@code ContextRefreshedEvent}, jadi urutan keduanya tidak penting.
 */
@Component
public class KpiNativeJobRegistration {

    private final AppSchedulerService schedulerService;

    public KpiNativeJobRegistration(AppSchedulerService schedulerService) {
        this.schedulerService = schedulerService;
    }

    @PostConstruct
    public void register() {
        schedulerService.registerJobClass(KpiYearRolloverJob.SCHEDULE_KEY, KpiYearRolloverJob.class);
    }
}
