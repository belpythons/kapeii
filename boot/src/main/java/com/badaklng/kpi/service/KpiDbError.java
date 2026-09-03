package com.badaklng.kpi.service;

/** Mirrors kpi_db.KpiDbError — thrown by write paths after rollback + ERROR audit. */
public class KpiDbError extends RuntimeException {
    public KpiDbError(String message) {
        super(message);
    }

    public KpiDbError(String message, Throwable cause) {
        super(message, cause);
    }
}