package com.badaklng.kpi.controller;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Exception handling for the KPI API that must stay JSON even for failures the
 * KpiController's own @ExceptionHandler cannot reach.
 *
 * The critical case: a multipart body that exceeds spring.servlet.multipart.*
 * is rejected in DispatcherServlet.checkMultipart BEFORE the handler method is
 * resolved (handler == null). At that point the controller's own
 * {@code @ExceptionHandler} methods are never consulted, so the platform's
 * catch-all GlobalExceptionHandler (@ControllerAdvice, @ExceptionHandler(Exception))
 * intercepts and returns an HTML error/500 view. Scoping this advice to
 * KpiController and giving it specific handlers + HIGHEST_PRECEDENCE makes the
 * multipart case resolve here first and stay a JSON 413 — the analogue of
 * serve.py's Content-Length pre-check ("Ukuran file tidak valid (maks 30 MB)").
 */
@RestControllerAdvice(assignableTypes = KpiController.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
public class KpiApiExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(KpiApiExceptionHandler.class);

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<Map<String, Object>> tooLarge(MaxUploadSizeExceededException e) {
        return json(HttpStatus.PAYLOAD_TOO_LARGE, "Ukuran file tidak valid (maks 30 MB)");
    }

    @ExceptionHandler(MultipartException.class)
    public ResponseEntity<Map<String, Object>> multipart(MultipartException e) {
        Throwable t = e;
        while (t != null) {
            if (t instanceof MaxUploadSizeExceededException) {
                return json(HttpStatus.PAYLOAD_TOO_LARGE, "Ukuran file tidak valid (maks 30 MB)");
            }
            t = t.getCause();
        }
        return json(HttpStatus.BAD_REQUEST, "Format tidak valid");
    }

    /** Bad JSON body (e.g. /delete) — serve.py's json.loads failure -> 400. */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, Object>> notReadable(HttpMessageNotReadableException e) {
        return json(HttpStatus.BAD_REQUEST, "Format tidak valid");
    }

    /** Any other unhandled KPI API error -> JSON 500, never the platform HTML
     *  error page. Kept intentionally thin: this is a JSON API contract. */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> general(Exception e) {
        log.error("Unhandled exception on KPI API", e);
        return json(HttpStatus.INTERNAL_SERVER_ERROR, "Terjadi kesalahan pada server");
    }

    private static ResponseEntity<Map<String, Object>> json(HttpStatus status, String message) {
        Map<String, Object> b = new LinkedHashMap<>();
        b.put("ok", false);
        b.put("message", message);
        return ResponseEntity.status(status).body(b);
    }
}
