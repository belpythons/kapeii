package com.badaklng.platform.scheduler;

import com.badaklng.platform.entity.system.AppMail;
import com.badaklng.platform.repository.system.AppMailRepository;
import com.badaklng.platform.service.system.AppErrorService;
import com.badaklng.platform.service.system.AppLogService;
import com.badaklng.platform.service.system.AppMailService;
import com.badaklng.platform.service.system.AppParameterService;

import lombok.extern.slf4j.Slf4j;
import org.quartz.DisallowConcurrentExecution;
import org.quartz.Job;
import org.quartz.JobExecutionContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mail.javamail.MimeMessageHelper;

import javax.mail.internet.MimeMessage;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/**
 * Quartz job that drains the AppMail outbound queue.
 *
 * Runs every minute (cron sourced from AppCat['JOB_SCHEDULE','MAIL'].cat_other1).
 * Picks up rows where mail_sent IS NULL AND mail_retry &lt; MAX_RETRY, sends each
 * via JavaMailSender, and stamps the result back onto the row:
 *   success → mail_sent = NOW()
 *   failure → mail_retry++, mail_error = stack trace
 *
 * Sender configuration:
 *   MAIL_FROM    AppParameter   "From:" address.
 *   MAIL_SERVER  AppParameter   key=value list (comma-separated):
 *                               host=...,port=...,user=...,password=...,starttls=true|false
 */
@Slf4j
@DisallowConcurrentExecution
public class MailJob implements Job {

    /** Catalog key under JOB_SCHEDULE — also the Quartz JobKey name. */
    public static final String SCHEDULE_KEY = "MAIL";

    /** Mails are abandoned after this many failed attempts. */
    public static final int MAX_RETRY = 3;

    @Autowired private AppMailRepository    mailRepository;
    @Autowired private AppMailService       mailService;
    @Autowired private AppParameterService  paramService;
    @Autowired private AppErrorService      errorService;
    @Autowired private AppLogService        logService;

    @Override
    public void execute(JobExecutionContext context) {
        String from   = paramService.getValue("MAIL_FROM",   null);
        String server = paramService.getValue("MAIL_SERVER", null);

        if (isBlank(from)) {
            errorService.log("MailJob/Config",
                    "MAIL_FROM AppParameter is not set; mail queue will not drain",
                    "scheduler:MAIL", null);
            return;
        }
        if (isBlank(server)) {
            errorService.log("MailJob/Config",
                    "MAIL_SERVER AppParameter is not set; mail queue will not drain",
                    "scheduler:MAIL", null);
            return;
        }

        JavaMailSenderImpl sender;
        try {
            sender = buildSender(server);
        } catch (Exception ex) {
            errorService.log("MailJob/Config",
                    "Invalid MAIL_SERVER='" + server + "'\n\n" + stackTrace(ex),
                    "scheduler:MAIL", null);
            return;
        }

        List<AppMail> pending = mailRepository.findPending(MAX_RETRY);
        if (pending.isEmpty()) {
            log.debug("MailJob tick — queue empty");
            return;
        }
        log.info("MailJob tick — {} pending mail(s)", pending.size());

        for (AppMail m : pending) {
            try {
                MimeMessage msg = sender.createMimeMessage();
                MimeMessageHelper helper = new MimeMessageHelper(msg, true, "UTF-8");
                helper.setFrom(from);
                if (!isBlank(m.getMailTo()))  helper.setTo(splitAddrs(m.getMailTo()));
                if (!isBlank(m.getMailCc()))  helper.setCc(splitAddrs(m.getMailCc()));
                if (!isBlank(m.getMailBcc())) helper.setBcc(splitAddrs(m.getMailBcc()));
                helper.setSubject(m.getMailSubject() != null ? m.getMailSubject() : "");
                helper.setText(m.getMailBody() != null ? m.getMailBody() : "", false);

                sender.send(msg);

                mailService.markSent(m.getMailId());
                logService.log("MAIL_SENT", "AppMail",
                        "Sent mail " + m.getMailId() + " → " + m.getMailTo());
            } catch (Exception ex) {
                log.warn("Failed to send mail {}", m.getMailId(), ex);
                try {
                    mailService.markFailed(m.getMailId(), stackTrace(ex));
                } catch (Exception persistEx) {
                    log.error("Could not persist mail failure for {}", m.getMailId(), persistEx);
                }
            }
        }
    }

    /* ------------------------------------------------------------ */
    /*  helpers                                                     */
    /* ------------------------------------------------------------ */

    /** Parses MAIL_SERVER spec ("host=...,port=...,user=...,password=...,starttls=true"). */
    private static JavaMailSenderImpl buildSender(String spec) {
        Map<String, String> p = new HashMap<>();
        for (String tok : spec.split(",")) {
            int eq = tok.indexOf('=');
            if (eq <= 0) continue;
            p.put(tok.substring(0, eq).trim().toLowerCase(),
                  tok.substring(eq + 1).trim());
        }
        if (!p.containsKey("host") || isBlank(p.get("host"))) {
            throw new IllegalArgumentException("MAIL_SERVER must include 'host=...'");
        }

        JavaMailSenderImpl sender = new JavaMailSenderImpl();
        sender.setHost(p.get("host"));
        sender.setPort(parseInt(p.get("port"), 25));
        if (!isBlank(p.get("user")))     sender.setUsername(p.get("user"));
        if (!isBlank(p.get("password"))) sender.setPassword(p.get("password"));
        sender.setDefaultEncoding("UTF-8");

        Properties jp = sender.getJavaMailProperties();
        jp.put("mail.transport.protocol", "smtp");
        if ("true".equalsIgnoreCase(p.get("starttls"))) {
            jp.put("mail.smtp.starttls.enable", "true");
        }
        if (!isBlank(p.get("user")) || !isBlank(p.get("password"))) {
            jp.put("mail.smtp.auth", "true");
        }
        return sender;
    }

    private static String[] splitAddrs(String csv) {
        String[] raw = csv.split(",");
        int n = 0;
        for (String s : raw) if (!isBlank(s)) n++;
        String[] out = new String[n];
        int i = 0;
        for (String s : raw) {
            if (!isBlank(s)) out[i++] = s.trim();
        }
        return out;
    }

    private static int parseInt(String s, int fallback) {
        if (isBlank(s)) return fallback;
        try { return Integer.parseInt(s.trim()); } catch (NumberFormatException e) { return fallback; }
    }

    private static boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }

    private static String stackTrace(Throwable ex) {
        StringWriter sw = new StringWriter();
        try (PrintWriter pw = new PrintWriter(sw)) {
            pw.println(ex.getClass().getName() + ": " + ex.getMessage());
            ex.printStackTrace(pw);
        }
        return sw.toString();
    }
}
