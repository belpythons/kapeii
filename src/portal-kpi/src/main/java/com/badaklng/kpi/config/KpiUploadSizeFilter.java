package com.badaklng.kpi.config;

import com.badaklng.kpi.config.KpiProps;
import org.springframework.web.filter.OncePerRequestFilter;

import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * serve.py._kpi_upload checks the Content-Length header BEFORE reading the
 * body (kpi_db: n > KPI_MAX_PDF + 1MB → 413 "Ukuran file tidak valid (maks 30 MB)")
 * so an oversized body is rejected without ever being parsed. Spring, by
 * contrast, parses the multipart body inside DispatcherServlet.checkMultipart
 * BEFORE the controller (or its @ExceptionHandler) is invoked, so a body that
 * trips the multipart limits would surface as an unhandled 500, not a clean 413.
 *
 * This filter restores the python behaviour at the servlet level (still before
 * any multipart parsing): if the declared Content-Length exceeds the upload cap
 * plus its 1 MiB slack, short-circuit with the JSON 413 the frontend already
 * understands. Works together with the controller's post-read check
 * (len > maxPdfBytes → 413 "File melebihi 30 MB") for the 30–31 MiB band, and
 * with generous spring.servlet.multipart limits so a valid request never fails
 * to parse on size. Registered for /api/kpi/upload only (see WebConfig) — it is
 * deliberately NOT a Spring bean so it cannot be auto-registered app-wide.
 */
public class KpiUploadSizeFilter extends OncePerRequestFilter {

    private static final String JSON_413 = "{\"ok\":false,\"message\":\"Ukuran file tidak valid (maks 30 MB)\"}";

    private final KpiProps props;

    public KpiUploadSizeFilter(KpiProps props) {
        this.props = props;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        if ("POST".equalsIgnoreCase(request.getMethod())) {
            long declared = request.getContentLengthLong();
            if (declared > props.getMaxPdfBytes() + 1024L * 1024L) {
                response.setStatus(HttpServletResponse.SC_REQUEST_ENTITY_TOO_LARGE);
                response.setContentType("application/json");
                response.setCharacterEncoding(StandardCharsets.UTF_8.name());
                response.getWriter().write(JSON_413);
                return;
            }
        }
        chain.doFilter(request, response);
    }
}