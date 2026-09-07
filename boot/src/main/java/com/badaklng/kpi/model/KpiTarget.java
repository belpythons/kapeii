package com.badaklng.kpi.model;

import java.util.LinkedHashMap;
import java.util.Map;

/** A row of KPI_TARGET_T — the org taxonomy (44 rows for 2025). */
public class KpiTarget {

    private int kpiYear;
    private String targetName;
    private String rowLevel;
    private String parentTarget;
    private String division;
    private int displayOrder;
    private String active;
    private String createdBy;
    private String createdDate;
    private String updatedBy;
    private String updatedDate;

    /** Python's list_targets returned rows as dicts; reproduce that shape. */
    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("kpi_year", kpiYear);
        m.put("target_name", targetName);
        m.put("row_level", rowLevel);
        m.put("parent_target", parentTarget);
        m.put("division", division);
        m.put("display_order", displayOrder);
        m.put("active", active);
        m.put("created_by", createdBy);
        m.put("created_date", createdDate);
        m.put("updated_by", updatedBy);
        m.put("updated_date", updatedDate);
        return m;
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

    public String getRowLevel() {
        return rowLevel;
    }

    public void setRowLevel(String rowLevel) {
        this.rowLevel = rowLevel;
    }

    public String getParentTarget() {
        return parentTarget;
    }

    public void setParentTarget(String parentTarget) {
        this.parentTarget = parentTarget;
    }

    public String getDivision() {
        return division;
    }

    public void setDivision(String division) {
        this.division = division;
    }

    public int getDisplayOrder() {
        return displayOrder;
    }

    public void setDisplayOrder(int displayOrder) {
        this.displayOrder = displayOrder;
    }

    public String getActive() {
        return active;
    }

    public void setActive(String active) {
        this.active = active;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(String createdBy) {
        this.createdBy = createdBy;
    }

    public String getCreatedDate() {
        return createdDate;
    }

    public void setCreatedDate(String createdDate) {
        this.createdDate = createdDate;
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
