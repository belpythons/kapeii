package com.badaklng.kpi.model;

import java.util.LinkedHashMap;
import java.util.Map;

/** A row of KPI_DOC_T (metadata only; the blob lives in the DAO layer). */
public class KpiDoc {

    private long docId;
    private int kpiYear;
    private String targetName;
    private int periodIndex;
    private String periodLabel;
    private String docName;
    private String contentType;
    private long docSize;
    private String docSha256;
    private String sourcePath;
    private String status;
    private String createdBy;
    private String createdDate;
    private String updatedBy;
    private String updatedDate;

    /** Shape used by GET /api/kpi/docs — matches list_docs() in kpi_db.py. */
    public Map<String, Object> toListMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("doc_id", docId);
        m.put("target_name", targetName);
        m.put("period_index", periodIndex);
        m.put("period_label", periodLabel);
        m.put("doc_name", docName);
        m.put("doc_size", docSize);
        m.put("updated_at", updatedDate);
        m.put("updated_by", updatedBy);
        return m;
    }

    /** Full metadata shape — matches get_doc_meta() dict in kpi_db.py. */
    public Map<String, Object> toMetaMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("doc_id", docId);
        m.put("kpi_year", kpiYear);
        m.put("target_name", targetName);
        m.put("period_index", periodIndex);
        m.put("period_label", periodLabel);
        m.put("doc_name", docName);
        m.put("content_type", contentType);
        m.put("doc_size", docSize);
        m.put("doc_sha256", docSha256);
        m.put("source_path", sourcePath);
        m.put("status", status);
        m.put("created_by", createdBy);
        m.put("created_date", createdDate);
        m.put("updated_by", updatedBy);
        m.put("updated_date", updatedDate);
        return m;
    }

    public long getDocId() {
        return docId;
    }

    public void setDocId(long docId) {
        this.docId = docId;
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

    public int getPeriodIndex() {
        return periodIndex;
    }

    public void setPeriodIndex(int periodIndex) {
        this.periodIndex = periodIndex;
    }

    public String getPeriodLabel() {
        return periodLabel;
    }

    public void setPeriodLabel(String periodLabel) {
        this.periodLabel = periodLabel;
    }

    public String getDocName() {
        return docName;
    }

    public void setDocName(String docName) {
        this.docName = docName;
    }

    public String getContentType() {
        return contentType;
    }

    public void setContentType(String contentType) {
        this.contentType = contentType;
    }

    public long getDocSize() {
        return docSize;
    }

    public void setDocSize(long docSize) {
        this.docSize = docSize;
    }

    public String getDocSha256() {
        return docSha256;
    }

    public void setDocSha256(String docSha256) {
        this.docSha256 = docSha256;
    }

    public String getSourcePath() {
        return sourcePath;
    }

    public void setSourcePath(String sourcePath) {
        this.sourcePath = sourcePath;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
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
