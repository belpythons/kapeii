package com.badaklng.kpi.repository;

import com.badaklng.kpi.model.KpiAclUser;
import com.badaklng.kpi.model.KpiAuditRow;
import com.badaklng.kpi.model.KpiDoc;
import com.badaklng.kpi.model.KpiPic;
import com.badaklng.kpi.model.KpiPositionAcl;
import com.badaklng.kpi.model.KpiTarget;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.Blob;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Data-access layer for the six KPI_* tables — a direct port of the python
 * hybrid's kpi_db.py, using Spring JdbcTemplate instead of oracledb.
 *
 * Behavioural contracts preserved exactly:
 *  - read paths (list_docs/get_doc_meta/get_doc_blob/list_targets) NEVER throw;
 *    DB errors degrade to []/null so the public grid keeps rendering.
 *  - ACL paths (acl_get_user/acl_can/acl_targets) fail CLOSED (null/false on
 *    DB error) — a broken DB must deny, never allow.
 *  - write paths (upsert/soft_delete) roll back on error, then write a
 *    RESULT='ERROR' audit row on a separate connection, then throw KpiDbError.
 */
@Repository
public class KpiDao {

    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    private final JdbcTemplate jdbc;

    public KpiDao(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // ── helpers ──────────────────────────────────────────────────────────────

    private static String iso(Timestamp ts) {
        if (ts == null) {
            return null;
        }
        LocalDateTime ldt = ts.toLocalDateTime();
        String base = ldt.format(ISO);
        // python kpi_db._iso uses datetime.isoformat(): 6-digit micros only
        // when non-zero, otherwise bare seconds.
        if (ldt.getNano() != 0) {
            return base + String.format(".%06d", ldt.getNano() / 1000);
        }
        return base;
    }

    private static String str(ResultSet rs, String col) throws java.sql.SQLException {
        return rs.getString(col);
    }

    private static String str(Object o) {
        if (o == null) {
            return null;
        }
        return String.valueOf(o);
    }

    private static Object num(Object o) {
        return o instanceof Number ? o : null;
    }

    private static byte[] blob(ResultSet rs, String col) throws java.sql.SQLException {
        byte[] b = rs.getBytes(col);
        return b;
    }

    private static Blob mkBlob(java.sql.Connection c, byte[] data) throws java.sql.SQLException {
        Blob b = c.createBlob();
        b.setBytes(1, data);
        return b;
    }

    private static Number number(Object o) {
        return o instanceof Number ? (Number) o : null;
    }

    private static java.util.Date date(Object o) {
        if (o instanceof java.util.Date) {
            return (java.util.Date) o;
        }
        return null;
    }

    /** DOC_FILE from a row map may come back as byte[] (H2/dev) or Blob / oracle.sql.BLOB. */
    private static byte[] docBytes(Object o) {
        if (o == null) {
            return null;
        }
        if (o instanceof byte[]) {
            return (byte[]) o;
        }
        if (o instanceof Blob) {
            try {
                Blob b = (Blob) o;
                long len = b.length();
                if (len > Integer.MAX_VALUE) {
                    return null;
                }
                return b.getBytes(1, (int) len);
            } catch (Exception e) {
                return null;
            }
        }
        return null;
    }

    /** Normalize one FOR-UPDATE row map (Oracle NUMBERS may surface as BigDecimal). */
    private static void normalize(Map<String, Object> row) {
        row.put("DOC_ID", number(row.get("DOC_ID")).longValue());
        row.put("KPI_YEAR", number(row.get("KPI_YEAR")).intValue());
        if (row.get("PERIOD_INDEX") instanceof Number) {
            row.put("PERIOD_INDEX", number(row.get("PERIOD_INDEX")).intValue());
        }
        if (row.get("DOC_SIZE") instanceof Number) {
            row.put("DOC_SIZE", number(row.get("DOC_SIZE")).longValue());
        }
        row.put("APP_FILE_ID", str(row.get("APP_FILE_ID")));
        row.put("DOC_FILE", docBytes(row.get("DOC_FILE")));
        // Timestamps: oracle.sql.TIMESTAMP cannot be set via setTimestamp directly.
        row.put("CREATED_DATE", date(row.get("CREATED_DATE")));
        row.put("UPDATED_DATE", date(row.get("UPDATED_DATE")));
    }

    // ── KPI_TARGET_T / KPI_DOC_T — read ──────────────────────────────────────

    /** list_docs(): active docs for one KPI year; [] on DB error (never throws). */
    public List<KpiDoc> listDocs(int year) {
        try {
            return jdbc.query(
                    "SELECT DOC_ID, TARGET_NAME, PERIOD_INDEX, PERIOD_LABEL, DOC_NAME, "
                            + "DOC_SIZE, UPDATED_DATE, UPDATED_BY "
                            + "FROM KPI_DOC_T "
                            + "WHERE KPI_YEAR = ? AND STATUS = 'A' "
                            + "ORDER BY TARGET_NAME, PERIOD_INDEX",
                    new Object[]{year},
                    (rs, i) -> {
                        KpiDoc d = new KpiDoc();
                        d.setDocId(rs.getLong("DOC_ID"));
                        d.setTargetName(rs.getString("TARGET_NAME"));
                        d.setPeriodIndex(rs.getInt("PERIOD_INDEX"));
                        d.setPeriodLabel(rs.getString("PERIOD_LABEL"));
                        d.setDocName(rs.getString("DOC_NAME"));
                        d.setDocSize(rs.getLong("DOC_SIZE"));
                        d.setUpdatedDate(iso(rs.getTimestamp("UPDATED_DATE")));
                        d.setUpdatedBy(rs.getString("UPDATED_BY"));
                        return d;
                    });
        } catch (Exception e) {
            System.out.println("[kpi-db] list_docs error: " + e);
            return new ArrayList<>();
        }
    }

    /** get_doc_meta(): full metadata of one doc (no blob); null if missing or on error. */
    public KpiDoc getDocMeta(long docId) {
        try {
            List<KpiDoc> rows = jdbc.query(
                    "SELECT DOC_ID, KPI_YEAR, TARGET_NAME, PERIOD_INDEX, PERIOD_LABEL, DOC_NAME, "
                            + "CONTENT_TYPE, DOC_SIZE, DOC_SHA256, SOURCE_PATH, STATUS, "
                            + "CREATED_BY, CREATED_DATE, UPDATED_BY, UPDATED_DATE "
                            + "FROM KPI_DOC_T WHERE DOC_ID = ?",
                    new Object[]{docId},
                    (rs, i) -> {
                        KpiDoc d = new KpiDoc();
                        d.setDocId(rs.getLong("DOC_ID"));
                        d.setKpiYear(rs.getInt("KPI_YEAR"));
                        d.setTargetName(rs.getString("TARGET_NAME"));
                        d.setPeriodIndex(rs.getInt("PERIOD_INDEX"));
                        d.setPeriodLabel(rs.getString("PERIOD_LABEL"));
                        d.setDocName(rs.getString("DOC_NAME"));
                        d.setContentType(rs.getString("CONTENT_TYPE"));
                        d.setDocSize(rs.getLong("DOC_SIZE"));
                        d.setDocSha256(rs.getString("DOC_SHA256"));
                        d.setSourcePath(rs.getString("SOURCE_PATH"));
                        d.setStatus(rs.getString("STATUS"));
                        d.setCreatedBy(rs.getString("CREATED_BY"));
                        d.setCreatedDate(iso(rs.getTimestamp("CREATED_DATE")));
                        d.setUpdatedBy(rs.getString("UPDATED_BY"));
                        d.setUpdatedDate(iso(rs.getTimestamp("UPDATED_DATE")));
                        return d;
                    });
            return rows.isEmpty() ? null : rows.get(0);
        } catch (Exception e) {
            System.out.println("[kpi-db] get_doc_meta error: " + e);
            return null;
        }
    }

    /** get_doc_blob(): (content, doc_name, content_type) of an ACTIVE doc; null otherwise.
     *  Stage 8: the bytes live in the platform APP_FILE table (referenced by
     *  KPI_DOC_T.APP_FILE_ID). While APP_FILE_ID is NULL the legacy DOC_FILE
     *  BLOB is served instead — this is the graceful fallback during the
     *  DOC_FILE -> APP_FILE migration, removed after cutover. */
    public KpiBlob getDocBlob(long docId) {
        try {
            List<KpiBlob> rows = jdbc.query(
                    "SELECT d.DOC_FILE, d.APP_FILE_ID, a.FILE_DATA AS APP_DATA, "
                            + "d.DOC_NAME, d.CONTENT_TYPE "
                            + "FROM KPI_DOC_T d "
                            + "LEFT JOIN APP_FILE a ON a.FILE_ID = d.APP_FILE_ID "
                            + "WHERE d.DOC_ID = ? AND d.STATUS = 'A'",
                    new Object[]{docId},
                    (rs, i) -> {
                        String appFileId = rs.getString("APP_FILE_ID");
                        byte[] content = appFileId != null ? blob(rs, "APP_DATA") : blob(rs, "DOC_FILE");
                        if (content == null) {
                            return null;
                        }
                        return new KpiBlob(content, rs.getString("DOC_NAME"), rs.getString("CONTENT_TYPE"));
                    });
            if (rows.isEmpty()) {
                return null;
            }
            return rows.get(0);
        } catch (Exception e) {
            System.out.println("[kpi-db] get_doc_blob error: " + e);
            return null;
        }
    }

    /** Read the byte[] of one platform APP_FILE row, null if absent / on error.
     *  Used to preserve archival history bytes when superseding/soft-deleting a
     *  doc whose current blob lives in APP_FILE (DOC_FILE is NULL post-migration). */
    public byte[] getAppFileBytes(String appFileId) {
        if (appFileId == null) {
            return null;
        }
        try {
            List<byte[]> rows = jdbc.query(
                    "SELECT FILE_DATA FROM APP_FILE WHERE FILE_ID = ?",
                    new Object[]{appFileId},
                    (rs, i) -> blob(rs, "FILE_DATA"));
            return rows.isEmpty() ? null : rows.get(0);
        } catch (Exception e) {
            System.out.println("[kpi-db] get_app_file_bytes error: " + e);
            return null;
        }
    }

    /** list_targets(): taxonomy rows for a year, ordered by DISPLAY_ORDER; [] on error. */
    public List<KpiTarget> listTargets(int year) {
        try {
            return jdbc.query(
                    "SELECT KPI_YEAR, TARGET_NAME, ROW_LEVEL, PARENT_TARGET, DIVISION, "
                            + "DISPLAY_ORDER, ACTIVE, CREATED_BY, CREATED_DATE, UPDATED_BY, UPDATED_DATE "
                            + "FROM KPI_TARGET_T WHERE KPI_YEAR = ? ORDER BY DISPLAY_ORDER",
                    new Object[]{year},
                    (rs, i) -> {
                        KpiTarget t = new KpiTarget();
                        t.setKpiYear(rs.getInt("KPI_YEAR"));
                        t.setTargetName(rs.getString("TARGET_NAME"));
                        t.setRowLevel(rs.getString("ROW_LEVEL"));
                        t.setParentTarget(rs.getString("PARENT_TARGET"));
                        t.setDivision(rs.getString("DIVISION"));
                        t.setDisplayOrder(rs.getInt("DISPLAY_ORDER"));
                        t.setActive(rs.getString("ACTIVE"));
                        t.setCreatedBy(rs.getString("CREATED_BY"));
                        t.setCreatedDate(iso(rs.getTimestamp("CREATED_DATE")));
                        t.setUpdatedBy(rs.getString("UPDATED_BY"));
                        t.setUpdatedDate(iso(rs.getTimestamp("UPDATED_DATE")));
                        return t;
                    });
        } catch (Exception e) {
            System.out.println("[kpi-db] list_targets error: " + e);
            return new ArrayList<>();
        }
    }

    // ── KPI_ACL — read ───────────────────────────────────────────────────────

    /** acl_get_user(): exact (case-sensitive) account lookup; null on miss or DB error. */
    public KpiAclUser aclGetUser(String username) {
        try {
            List<KpiAclUser> rows = jdbc.query(
                    "SELECT USERNAME, DISPLAY_NAME, AUTH_MODE, PASSWORD_HASH, LEGACY_HASH, "
                            + "LDAP_UID, IS_ADMIN, ACTIVE, UPLOAD_FOLDER, NOTES, "
                            + "CREATED_BY, CREATED_DATE, UPDATED_BY, UPDATED_DATE "
                            + "FROM KPI_ACL_USER_T WHERE USERNAME = ?",
                    new Object[]{username},
                    (rs, i) -> {
                        KpiAclUser u = new KpiAclUser();
                        u.setUsername(rs.getString("USERNAME"));
                        u.setDisplayName(rs.getString("DISPLAY_NAME"));
                        u.setAuthMode(rs.getString("AUTH_MODE"));
                        u.setPasswordHash(rs.getString("PASSWORD_HASH"));
                        u.setLegacyHash(rs.getString("LEGACY_HASH"));
                        u.setLdapUid(rs.getString("LDAP_UID"));
                        u.setIsAdmin(rs.getString("IS_ADMIN"));
                        u.setActive(rs.getString("ACTIVE"));
                        u.setUploadFolder(rs.getString("UPLOAD_FOLDER"));
                        u.setNotes(rs.getString("NOTES"));
                        u.setCreatedBy(rs.getString("CREATED_BY"));
                        u.setCreatedDate(iso(rs.getTimestamp("CREATED_DATE")));
                        u.setUpdatedBy(rs.getString("UPDATED_BY"));
                        u.setUpdatedDate(iso(rs.getTimestamp("UPDATED_DATE")));
                        return u;
                    });
            if (!rows.isEmpty()) {
                return rows.get(0);
            }
            // Fallback to platform app_user table
            List<KpiAclUser> platformUsers = jdbc.query(
                    "SELECT username, full_name, password, auth_type, active_flag "
                            + "FROM app_user WHERE username = ?",
                    new Object[]{username},
                    (rs, i) -> {
                        KpiAclUser u = new KpiAclUser();
                        u.setUsername(rs.getString("username"));
                        u.setDisplayName(rs.getString("full_name"));
                        u.setAuthMode(rs.getString("auth_type"));
                        u.setPasswordHash(rs.getString("password"));
                        u.setIsAdmin("admin".equalsIgnoreCase(rs.getString("username")) ? "Y" : "N");
                        u.setActive(rs.getString("active_flag"));
                        return u;
                    });
            return platformUsers.isEmpty() ? null : platformUsers.get(0);
        } catch (Exception e) {
            System.out.println("[kpi-db] acl_get_user error: " + e);
            return null;
        }
    }

    /** acl_can(): exact-match grant check; false (fail closed) on DB error. */
    public boolean aclCan(String username, int year, String target, String verb) {
        String col;
        if ("UPLOAD".equals(verb)) {
            col = "CAN_UPLOAD";
        } else if ("DELETE".equals(verb)) {
            col = "CAN_DELETE";
        } else {
            throw new IllegalArgumentException("verb tidak dikenal: " + verb + " (harus 'UPLOAD' atau 'DELETE')");
        }
        try {
            // column name comes from the whitelist above — safe to interpolate
            List<Map<String, Object>> rows = jdbc.queryForList(
                    "SELECT " + col + " FROM KPI_ACL_TARGET_T "
                            + "WHERE USERNAME = ? AND KPI_YEAR = ? AND TARGET_NAME = ? AND ACTIVE = 'Y'",
                    username, year, target);
            if (rows.isEmpty()) {
                return false;
            }
            Object v = rows.get(0).get(col);
            return v != null && "Y".equals(String.valueOf(v));
        } catch (Exception e) {
            System.out.println("[kpi-db] acl_can error: " + e);
            return false;
        }
    }

    /** acl_targets(): all targets the user can upload or delete to; [] on error (fail closed). */
    public List<String> aclTargets(String username, int year) {
        try {
            return jdbc.query(
                    "SELECT DISTINCT TARGET_NAME FROM KPI_ACL_TARGET_T "
                            + "WHERE USERNAME = ? AND KPI_YEAR = ? AND ACTIVE = 'Y' "
                            + "AND (CAN_UPLOAD = 'Y' OR CAN_DELETE = 'Y') ORDER BY TARGET_NAME",
                    new Object[]{username, year},
                    (rs, i) -> rs.getString(1));
        } catch (Exception e) {
            System.out.println("[kpi-db] acl_targets error: " + e);
            return new ArrayList<>();
        }
    }

    /** list_pics(): active non-admin PIC grants (target_name, username,
     *  display_name) for a year, optionally filtered to one target. Reads are
     *  fail-OPEN: a DB error degrades to [] so the public grid/PIC page keeps
     *  rendering (same contract as list_targets). IS_ADMIN='Y' accounts
     *  (the break-glass admin) are excluded from PIC lists by design. */
    public List<KpiPic> listPics(int year, String targetName) {
        try {
            String sql = "SELECT a.TARGET_NAME, a.USERNAME, u.DISPLAY_NAME "
                    + "FROM KPI_ACL_TARGET_T a "
                    + "JOIN KPI_ACL_USER_T u ON u.USERNAME = a.USERNAME "
                    + "WHERE a.KPI_YEAR = ? AND a.ACTIVE = 'Y' "
                    + "AND (a.CAN_UPLOAD = 'Y' OR a.CAN_DELETE = 'Y') "
                    + "AND u.ACTIVE = 'Y' AND u.IS_ADMIN = 'N'";
            List<Object> args = new ArrayList<>();
            args.add(year);
            if (targetName != null) {
                sql += " AND a.TARGET_NAME = ?";
                args.add(targetName);
            }
            sql += " ORDER BY a.TARGET_NAME, u.DISPLAY_NAME, a.USERNAME";
            return jdbc.query(sql, args.toArray(), (rs, i) -> {
                KpiPic p = new KpiPic();
                p.setTargetName(rs.getString("TARGET_NAME"));
                p.setUsername(rs.getString("USERNAME"));
                p.setDisplayName(rs.getString("DISPLAY_NAME"));
                return p;
            });
        } catch (Exception e) {
            System.out.println("[kpi-db] list_pics error: " + e);
            return new ArrayList<>();
        }
    }

    /** list_users(): returns all active users from KPI_ACL_USER_T and app_user for PIC assignment dropdowns. */
    public List<Map<String, Object>> listUsers() {
        try {
            return jdbc.query(
                    "SELECT USERNAME, DISPLAY_NAME, AUTH_MODE FROM ("
                            + "  SELECT USERNAME, DISPLAY_NAME, AUTH_MODE FROM KPI_ACL_USER_T WHERE ACTIVE = 'Y' "
                            + "  UNION "
                            + "  SELECT username AS USERNAME, full_name AS DISPLAY_NAME, auth_type AS AUTH_MODE FROM app_user WHERE active_flag = 'Y'"
                            + ") ORDER BY DISPLAY_NAME, USERNAME",
                    (rs, i) -> {
                        Map<String, Object> m = new LinkedHashMap<>();
                        String name = rs.getString("DISPLAY_NAME");
                        String user = rs.getString("USERNAME");
                        m.put("username", user);
                        m.put("display_name", name != null && !name.isEmpty() ? name : user);
                        m.put("auth_mode", rs.getString("AUTH_MODE"));
                        return m;
                    });
        } catch (Exception e) {
            System.out.println("[kpi-db] list_users error: " + e);
            return new ArrayList<>();
        }
    }

    /** ensureAclUser(): ensures a user exists in KPI_ACL_USER_T (synced from app_user / LDAP). */
    public void ensureAclUser(String username, String displayName, String authMode) {
        if (username == null || username.trim().isEmpty()) return;
        String u = username.trim();
        if (aclGetUser(u) != null) return;
        try {
            String disp = (displayName != null && !displayName.trim().isEmpty()) ? displayName.trim() : u;
            String mode = (authMode != null && !authMode.trim().isEmpty()) ? authMode.trim() : "LDAP";
            jdbc.update(
                    "INSERT INTO KPI_ACL_USER_T (USERNAME, DISPLAY_NAME, AUTH_MODE, IS_ADMIN, ACTIVE, CREATED_BY, CREATED_DATE) "
                            + "VALUES (?, ?, ?, 'N', 'Y', 'SYSTEM', SYSDATE)",
                    u, disp, mode);
        } catch (Exception e) {
            System.out.println("[kpi-db] ensureAclUser error: " + e);
        }
    }

    /** upsertPic(): sets/assigns a PIC for a department/section (TARGET_NAME) and year. */
    public boolean upsertPic(int year, String targetName, String username, String createdBy) {
        try {
            ensureAclUser(username, username, "LDAP");
            String actor = createdBy == null ? "admin" : createdBy;
            // Deactivate any old active PIC grant for this target/user combo first
            jdbc.update(
                    "UPDATE KPI_ACL_TARGET_T SET ACTIVE = 'N', UPDATED_BY = ?, UPDATED_DATE = SYSDATE "
                            + "WHERE KPI_YEAR = ? AND TARGET_NAME = ? AND USERNAME = ?",
                    actor, year, targetName, username);
            // Insert fresh active grant
            jdbc.update(
                    "INSERT INTO KPI_ACL_TARGET_T (USERNAME, KPI_YEAR, TARGET_NAME, CAN_UPLOAD, CAN_DELETE, ACTIVE, CREATED_BY, CREATED_DATE) "
                            + "VALUES (?, ?, ?, 'Y', 'Y', 'Y', ?, SYSDATE)",
                    username, year, targetName, actor);
            return true;
        } catch (Exception e) {
            System.out.println("[kpi-db] upsertPic error: " + e);
            return false;
        }
    }

    /** deletePic(): removes/deactivates a PIC assignment for a department/section and year. */
    public boolean deletePic(int year, String targetName, String username, String actor) {
        try {
            String act = actor == null ? "admin" : actor;
            int count = jdbc.update(
                    "UPDATE KPI_ACL_TARGET_T SET ACTIVE = 'N', UPDATED_BY = ?, UPDATED_DATE = SYSDATE "
                            + "WHERE KPI_YEAR = ? AND TARGET_NAME = ? AND USERNAME = ?",
                    act, year, targetName, username);
            return count > 0;
        } catch (Exception e) {
            System.out.println("[kpi-db] deletePic error: " + e);
            return false;
        }
    }

    // ── KPI_POSITION_ACL_T — position-based VIEW access (Stage 9) ────────────

    /** list_position_acls(): active position→target VIEW grants for a year,
     *  optionally filtered to one target. Reads are fail-OPEN ([ ] on DB error)
     *  like list_pics so the PIC/maintenance page keeps rendering. */
    public List<KpiPositionAcl> listPositionAcls(int year, String targetName) {
        try {
            String sql = "SELECT POSITION_ID, KPI_YEAR, TARGET_NAME, ACTIVE, UPDATED_BY, UPDATED_DATE "
                    + "FROM KPI_POSITION_ACL_T WHERE KPI_YEAR = ? AND ACTIVE = 'Y'";
            List<Object> args = new ArrayList<>();
            args.add(year);
            if (targetName != null) {
                sql += " AND TARGET_NAME = ?";
                args.add(targetName);
            }
            sql += " ORDER BY TARGET_NAME, POSITION_ID";
            return jdbc.query(sql, args.toArray(), (rs, i) -> {
                KpiPositionAcl a = new KpiPositionAcl();
                a.setPositionId(rs.getString("POSITION_ID"));
                a.setKpiYear(rs.getInt("KPI_YEAR"));
                a.setTargetName(rs.getString("TARGET_NAME"));
                a.setActive(rs.getString("ACTIVE"));
                a.setUpdatedBy(rs.getString("UPDATED_BY"));
                a.setUpdatedDate(iso(rs.getTimestamp("UPDATED_DATE")));
                return a;
            });
        } catch (Exception e) {
            System.out.println("[kpi-db] list_position_acls error: " + e);
            return new ArrayList<>();
        }
    }

    /** upsert_position_acl(): activate (or re-activate) one (position, year,
     *  target) VIEW grant. True upsert: UPDATE the existing PK row to
     *  ACTIVE='Y' when present, else INSERT. Note this deliberately differs
     *  from upsertPic (which deactivate-then-inserts — a PK-colliding pattern)
     *  so a re-assigned position can never create a duplicate PK row. */
    public boolean upsertPositionAcl(int year, String positionId, String targetName, String actor) {
        try {
            String act = actor == null ? "admin" : actor;
            int updated = jdbc.update(
                    "UPDATE KPI_POSITION_ACL_T SET ACTIVE = 'Y', UPDATED_BY = ?, UPDATED_DATE = SYSDATE "
                            + "WHERE POSITION_ID = ? AND KPI_YEAR = ? AND TARGET_NAME = ?",
                    act, positionId, year, targetName);
            if (updated == 0) {
                jdbc.update(
                        "INSERT INTO KPI_POSITION_ACL_T (POSITION_ID, KPI_YEAR, TARGET_NAME, ACTIVE, "
                                + "CREATED_BY, CREATED_DATE, UPDATED_BY, UPDATED_DATE) "
                                + "VALUES (?, ?, ?, 'Y', ?, SYSDATE, ?, SYSDATE)",
                        positionId, year, targetName, act, act);
            }
            return true;
        } catch (Exception e) {
            System.out.println("[kpi-db] upsert_position_acl error: " + e);
            return false;
        }
    }

    /** deactivate_position_acl(): soft-disable one (position, year, target) grant. */
    public boolean deactivatePositionAcl(int year, String positionId, String targetName, String actor) {
        try {
            String act = actor == null ? "admin" : actor;
            int count = jdbc.update(
                    "UPDATE KPI_POSITION_ACL_T SET ACTIVE = 'N', UPDATED_BY = ?, UPDATED_DATE = SYSDATE "
                            + "WHERE POSITION_ID = ? AND KPI_YEAR = ? AND TARGET_NAME = ?",
                    act, positionId, year, targetName);
            return count > 0;
        } catch (Exception e) {
            System.out.println("[kpi-db] deactivate_position_acl error: " + e);
            return false;
        }
    }

    /** position_can_view(): exact-match check; false (fail CLOSED) on DB error —
     *  a broken DB must deny documents, never leak them, mirroring acl_can. */
    public boolean positionCanView(int year, String positionId, String targetName) {
        try {
            List<Map<String, Object>> rows = jdbc.queryForList(
                    "SELECT POSITION_ID FROM KPI_POSITION_ACL_T "
                            + "WHERE POSITION_ID = ? AND KPI_YEAR = ? AND TARGET_NAME = ? AND ACTIVE = 'Y'",
                    positionId, year, targetName);
            return !rows.isEmpty();
        } catch (Exception e) {
            System.out.println("[kpi-db] position_can_view error: " + e);
            return false;
        }
    }

    /** position_targets(): the targets a position can VIEW for one year — the
     *  single query behind /docs filtering (avoid N per-target checks). [] on
     *  DB error (fail closed: gating must hide, never leak). */
    public List<String> positionTargets(int year, String positionId) {
        try {
            return jdbc.query(
                    "SELECT TARGET_NAME FROM KPI_POSITION_ACL_T "
                            + "WHERE POSITION_ID = ? AND KPI_YEAR = ? AND ACTIVE = 'Y'",
                    new Object[]{positionId, year},
                    (rs, i) -> rs.getString(1));
        } catch (Exception e) {
            System.out.println("[kpi-db] position_targets error: " + e);
            return new ArrayList<>();
        }
    }

    // ── KPI_AUDIT_LOG_T — write / read ───────────────────────────────────────

    /**
     * log_attempt(): write one audit row. When called inside a surrounding
     * transaction (upsert/soft_delete via TransactionTemplate) it joins that
     * transaction automatically (same DataSourceTransactionManager); otherwise
     * it commits on its own connection. NEVER throws — a broken audit write must
     * not fail the request it is recording.
     */
    public void logAttempt(Map<String, Object> p) {
        try {
            jdbc.update(
                    "INSERT INTO KPI_AUDIT_LOG_T ("
                            + "LOG_ID, LOG_DATE, ACTION, RESULT, DENY_REASON, AUTH_METHOD, "
                            + "ACTOR_USER, ACTOR_IP, KPI_YEAR, TARGET_NAME, PERIOD_INDEX, DOC_ID, "
                            + "DOC_NAME, DOC_SIZE, MESSAGE, USER_AGENT"
                            + ") VALUES ("
                            + "SEQ_KPI_AUDIT_LOG.NEXTVAL, SYSTIMESTAMP, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?"
                            + ")",
                    str(p.get("action")), str(p.get("result")), str(p.get("deny_reason")),
                    str(p.get("auth_method")), str(p.get("actor_user")), str(p.get("actor_ip")),
                    p.get("kpi_year"), str(p.get("target_name")), p.get("period_index"),
                    p.get("doc_id"), str(p.get("doc_name")), p.get("doc_size"),
                    truncate(str(p.get("message")), 500), truncate(str(p.get("user_agent")), 300));
        } catch (Exception e) {
            System.out.println("[kpi-db] PERINGATAN: gagal menulis audit log "
                    + "(action=" + p.get("action") + ", result=" + p.get("result")
                    + ", actor=" + p.get("actor_user") + "): " + e);
        }
    }

    private static String truncate(String s, int max) {
        if (s == null) {
            return null;
        }
        return s.length() > max ? s.substring(0, max) : s;
    }

    /** list_audit(): filtered audit rows, newest first, capped at auditListMax. */
    public List<KpiAuditRow> listAudit(Map<String, String> filters, int limit, int auditListMax) {
        try {
            int lim = limit <= 0 ? 200 : Math.max(1, Math.min(limit, auditListMax));
            StringBuilder sql = new StringBuilder("SELECT * FROM KPI_AUDIT_LOG_T");
            List<Object> args = new ArrayList<>();
            boolean hasWhere = false;
            if (filters.get("from_date") != null) {
                sql.append(" WHERE LOG_DATE >= TO_DATE(?, 'YYYY-MM-DD')");
                args.add(filters.get("from_date"));
                hasWhere = true;
            }
            if (filters.get("to_date") != null) {
                sql.append(hasWhere ? " AND" : " WHERE")
                        .append(" LOG_DATE < TO_DATE(?, 'YYYY-MM-DD') + 1");
                args.add(filters.get("to_date"));
                hasWhere = true;
            }
            if (filters.get("user") != null) {
                sql.append(hasWhere ? " AND" : " WHERE").append(" ACTOR_USER = ?");
                args.add(filters.get("user"));
                hasWhere = true;
            }
            if (filters.get("target") != null) {
                sql.append(hasWhere ? " AND" : " WHERE").append(" TARGET_NAME = ?");
                args.add(filters.get("target"));
                hasWhere = true;
            }
            if (filters.get("result") != null) {
                sql.append(hasWhere ? " AND" : " WHERE").append(" RESULT = ?");
                args.add(filters.get("result"));
            }
            sql.append(" ORDER BY LOG_DATE DESC FETCH FIRST ").append(lim).append(" ROWS ONLY");
            return jdbc.query(sql.toString(), args.toArray(), auditRowMapper);
        } catch (Exception e) {
            System.out.println("[kpi-db] list_audit error: " + e);
            return new ArrayList<>();
        }
    }

    private static final RowMapper<KpiAuditRow> auditRowMapper = (rs, i) -> {
        KpiAuditRow r = new KpiAuditRow();
        r.setLogId(rs.getLong("LOG_ID"));
        r.setLogDate(iso(rs.getTimestamp("LOG_DATE")));
        r.setAction(rs.getString("ACTION"));
        r.setResult(rs.getString("RESULT"));
        r.setDenyReason(rs.getString("DENY_REASON"));
        r.setAuthMethod(rs.getString("AUTH_METHOD"));
        r.setActorUser(rs.getString("ACTOR_USER"));
        r.setActorIp(rs.getString("ACTOR_IP"));
        // Oracle NUMBER columns surface as BigDecimal — convert via Number, keep
        // null when the value is NULL (deny rows have no doc_id/doc_size).
        Object o;
        if ((o = rs.getObject("KPI_YEAR")) instanceof Number) {
            r.setKpiYear(((Number) o).intValue());
        }
        r.setTargetName(rs.getString("TARGET_NAME"));
        if ((o = rs.getObject("PERIOD_INDEX")) instanceof Number) {
            r.setPeriodIndex(((Number) o).intValue());
        }
        if ((o = rs.getObject("DOC_ID")) instanceof Number) {
            r.setDocId(((Number) o).longValue());
        }
        r.setDocName(rs.getString("DOC_NAME"));
        if ((o = rs.getObject("DOC_SIZE")) instanceof Number) {
            r.setDocSize(((Number) o).longValue());
        }
        r.setMessage(rs.getString("MESSAGE"));
        r.setUserAgent(rs.getString("USER_AGENT"));
        return r;
    };

    // ── write paths (called inside TransactionTemplate — see KpiDocService) ──

    public long nextDocId() {
        return jdbc.queryForObject("SELECT SEQ_KPI_DOC.NEXTVAL FROM DUAL", Long.class);
    }

    /** The current row of a slot, for the FOR UPDATE select. */
    public Map<String, Object> slotForUpdate(int year, String target, int periodIndex) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT DOC_ID, KPI_YEAR, TARGET_NAME, PERIOD_INDEX, DOC_NAME, CONTENT_TYPE, "
                        + "DOC_SIZE, DOC_SHA256, APP_FILE_ID, DOC_FILE, "
                        + "SOURCE_PATH, STATUS, CREATED_BY, CREATED_DATE, UPDATED_BY, UPDATED_DATE "
                        + "FROM KPI_DOC_T "
                        + "WHERE KPI_YEAR = ? AND TARGET_NAME = ? AND PERIOD_INDEX = ? FOR UPDATE",
                year, target, periodIndex);
        if (rows.isEmpty()) {
            return null;
        }
        Map<String, Object> row = rows.get(0);
        normalize(row);
        return row;
    }

    public void insertHistory(Map<String, Object> old, String action) {
        byte[] oldFile = docBytes(old.get("DOC_FILE"));
        byte[] fb = oldFile;
        jdbc.update(con -> {
            java.sql.PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO KPI_DOC_HISTORY_T ("
                            + "HIST_ID, HIST_ACTION, DOC_ID, KPI_YEAR, TARGET_NAME, PERIOD_INDEX, "
                            + "PERIOD_LABEL, DOC_NAME, CONTENT_TYPE, DOC_SIZE, DOC_SHA256, DOC_FILE, "
                            + "SOURCE_PATH, STATUS, CREATED_BY, CREATED_DATE, UPDATED_BY, UPDATED_DATE"
                            + ") VALUES ("
                            + "SEQ_KPI_DOC_HISTORY.NEXTVAL, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, SYSTIMESTAMP"
                            + ")");
            int i = 1;
            ps.setString(i++, action);
            ps.setLong(i++, number(old.get("DOC_ID")).longValue());
            ps.setInt(i++, number(old.get("KPI_YEAR")).intValue());
            ps.setString(i++, (String) old.get("TARGET_NAME"));
            ps.setInt(i++, number(old.get("PERIOD_INDEX")).intValue());
            ps.setString(i++, (String) old.get("PERIOD_LABEL"));
            ps.setString(i++, (String) old.get("DOC_NAME"));
            ps.setString(i++, (String) old.get("CONTENT_TYPE"));
            ps.setLong(i++, number(old.get("DOC_SIZE")).longValue());
            ps.setString(i++, (String) old.get("DOC_SHA256"));
            if (fb != null) {
                ps.setBlob(i++, mkBlob(con, fb));
            } else {
                ps.setNull(i++, java.sql.Types.BLOB);
            }
            ps.setString(i++, (String) old.get("SOURCE_PATH"));
            ps.setString(i++, (String) old.get("STATUS"));
            ps.setString(i++, (String) old.get("CREATED_BY"));
            ps.setTimestamp(i++, (Timestamp) old.get("CREATED_DATE"));
            ps.setString(i++, (String) old.get("UPDATED_BY"));
            return ps;
        });
    }

    /** Stage 8: insert one platform APP_FILE row (the PDF bytes). Called inside
     *  the KpiDocService transaction so file + metadata commit atomically.
     *  file_id is a caller-supplied UUID (java.util.UUID); ref_id is the stable
     *  'KPI_DOC:<DOC_ID>' back-reference. DOC_FILE is never written by the app. */
    public void insertAppFile(String fileId, String refId, String fileName, String contentType,
                              byte[] data, long size) {
        jdbc.update(con -> {
            java.sql.PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO APP_FILE (FILE_ID, REF_ID, FILE_NAME, FILE_TYPE, FILE_DATA, FILE_SIZE) "
                            + "VALUES (?, ?, ?, ?, ?, ?)");
            int i = 1;
            ps.setString(i++, fileId);
            ps.setString(i++, refId);
            ps.setString(i++, fileName);
            ps.setString(i++, contentType);
            ps.setBlob(i++, mkBlob(con, data));
            ps.setLong(i, size);
            return ps;
        });
    }

    /** Stage 8: remove the platform APP_FILE row that a superseded/soft-deleted
     *  doc no longer references. The caller has already archived the bytes into
     *  KPI_DOC_HISTORY_T and cleared KPI_DOC_T.APP_FILE_ID, so the FK never
     *  blocks this delete. Throws on error (the wrapping transaction rolls back). */
    public void deleteAppFile(String appFileId) {
        if (appFileId == null) {
            return;
        }
        jdbc.update("DELETE FROM APP_FILE WHERE FILE_ID = ?", appFileId);
    }

    public void updateDoc(long docId, String periodLabel, String docName, String contentType,
                          long size, String sha256, String appFileId, String actor) {
        jdbc.update(con -> {
            java.sql.PreparedStatement ps = con.prepareStatement(
                    "UPDATE KPI_DOC_T SET PERIOD_LABEL = ?, DOC_NAME = ?, CONTENT_TYPE = ?, "
                            + "DOC_SIZE = ?, DOC_SHA256 = ?, APP_FILE_ID = ?, DOC_FILE = NULL, "
                            + "SOURCE_PATH = NULL, STATUS = 'A', UPDATED_BY = ?, "
                            + "UPDATED_DATE = SYSTIMESTAMP WHERE DOC_ID = ?");
            int i = 1;
            ps.setString(i++, periodLabel);
            ps.setString(i++, docName);
            ps.setString(i++, contentType);
            ps.setLong(i++, size);
            ps.setString(i++, sha256);
            ps.setString(i++, appFileId);
            ps.setString(i++, actor);
            ps.setLong(i, docId);
            return ps;
        });
    }

    public void insertDoc(long docId, int year, String target, int periodIndex, String periodLabel,
                          String docName, String contentType, long size, String sha256,
                          String appFileId, String actor) {
        jdbc.update(con -> {
            java.sql.PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO KPI_DOC_T ("
                            + "DOC_ID, KPI_YEAR, TARGET_NAME, PERIOD_INDEX, PERIOD_LABEL, DOC_NAME, "
                            + "CONTENT_TYPE, DOC_SIZE, DOC_SHA256, APP_FILE_ID, DOC_FILE, SOURCE_PATH, STATUS, "
                            + "CREATED_BY, CREATED_DATE, UPDATED_BY, UPDATED_DATE"
                            + ") VALUES ("
                            + "?, ?, ?, ?, ?, ?, ?, ?, ?, ?, NULL, NULL, 'A', ?, SYSTIMESTAMP, ?, SYSTIMESTAMP"
                            + ")");
            int i = 1;
            ps.setLong(i++, docId);
            ps.setInt(i++, year);
            ps.setString(i++, target);
            ps.setInt(i++, periodIndex);
            ps.setString(i++, periodLabel);
            ps.setString(i++, docName);
            ps.setString(i++, contentType);
            ps.setLong(i++, size);
            ps.setString(i++, sha256);
            ps.setString(i++, appFileId);
            ps.setString(i++, actor);
            ps.setString(i, actor);
            return ps;
        });
    }

    public Map<String, Object> docForDelete(long docId) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT DOC_ID, KPI_YEAR, TARGET_NAME, PERIOD_INDEX, PERIOD_LABEL, DOC_NAME, CONTENT_TYPE, "
                        + "DOC_SIZE, DOC_SHA256, APP_FILE_ID, DOC_FILE, SOURCE_PATH, STATUS, CREATED_BY, "
                        + "CREATED_DATE, UPDATED_BY, UPDATED_DATE "
                        + "FROM KPI_DOC_T WHERE DOC_ID = ? FOR UPDATE",
                docId);
        if (rows.isEmpty()) {
            return null;
        }
        Map<String, Object> row = rows.get(0);
        normalize(row);
        return row;
    }

    public void softDeleteRow(long docId, String actor) {
        jdbc.update("UPDATE KPI_DOC_T SET STATUS = 'D', DOC_FILE = NULL, APP_FILE_ID = NULL, "
                        + "UPDATED_BY = ?, UPDATED_DATE = SYSTIMESTAMP WHERE DOC_ID = ?",
                actor, docId);
    }

    /** healthcheck(): cheap SELECT 1 FROM DUAL; (ok, message). */
    public String[] healthcheck() {
        try {
            jdbc.queryForObject("SELECT 1 FROM DUAL", Integer.class);
            return new String[]{"true", "OK"};
        } catch (Exception e) {
            return new String[]{"false", String.valueOf(e)};
        }
    }

    /** Small value holder for get_doc_blob(). */
    public static final class KpiBlob {
        public final byte[] content;
        public final String docName;
        public final String contentType;

        public KpiBlob(byte[] content, String docName, String contentType) {
            this.content = content;
            this.docName = docName;
            this.contentType = contentType;
        }
    }
}
