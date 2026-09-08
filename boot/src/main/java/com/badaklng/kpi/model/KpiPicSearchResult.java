package com.badaklng.kpi.model;

/**
 * Satu hasil pencarian PIC: identitas (badge) + nama tampilan, department,
 * posisi, dan status penanggungan aktif — dibaca langsung dari
 * {@code APP_PERSON} (lihat {@code KpiAdminPicService.search}), menyamai
 * respons {@code source:"hr"} milik pencarian PIC di portal 8117.
 */
public class KpiPicSearchResult {

    private final String badgeNumber;
    private final String fullName;
    private String department;
    private String position;
    private boolean hasKpiAccess;

    public KpiPicSearchResult(String badgeNumber, String fullName) {
        this.badgeNumber = badgeNumber;
        this.fullName = fullName;
    }

    public String getBadgeNumber() {
        return badgeNumber;
    }

    public String getFullName() {
        return fullName;
    }

    public String getDepartment() {
        return department;
    }

    public void setDepartment(String department) {
        this.department = department;
    }

    public String getPosition() {
        return position;
    }

    public void setPosition(String position) {
        this.position = position;
    }

    public boolean isHasKpiAccess() {
        return hasKpiAccess;
    }

    public void setHasKpiAccess(boolean hasKpiAccess) {
        this.hasKpiAccess = hasKpiAccess;
    }
}
