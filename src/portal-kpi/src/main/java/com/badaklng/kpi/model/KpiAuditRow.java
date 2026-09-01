package com.badaklng.kpi.model;

import java.util.LinkedHashMap;
import java.util.Map;

/** A row of KPI_AUDIT_LOG_T. */
public class KpiAuditRow {

    private long logId;
    private String logDate;
    private String action;
    private String result;
    private String denyReason;
    private String authMethod;
    private String actorUser;
    private String actorIp;
    private Integer kpiYear;
    private String targetName;
    private Integer periodIndex;
    private Long docId;
    private String docName;
    private Long docSize;
    private String message;
    private String userAgent;

    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("log_id", logId);
        m.put("log_date", logDate);
        m.put("action", action);
        m.put("result", result);
        m.put("deny_reason", denyReason);
        m.put("auth_method", authMethod);
        m.put("actor_user", actorUser);
        m.put("actor_ip", actorIp);
        m.put("kpi_year", kpiYear);
        m.put("target_name", targetName);
        m.put("period_index", periodIndex);
        m.put("doc_id", docId);
        m.put("doc_name", docName);
        m.put("doc_size", docSize);
        m.put("message", message);
        m.put("user_agent", userAgent);
        return m;
    }

    public long getLogId() {
        return logId;
    }

    public void setLogId(long logId) {
        this.logId = logId;
    }

    public String getLogDate() {
        return logDate;
    }

    public void setLogDate(String logDate) {
        this.logDate = logDate;
    }

    public String getAction() {
        return action;
    }

    public void setAction(String action) {
        this.action = action;
    }

    public String getResult() {
        return result;
    }

    public void setResult(String result) {
        this.result = result;
    }

    public String getDenyReason() {
        return denyReason;
    }

    public void setDenyReason(String denyReason) {
        this.denyReason = denyReason;
    }

    public String getAuthMethod() {
        return authMethod;
    }

    public void setAuthMethod(String authMethod) {
        this.authMethod = authMethod;
    }

    public String getActorUser() {
        return actorUser;
    }

    public void setActorUser(String actorUser) {
        this.actorUser = actorUser;
    }

    public String getActorIp() {
        return actorIp;
    }

    public void setActorIp(String actorIp) {
        this.actorIp = actorIp;
    }

    public Integer getKpiYear() {
        return kpiYear;
    }

    public void setKpiYear(Integer kpiYear) {
        this.kpiYear = kpiYear;
    }

    public String getTargetName() {
        return targetName;
    }

    public void setTargetName(String targetName) {
        this.targetName = targetName;
    }

    public Integer getPeriodIndex() {
        return periodIndex;
    }

    public void setPeriodIndex(Integer periodIndex) {
        this.periodIndex = periodIndex;
    }

    public Long getDocId() {
        return docId;
    }

    public void setDocId(Long docId) {
        this.docId = docId;
    }

    public String getDocName() {
        return docName;
    }

    public void setDocName(String docName) {
        this.docName = docName;
    }

    public Long getDocSize() {
        return docSize;
    }

    public void setDocSize(Long docSize) {
        this.docSize = docSize;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public String getUserAgent() {
        return userAgent;
    }

    public void setUserAgent(String userAgent) {
        this.userAgent = userAgent;
    }
}
