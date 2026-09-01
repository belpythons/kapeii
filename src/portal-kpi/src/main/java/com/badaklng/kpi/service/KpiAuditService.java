package com.badaklng.kpi.service;

import com.badaklng.kpi.config.KpiProps;
import com.badaklng.kpi.model.KpiAuditRow;
import com.badaklng.kpi.repository.KpiDao;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Thin layer over KpiDao.logAttempt / listAudit matching kpi_db.py's
 * log_attempt() contract: a DENIED/ERROR/OK row written on its own short
 * connection (or joined into a surrounding transaction) and NEVER throwing.
 * All deny paths go through {@link #deny(...)} so the audit row is written
 * even when authentication/authorization fails.
 */
@Service
public class KpiAuditService {

    private final KpiDao dao;
    private final KpiProps props;

    public KpiAuditService(KpiDao dao, KpiProps props) {
        this.dao = dao;
        this.props = props;
    }

    /** log_attempt(conn=None) — writes + commits on its own connection. */
    public void log(String action, String result, String denyReason, String authMethod,
                    String actorUser, String actorIp, Integer kpiYear, String targetName,
                    Integer periodIndex, Long docId, String docName, Long docSize,
                    String message, String userAgent) {
        Map<String, Object> p = new HashMap<>();
        p.put("action", action);
        p.put("result", result);
        p.put("deny_reason", denyReason);
        p.put("auth_method", authMethod);
        p.put("actor_user", actorUser);
        p.put("actor_ip", actorIp);
        p.put("kpi_year", kpiYear);
        p.put("target_name", targetName);
        p.put("period_index", periodIndex);
        p.put("doc_id", docId);
        p.put("doc_name", docName);
        p.put("doc_size", docSize);
        p.put("message", message);
        p.put("user_agent", userAgent);
        dao.logAttempt(p);
    }

    /** Mirrors the inner deny() helper of serve.py._kpi_authenticate. */
    public void deny(String action, String denyReason, String authMethod,
                     String actorUser, String actorIp, String userAgent) {
        log(action, "DENIED", denyReason, authMethod, actorUser, actorIp,
                null, null, null, null, null, null, null, userAgent);
    }

    /** list_audit(filters, limit) capped by kpi.audit-list-max. */
    public List<KpiAuditRow> listAudit(Map<String, String> filters, int limit) {
        return dao.listAudit(filters, limit, props.getAuditListMax());
    }
}