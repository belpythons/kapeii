package com.badaklng.platform.controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;

import com.badaklng.platform.security.SecurityUtils;
import com.badaklng.platform.service.system.AppErrorService;
import com.badaklng.platform.service.system.AppMailService;
import com.badaklng.platform.service.system.AppParameterService;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.NoSuchElementException;

@ControllerAdvice
@RequiredArgsConstructor
@Slf4j
public class GlobalExceptionHandler {

    private final AppErrorService       errorService;
    private final AppMailService        mailService;
    private final AppParameterService   paramService;

    @ExceptionHandler(AccessDeniedException.class)
    public String handleAccessDenied(AccessDeniedException ex,
            HttpServletResponse response,
            Model model) {
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        model.addAttribute("pageTitle", "Access Denied");
        return "error/403";
    }

    @ExceptionHandler(NoSuchElementException.class)
    public String handleNotFound(NoSuchElementException ex,
            HttpServletResponse response,
            Model model) {
        response.setStatus(HttpServletResponse.SC_NOT_FOUND);
        model.addAttribute("pageTitle", "Not Found");
        model.addAttribute("errorMessage", ex.getMessage());
        return "error/404";
    }

    @ExceptionHandler(Exception.class)
    public String handleGeneral(Exception ex,
            HttpServletRequest request,
            HttpServletResponse response,
            Model model) {
        response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        log.error("Unhandled exception on {}", request.getRequestURI(), ex);
        model.addAttribute("pageTitle", "Internal Server Error");
        model.addAttribute("errorMessage", ex.getMessage());
        model.addAttribute("errorType", ex.getClass().getSimpleName());
        try {
            errorService.log(ex.getClass().getName(),
                    formatStackTrace(ex),
                    request.getRequestURI(),
                    request);
        } catch (Exception logEx) {
            log.warn("Failed to persist error record", logEx);
        }
        notifyAdmin(ex, request.getRequestURI());
        return "error/500";
    }

    /**
     * Queue an outbound mail to the address held in the ADMIN_MAIL AppParameter.
     * Silently no-ops if ADMIN_MAIL is unset so missing config can never escalate
     * a 500 into a notification-handler 500.
     */
    private void notifyAdmin(Throwable ex, String url) {
        try {
            String adminMail = paramService.getValue("ADMIN_MAIL", null);
            if (adminMail == null || adminMail.trim().isEmpty()) {
                return;
            }
            String appName = paramService.getValue("APP_NAME", "Application");
            String when    = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date());

            String subject = "[" + appName + "] Unhandled exception: " + ex.getClass().getSimpleName();
            String body    = "An unhandled exception was caught by the global handler.\n\n"
                           + "Time:  " + when + "\n"
                           + "URL:   " + url + "\n"
                           + "User:  " + SecurityUtils.getCurrentUsername() + "\n"
                           + "Type:  " + ex.getClass().getName() + "\n\n"
                           + formatStackTrace(ex);

            mailService.queue(adminMail, null, null, subject, body, "ERROR/" + url);
        } catch (Exception notifyEx) {
            log.warn("Failed to queue admin notification mail", notifyEx);
        }
    }

    private static String formatStackTrace(Throwable ex) {
        StringWriter sw = new StringWriter();
        try (PrintWriter pw = new PrintWriter(sw)) {
            pw.println(ex.getClass().getName() + ": " + ex.getMessage());
            ex.printStackTrace(pw);
        }
        return sw.toString();
    }
}
