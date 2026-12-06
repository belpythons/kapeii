package com.badaklng.platform.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/** TEST DOUBLE untuk pustaka internal `platform` (tidak tersedia di lingkungan penyusunan laporan). */
public final class SecurityUtils {
    private SecurityUtils() {}

    public static String getCurrentUsername() {
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        return a == null ? "SYSTEM" : a.getName();
    }
}
