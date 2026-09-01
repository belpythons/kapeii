package com.badaklng.platform.controller;

import com.badaklng.platform.dto.MenuDto;
import com.badaklng.platform.entity.system.AppCat;
import com.badaklng.platform.entity.system.AppUser;
import com.badaklng.platform.repository.system.AppUserRepository;
import com.badaklng.platform.security.SecurityUtils;
import com.badaklng.platform.service.system.AppCatService;
import com.badaklng.platform.service.system.AppMenuService;
import com.badaklng.platform.service.system.AppParameterService;
import com.badaklng.platform.service.system.AppUserService;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Injects app_parameter values into every view model so templates can
 * access them without each controller having to add them explicitly.
 *
 * Usage in Thymeleaf:
 * ${appName} — value of APP_NAME parameter
 * ${appParams['MY_KEY']} — any other parameter by key
 * ${appCats['BOOL']} — catalog entries by type
 * ${currentUser.fullName} — full name of the logged-in user
 * ${pageActions['/admin/user']} — Set<String> of action codes granted on that
 * page
 */
@ControllerAdvice
@RequiredArgsConstructor
public class GlobalModelAttributes {

    private final AppParameterService parameterService;
    private final AppCatService catalogService;
    private final AppUserService userService;
    private final AppUserRepository userRepository;
    private final AppMenuService menuService;

    @ModelAttribute("appName")
    public String appName() {
        return parameterService.getValue("APP_NAME", "MyApps");
    }

    @ModelAttribute("appParams")
    public Map<String, String> appParams() {
        return parameterService.getAllAsMap();
    }

    @ModelAttribute("appCats")
    public Map<String, List<AppCat>> appCats() {
        return catalogService.getAllGroupedByType();
    }

    @ModelAttribute("currentUser")
    public AppUser currentUser() {
        String username = SecurityUtils.getCurrentUsername();
        if (username == null || "anonymousUser".equals(username))
            return null;
        try {
            return userService.findByUsername(username);
        } catch (Exception e) {
            return null;
        }
    }

    @ModelAttribute("sidebarMenus")
    public List<MenuDto> sidebarMenus() {
        String username = SecurityUtils.getCurrentUsername();
        if (username == null || "anonymousUser".equals(username)) {
            return Collections.emptyList();
        }
        return menuService.getAuthorizedSidebarMenus(username);
    }

    /**
     * Map keyed by page URL, value = set of action codes granted to the
     * current user on that page. Templates use this to gate buttons:
     * {@code th:if="${pageActions['/admin/user'] != null and pageActions['/admin/user'].contains('CREATE')}"}.
     */
    @ModelAttribute("pageActions")
    public Map<String, Set<String>> pageActions() {
        String username = SecurityUtils.getCurrentUsername();
        if (username == null || "anonymousUser".equals(username) || "SYSTEM".equals(username)) {
            return Collections.emptyMap();
        }
        Map<String, Set<String>> result = new HashMap<>();
        for (Object[] row : userRepository.findUserPageActions(username)) {
            String url = (String) row[0];
            String csv = (String) row[1];
            Set<String> bucket = result.computeIfAbsent(url, k -> new HashSet<>());
            if (csv == null || csv.isEmpty())
                continue;
            for (String s : csv.split(",")) {
                String t = s.trim();
                if (!t.isEmpty())
                    bucket.add(t);
            }
        }
        return result;
    }
}
