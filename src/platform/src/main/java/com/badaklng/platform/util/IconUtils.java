package com.badaklng.platform.util;

import org.springframework.stereotype.Component;

/**
 * Normalizes icon class strings stored in app_menu.menu_icon so templates can
 * render either Bootstrap Icons or FontAwesome with a single th:class attribute.
 *
 * Storage formats supported:
 *   "bi bi-house"          -> as-is
 *   "bi-house"             -> "bi bi-house"     (legacy BI value, prepend "bi")
 *   "fa-solid fa-house"    -> as-is
 *   "fa-house"             -> "fa-solid fa-house" (FA shorthand)
 *   null / blank           -> the supplied default
 */
@Component("iconUtils")
public class IconUtils {

    public String normalize(String raw) {
        return normalize(raw, "bi bi-circle");
    }

    public String normalize(String raw, String fallback) {
        if (raw == null) return fallback;
        String s = raw.trim();
        if (s.isEmpty()) return fallback;
        if (s.contains(" ")) return s;                  // already a full class string
        if (s.startsWith("fa-")) return "fa-solid " + s;
        if (s.startsWith("bi-")) return "bi " + s;
        return s;
    }
}
