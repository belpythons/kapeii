package com.badaklng.kpi.model;

import java.util.LinkedHashMap;
import java.util.Map;

/** One position→target VIEW grant — a row of KPI_POSITION_ACL_T (Stage 9).
 *  "Everyone whose LDAP position attribute equals POSITION_ID may view TARGET_NAME." */
public class KpiPositionAcl {

    private String positionId;
    private int kpiYear;
    private String targetName;
    private String active;
    private String updatedBy;
    private String updatedDate;

    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("position_id", positionId);
        m.put("kpi_year", kpiYear);
        m.put("target_name", targetName);
        m.put("active", active);
        m.put("updated_by", updatedBy);
        m.put("updated_date", updatedDate);
        return m;
    }

    public String getPositionId() {
        return positionId;
    }

    public void setPositionId(String positionId) {
        this.positionId = positionId;
    }

    public int getKpiYear() {
        return kpiYear;
    }

    public void setKpiYear(int kpiYear) {
        this.kpiYear = kpiYear;
    }

    public String getTargetName() {
        return targetName;
    }

    public void setTargetName(String targetName) {
        this.targetName = targetName;
    }

    public String getActive() {
        return active;
    }

    public void setActive(String active) {
        this.active = active;
    }

    public String getUpdatedBy() {
        return updatedBy;
    }

    public void setUpdatedBy(String updatedBy) {
        this.updatedBy = updatedBy;
    }

    public String getUpdatedDate() {
        return updatedDate;
    }

    public void setUpdatedDate(String updatedDate) {
        this.updatedDate = updatedDate;
    }
}