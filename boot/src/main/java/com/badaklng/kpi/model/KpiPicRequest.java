package com.badaklng.kpi.model;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/** Satu pengajuan PIC beserta daftar department/section yang diminta. */
public class KpiPicRequest {

    public static final String PENDING = "PENDING";
    public static final String APPROVED = "APPROVED";
    public static final String REJECTED = "REJECTED";

    private long reqId;
    /** Nomor badge pengaju = app_user.username = KPI_ACL_USER_T.USERNAME. */
    private String username;
    /** Diisi dari app_user.full_name saat dibaca untuk tampilan admin. */
    private String fullName;
    private String status;
    private String rejectReason;
    private String notified;
    private String createdBy;
    private Date createdDate;
    private String updatedBy;
    private Date updatedDate;
    private List<Line> lines = new ArrayList<Line>();

    /** Satu department atau section yang dicentang pengaju. */
    public static class Line {
        private String targetName;
        private boolean selected;
        /** SUB (department) atau SECTION — dari KPI_TARGET_T, untuk tampilan. */
        private String rowLevel;
        private String division;
        private String parentTarget;

        public String getTargetName() { return targetName; }
        public void setTargetName(String targetName) { this.targetName = targetName; }
        public boolean isSelected() { return selected; }
        public void setSelected(boolean selected) { this.selected = selected; }
        public String getRowLevel() { return rowLevel; }
        public void setRowLevel(String rowLevel) { this.rowLevel = rowLevel; }
        public String getDivision() { return division; }
        public void setDivision(String division) { this.division = division; }
        public String getParentTarget() { return parentTarget; }
        public void setParentTarget(String parentTarget) { this.parentTarget = parentTarget; }
        public boolean isSection() { return "SECTION".equals(rowLevel); }
    }

    /**
     * Tanggal yang ditampilkan di tabel admin: selama PENDING yang relevan
     * adalah kapan diajukan; setelah diproses yang relevan kapan diputuskan.
     */
    public Date getDisplayDate() {
        return PENDING.equals(status) || updatedDate == null ? createdDate : updatedDate;
    }

    /** Siapa yang menghasilkan {@link #getDisplayDate()} — untuk tooltip. */
    public String getDisplayActor() {
        return PENDING.equals(status) || updatedBy == null ? createdBy : updatedBy;
    }

    public boolean isPending() { return PENDING.equals(status); }
    public boolean isRejected() { return REJECTED.equals(status); }
    public boolean isApproved() { return APPROVED.equals(status); }

    public long getReqId() { return reqId; }
    public void setReqId(long reqId) { this.reqId = reqId; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getRejectReason() { return rejectReason; }
    public void setRejectReason(String rejectReason) { this.rejectReason = rejectReason; }
    public String getNotified() { return notified; }
    public void setNotified(String notified) { this.notified = notified; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    public Date getCreatedDate() { return createdDate; }
    public void setCreatedDate(Date createdDate) { this.createdDate = createdDate; }
    public String getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(String updatedBy) { this.updatedBy = updatedBy; }
    public Date getUpdatedDate() { return updatedDate; }
    public void setUpdatedDate(Date updatedDate) { this.updatedDate = updatedDate; }
    public List<Line> getLines() { return lines; }
    public void setLines(List<Line> lines) { this.lines = lines; }
}
