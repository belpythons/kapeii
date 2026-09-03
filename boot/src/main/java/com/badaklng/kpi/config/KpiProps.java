package com.badaklng.kpi.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * All KPI application settings, bound from the same env vars the python hybrid
 * service used (KPI_ROOT, KPI_YEAR, KPI_PERIODS, KPI_DB_*, ...). The
 * application.properties file wires the ${KPI_*} placeholders into these
 * properties.
 */
@Component
@ConfigurationProperties(prefix = "kpi")
public class KpiProps {

    private String root = "/home/it-project/kpi-portal/kpi/2025";
    private String uploadSubdir = "_uploads";
    private long maxPdfBytes = 30L * 1024 * 1024;
    private int year = 2025;
    /**
     * Raw pipe-separated period labels (KPI_PERIODS). Spring Boot would split a
     * {@code List<String>} on commas by default, but the env var uses {@code |}
     * as separators — so this stays a String and {@link #periodList()} parses it.
     */
    private String periods = "KPI 2025|Petunjuk Teknis|Tri Wulan - I|Tri Wulan - II|Tri Wulan - III|Tri Wulan - IV";
    private boolean requireViewAuth = false;
    private boolean logViews = false;
    private int docsCacheTtlSec = 30;
    private int maxConcurrentUpload = 4;
    private double uploadSemTimeout = 30.0;
    private int auditListMax = 500;
    /**
     * Badge-only authentication: when true, /api/kpi/upload and /api/kpi/delete
     * accept a badge number (username) WITHOUT a password and trust the identity
     * against the KPI_ACL_USER_T account (must exist + be ACTIVE). No LDAP bind,
     * no password hash. When false, the legacy username+password path runs.
     */
    private boolean badgeOnlyAuth = true;

    private Ldap ldap = new Ldap();
    private ViewAccess viewAccess = new ViewAccess();

    /**
     * Stage 9: position-based VIEW gating (position_id resolved from the LDAP
     * attribute, mapped per-target in KPI_POSITION_ACL_T). Kill-switched OFF by
     * default so the existing anonymous /docs + /file behaviour is untouched
     * until an operator opts in and populates the position ACL.
     */
    public static class ViewAccess {
        private boolean enabled = false;
        /**
         * Optional static username→position override, env KPI_VIEW_POSITIONS,
         * format "username:position;username:position". Consulted by
         * {@link com.badaklng.kpi.service.KpiLdapService#positionOf} BEFORE any
         * LDAP read — lets an operator bootstrap view gating (or run a demo)
         * without touching the directory, and keeps the H2 tests deterministic.
         */
        private String positions = "";

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public String getPositions() {
            return positions;
        }

        public void setPositions(String positions) {
            this.positions = positions;
        }

        /** Parse KPI_VIEW_POSITIONS ("u:pos;u:pos") into username → position. */
        public Map<String, String> positionMap() {
            Map<String, String> out = new java.util.LinkedHashMap<>();
            if (positions == null || positions.trim().isEmpty()) {
                return out;
            }
            for (String pair : positions.split(";")) {
                String p = pair.trim();
                if (p.isEmpty() || !p.contains(":")) {
                    continue;
                }
                int idx = p.indexOf(':');
                String user = p.substring(0, idx).trim();
                String pos = p.substring(idx + 1).trim();
                if (!user.isEmpty() && !pos.isEmpty()) {
                    out.put(user, pos);
                }
            }
            return out;
        }
    }

    public static class Ldap {
        private boolean enabled = true;
        private String servers = "ldap://rldapbtg.badaklng.com:389|o=users;ldap://rldapbtg.badaklng.com:389|o=jkt";
        private String bindDnTpl = "cn={uid},{base}";
        private double connectTimeout = 1.0;
        private double readTimeout = 5.0;
        private int throttleWindowSec = 5 * 60;
        private int throttleMaxFailures = 10;
        /**
         * Stage 9: the directory attribute that carries the user's org position
         * (default "title" — CONFIRM the real attribute with IT before go-live).
         */
        private String positionAttribute = "title";

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        public String getServers() {
            return servers;
        }

        public void setServers(String servers) {
            this.servers = servers;
        }

        public String getBindDnTpl() {
            return bindDnTpl;
        }

        public void setBindDnTpl(String bindDnTpl) {
            this.bindDnTpl = bindDnTpl;
        }

        public double getConnectTimeout() {
            return connectTimeout;
        }

        public void setConnectTimeout(double connectTimeout) {
            this.connectTimeout = connectTimeout;
        }

        public double getReadTimeout() {
            return readTimeout;
        }

        public void setReadTimeout(double readTimeout) {
            this.readTimeout = readTimeout;
        }

        public int getThrottleWindowSec() {
            return throttleWindowSec;
        }

        public void setThrottleWindowSec(int throttleWindowSec) {
            this.throttleWindowSec = throttleWindowSec;
        }

        public int getThrottleMaxFailures() {
            return throttleMaxFailures;
        }

        public void setThrottleMaxFailures(int throttleMaxFailures) {
            this.throttleMaxFailures = throttleMaxFailures;
        }

        public String getPositionAttribute() {
            return positionAttribute;
        }

        public void setPositionAttribute(String positionAttribute) {
            this.positionAttribute = positionAttribute;
        }
    }

    public String getRoot() {
        return root;
    }

    public void setRoot(String root) {
        this.root = root;
    }

    public String getUploadSubdir() {
        return uploadSubdir;
    }

    public void setUploadSubdir(String uploadSubdir) {
        this.uploadSubdir = uploadSubdir;
    }

    public long getMaxPdfBytes() {
        return maxPdfBytes;
    }

    public void setMaxPdfBytes(long maxPdfBytes) {
        this.maxPdfBytes = maxPdfBytes;
    }

    public int getYear() {
        return year;
    }

    public void setYear(int year) {
        this.year = year;
    }

    public String getPeriods() {
        return periods;
    }

    public void setPeriods(String periods) {
        this.periods = periods;
    }

    /** KPI_PERIODS split on {@code |} — the same tuple shape kpi_db used. */
    public List<String> periodList() {
        List<String> out = new ArrayList<>();
        if (periods != null) {
            for (String p : periods.split("\\|")) {
                String t = p.trim();
                if (!t.isEmpty()) {
                    out.add(t);
                }
            }
        }
        return out;
    }

    public boolean isRequireViewAuth() {
        return requireViewAuth;
    }

    public void setRequireViewAuth(boolean requireViewAuth) {
        this.requireViewAuth = requireViewAuth;
    }

    public boolean isLogViews() {
        return logViews;
    }

    public void setLogViews(boolean logViews) {
        this.logViews = logViews;
    }

    public int getDocsCacheTtlSec() {
        return docsCacheTtlSec;
    }

    public void setDocsCacheTtlSec(int docsCacheTtlSec) {
        this.docsCacheTtlSec = docsCacheTtlSec;
    }

    public int getMaxConcurrentUpload() {
        return maxConcurrentUpload;
    }

    public void setMaxConcurrentUpload(int maxConcurrentUpload) {
        this.maxConcurrentUpload = maxConcurrentUpload;
    }

    public double getUploadSemTimeout() {
        return uploadSemTimeout;
    }

    public void setUploadSemTimeout(double uploadSemTimeout) {
        this.uploadSemTimeout = uploadSemTimeout;
    }

    public int getAuditListMax() {
        return auditListMax;
    }

    public void setAuditListMax(int auditListMax) {
        this.auditListMax = auditListMax;
    }

    public boolean isBadgeOnlyAuth() {
        return badgeOnlyAuth;
    }

    public void setBadgeOnlyAuth(boolean badgeOnlyAuth) {
        this.badgeOnlyAuth = badgeOnlyAuth;
    }

    public Ldap getLdap() {
        return ldap;
    }

    public void setLdap(Ldap ldap) {
        this.ldap = ldap;
    }

    public ViewAccess getViewAccess() {
        return viewAccess;
    }

    public void setViewAccess(ViewAccess viewAccess) {
        this.viewAccess = viewAccess;
    }
}
