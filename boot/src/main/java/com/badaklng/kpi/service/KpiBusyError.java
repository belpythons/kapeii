package com.badaklng.kpi.service;

/** Mirrors kpi_db.KpiBusyError — raised when the upload semaphore times out. */
public class KpiBusyError extends RuntimeException {
    public KpiBusyError(String message) {
        super(message);
    }
}