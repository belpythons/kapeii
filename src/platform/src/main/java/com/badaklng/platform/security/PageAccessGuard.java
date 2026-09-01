package com.badaklng.platform.security;

import com.badaklng.platform.repository.system.AppUserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class PageAccessGuard {

    private final AppUserRepository userRepository;

    /**
     * Verifies the current user has any granted action on the given page URL.
     * Use this on GET handlers that render the shell — finer-grained checks
     * (per button, per submit) belong on the action endpoints via
     * {@link #requireAction(String, String)}.
     *
     * @return the page_name from app_page, ready to use as the view's pageTitle
     * @throws AccessDeniedException if the user has no role granting any action
     */
    public String require(String pageUrl) {
        String username = SecurityUtils.getCurrentUsername();
        List<String> names = userRepository.findPageName(username, pageUrl);
        if (names.isEmpty()) {
            throw new AccessDeniedException("Access denied to page: " + pageUrl);
        }
        return names.get(0);
    }

    /**
     * Verifies the current user has the given action on the given page URL.
     * Throws {@link AccessDeniedException} otherwise. Use on POST handlers
     * (create / update / delete / submit) so a user without that grant cannot
     * bypass UI button-hiding.
     */
    public String requireAction(String pageUrl, String actionCode) {
        String username = SecurityUtils.getCurrentUsername();
        List<String> names = userRepository.findPageNameByAction(username, pageUrl, wrap(actionCode));
        if (names.isEmpty()) {
            throw new AccessDeniedException(
                    "Access denied — missing action " + actionCode + " on page: " + pageUrl);
        }
        return names.get(0);
    }

    public boolean hasAction(String pageUrl, String actionCode) {
        String username = SecurityUtils.getCurrentUsername();
        return !userRepository.findPageNameByAction(username, pageUrl, wrap(actionCode)).isEmpty();
    }

    /** ",CODE," — used to LIKE-match a single code inside the comma-joined column. */
    private static String wrap(String actionCode) {
        return "%," + actionCode + ",%";
    }
}
