package com.badaklng.kpi.model;

import java.math.BigDecimal;

/** A row of KPI_CAPAIAN_T — capaian TW & tanggal Performance Dialogue per unit kerja. */
public class KpiCapaian {

    private int kpiYear;
    private String targetName;
    private BigDecimal capaianTw1;
    private BigDecimal capaianTw2;
    private BigDecimal capaianTw3;
    private BigDecimal capaianTw4;
    /** yyyy-MM-dd, atau null bila belum diisi. */
    private String dialogTw1Date;
    private String dialogTw2Date;
    private String dialogTw3Date;
    private String dialogTw4Date;
    private String createdBy;
    private String createdDate;
    private String updatedBy;
    private String updatedDate;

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

    public BigDecimal getCapaianTw1() {
        return capaianTw1;
    }

    public void setCapaianTw1(BigDecimal capaianTw1) {
        this.capaianTw1 = capaianTw1;
    }

    public BigDecimal getCapaianTw2() {
        return capaianTw2;
    }

    public void setCapaianTw2(BigDecimal capaianTw2) {
        this.capaianTw2 = capaianTw2;
    }

    public BigDecimal getCapaianTw3() {
        return capaianTw3;
    }

    public void setCapaianTw3(BigDecimal capaianTw3) {
        this.capaianTw3 = capaianTw3;
    }

    public BigDecimal getCapaianTw4() {
        return capaianTw4;
    }

    public void setCapaianTw4(BigDecimal capaianTw4) {
        this.capaianTw4 = capaianTw4;
    }

    public String getDialogTw1Date() {
        return dialogTw1Date;
    }

    public void setDialogTw1Date(String dialogTw1Date) {
        this.dialogTw1Date = dialogTw1Date;
    }

    public String getDialogTw2Date() {
        return dialogTw2Date;
    }

    public void setDialogTw2Date(String dialogTw2Date) {
        this.dialogTw2Date = dialogTw2Date;
    }

    public String getDialogTw3Date() {
        return dialogTw3Date;
    }

    public void setDialogTw3Date(String dialogTw3Date) {
        this.dialogTw3Date = dialogTw3Date;
    }

    public String getDialogTw4Date() {
        return dialogTw4Date;
    }

    public void setDialogTw4Date(String dialogTw4Date) {
        this.dialogTw4Date = dialogTw4Date;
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
