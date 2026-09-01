package com.badaklng.platform.util;

import javax.servlet.http.HttpServletRequest;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;

/**
 * Cross-cutting helpers used by services that build dynamic filter
 * Specifications, persist client metadata, or guard against over-long
 * input. Stateless; never instantiate.
 *
 * Add new helpers here only when the same logic appears in two or more
 * places — premature centralization is worse than a duplicated three-line
 * method.
 */
public final class CommonUtils {

    /** Default date format used by the filter forms (HTML5 {@code <input type="date">}). */
    public static final String FILTER_DATE_FORMAT = "yyyy-MM-dd";

    /** Default time format used by the filter forms (HTML5 {@code <input type="time">}). */
    public static final String FILTER_TIME_FORMAT = "HH:mm";

    /** Default datetime format used by the filter forms (HTML5 {@code <input type="datetime-local">}). */
    public static final String FILTER_DATETIME_FORMAT = "yyyy-MM-dd'T'HH:mm";

    private CommonUtils() {}

    /** True when {@code s} is non-null and contains at least one non-whitespace char. */
    public static boolean hasText(String s) {
        return s != null && !s.trim().isEmpty();
    }

    /**
     * Parses an ISO-style date ({@code yyyy-MM-dd}) into a {@link Date} at
     * 00:00:00 local time. Returns {@code null} on null/blank input or
     * unparseable strings — callers should null-check rather than catching.
     */
    public static Date parseDate(String s) {
        if (!hasText(s)) return null;
        try {
            return new SimpleDateFormat(FILTER_DATE_FORMAT).parse(s.trim());
        } catch (ParseException e) {
            return null;
        }
    }

    /**
     * Parses a time string into a {@link Date} representing that time-of-day
     * on the SimpleDateFormat epoch (1970-01-01). Accepts either
     * {@code HH:mm} (HTML5 {@code <input type="time">} default) or
     * {@code HH:mm:ss}. Returns {@code null} on null/blank/unparseable input
     * — callers should null-check rather than catching.
     *
     * <p>Typical usage is to combine with a {@link #parseDate(String)} result
     * via {@link Calendar} when the form has separate date and time inputs.
     */
    public static Date parseTime(String s) {
        if (!hasText(s)) return null;
        String trimmed = s.trim();
        String pattern = trimmed.length() > 5 ? "HH:mm:ss" : FILTER_TIME_FORMAT;
        try {
            return new SimpleDateFormat(pattern).parse(trimmed);
        } catch (ParseException e) {
            return null;
        }
    }

    /**
     * Parses a combined date+time string into a {@link Date}. Accepts the
     * four shapes that crop up in this codebase:
     * <ul>
     *   <li>{@code yyyy-MM-dd'T'HH:mm}    — HTML5 {@code <input type="datetime-local">}</li>
     *   <li>{@code yyyy-MM-dd'T'HH:mm:ss} — same, with seconds</li>
     *   <li>{@code yyyy-MM-dd HH:mm}      — space-separated (SQL-ish, log lines)</li>
     *   <li>{@code yyyy-MM-dd HH:mm:ss}   — same, with seconds</li>
     * </ul>
     * Separator ({@code 'T'} vs space) and seconds are auto-detected so
     * callers don't have to branch on the source format. Returns {@code null}
     * on null/blank/unparseable input, mirroring {@link #parseDate(String)}
     * and {@link #parseTime(String)}.
     */
    public static Date parseDateTime(String s) {
        if (!hasText(s)) return null;
        String trimmed = s.trim();
        char sep = trimmed.indexOf('T') == 10 ? 'T' : ' ';
        boolean hasSeconds = trimmed.length() > 16;
        String pattern = sep == 'T'
                ? (hasSeconds ? "yyyy-MM-dd'T'HH:mm:ss" : FILTER_DATETIME_FORMAT)
                : (hasSeconds ? "yyyy-MM-dd HH:mm:ss"   : "yyyy-MM-dd HH:mm");
        try {
            return new SimpleDateFormat(pattern).parse(trimmed);
        } catch (ParseException e) {
            return null;
        }
    }

    /**
     * Returns a copy of {@code d} pushed to 23:59:59 of the same day. Used
     * for inclusive upper bounds on date-range filters so a "to" date set
     * to today still includes rows created later this afternoon.
     * Returns {@code null} when {@code d} is {@code null}.
     */
    public static Date endOfDay(Date d) {
        if (d == null) return null;
        Calendar cal = Calendar.getInstance();
        cal.setTime(d);
        cal.set(Calendar.HOUR_OF_DAY, 23);
        cal.set(Calendar.MINUTE, 59);
        cal.set(Calendar.SECOND, 59);
        cal.set(Calendar.MILLISECOND, 999);
        return cal.getTime();
    }

    /**
     * Truncates {@code s} to at most {@code max} characters, preserving
     * {@code null}. Use before persisting user-or-exception-supplied strings
     * to varchar columns so a long input cannot break an INSERT.
     */
    public static String truncate(String s, int max) {
        if (s == null) return null;
        return s.length() > max ? s.substring(0, max) : s;
    }

    /**
     * Best-effort client IP. Honours the first entry of {@code X-Forwarded-For}
     * when the app is behind a reverse proxy / load balancer, otherwise falls
     * back to {@link HttpServletRequest#getRemoteAddr()}. Returns {@code null}
     * when {@code request} is {@code null} (callable from non-web threads).
     */
    public static String getClientIp(HttpServletRequest request) {
        if (request == null) return null;
        String xff = request.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isEmpty()) {
            return xff.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
