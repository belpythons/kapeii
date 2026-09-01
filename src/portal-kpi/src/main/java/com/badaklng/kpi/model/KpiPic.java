package com.badaklng.kpi.model;

import java.util.LinkedHashMap;
import java.util.Map;

/** One non-admin PIC grant — a row of KPI_ACL_TARGET_T joined to
 *  KPI_ACL_USER_T for the person's display name. */
public class KpiPic {

    private String targetName;
    private String username;
    private String displayName;

    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("target_name", targetName);
        m.put("username", username);
        m.put("display_name", displayName);
        return m;
    }

    public String getTargetName() {
        return targetName;
    }

    public void setTargetName(String targetName) {
        this.targetName = targetName;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getDisplayName() {
        return displayName;
    }

    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }
}