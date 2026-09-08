package com.badaklng.kpi.model;

/** Satu hasil pencarian LDAP: identitas (badge) + nama tampilan. */
public class KpiLdapPerson {

    private final String badgeNumber;
    private final String fullName;

    public KpiLdapPerson(String badgeNumber, String fullName) {
        this.badgeNumber = badgeNumber;
        this.fullName = fullName;
    }

    public String getBadgeNumber() {
        return badgeNumber;
    }

    public String getFullName() {
        return fullName;
    }
}
