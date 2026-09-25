package com.badaklng.kpi.repository;

import com.badaklng.kpi.model.KpiCapaian;
import com.badaklng.kpi.model.KpiDoc;
import com.badaklng.kpi.model.KpiTarget;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.Blob;
import java.sql.Date;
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

    private static final Logger log = LoggerFactory.getLogger(KpiDao.class);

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

    private static Timestamp toTimestamp(Object o) {
        if (o instanceof Timestamp) {
            return (Timestamp) o;
        }
        if (o instanceof java.util.Date) {
            return new Timestamp(((java.util.Date) o).getTime());
        }
        return null;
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
            log.warn("[kpi-db] list_docs error", e);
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
            log.warn("[kpi-db] get_doc_meta error", e);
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
            log.warn("[kpi-db] get_doc_blob error", e);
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
            log.warn("[kpi-db] get_app_file_bytes error", e);
            return null;
        }
    }

    /**
     * Tahun yang punya data, terbaru dulu. Sumbernya KPI_TARGET_T dan BUKAN
     * KPI_YEAR_T: tabel tahun itu ada di produksi tapi tidak dibaca kode mana
     * pun, jadi tidak dijamin sinkron dengan tahun yang benar-benar bertarget.
     * [] on error -- pemanggil jatuh ke kpi.year.
     */
    public List<Integer> listYears() {
        try {
            return jdbc.query(
                    "SELECT DISTINCT KPI_YEAR FROM KPI_TARGET_T WHERE ACTIVE = 'Y' ORDER BY KPI_YEAR DESC",
                    (rs, i) -> rs.getInt(1));
        } catch (Exception e) {
            log.warn("[kpi-db] list_years error", e);
            return new ArrayList<>();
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
            log.warn("[kpi-db] list_targets error", e);
            return new ArrayList<>();
        }
    }

    // ── KPI_ACL — read ───────────────────────────────────────────────────────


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
            log.warn("[kpi-db] acl_can error", e);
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
            log.warn("[kpi-db] acl_targets error", e);
            return new ArrayList<>();
        }
    }



    // ── KPI_CAPAIAN ──────────────────────────────────────────────────────────

    /**
     * list_capaian(): satu baris KPI_CAPAIAN_T per unit kerja untuk satu
     * tahun. Fail-open ([] kosong) mengikuti gaya listTargets/aclTargets di
     * atas -- tab Capaian di landing page publik tidak boleh 500 hanya karena
     * satu query gagal.
     */
    public List<KpiCapaian> listCapaian(int year) {
        try {
            return jdbc.query("SELECT KPI_YEAR, TARGET_NAME, CAPAIAN_TW1, CAPAIAN_TW2, CAPAIAN_TW3, CAPAIAN_TW4, "
                            + "DIALOG_TW1_DATE, DIALOG_TW2_DATE, DIALOG_TW3_DATE, DIALOG_TW4_DATE, "
                            + "CREATED_BY, CREATED_DATE, UPDATED_BY, UPDATED_DATE "
                            + "FROM KPI_CAPAIAN_T WHERE KPI_YEAR = ?",
                    new Object[]{year},
                    (rs, i) -> {
                        KpiCapaian c = new KpiCapaian();
                        c.setKpiYear(rs.getInt("KPI_YEAR"));
                        c.setTargetName(rs.getString("TARGET_NAME"));
                        c.setCapaianTw1(rs.getBigDecimal("CAPAIAN_TW1"));
                        c.setCapaianTw2(rs.getBigDecimal("CAPAIAN_TW2"));
                        c.setCapaianTw3(rs.getBigDecimal("CAPAIAN_TW3"));
                        c.setCapaianTw4(rs.getBigDecimal("CAPAIAN_TW4"));
                        c.setDialogTw1Date(dateOnly(rs.getDate("DIALOG_TW1_DATE")));
                        c.setDialogTw2Date(dateOnly(rs.getDate("DIALOG_TW2_DATE")));
                        c.setDialogTw3Date(dateOnly(rs.getDate("DIALOG_TW3_DATE")));
                        c.setDialogTw4Date(dateOnly(rs.getDate("DIALOG_TW4_DATE")));
                        c.setCreatedBy(rs.getString("CREATED_BY"));
                        c.setCreatedDate(iso(rs.getTimestamp("CREATED_DATE")));
                        c.setUpdatedBy(rs.getString("UPDATED_BY"));
                        c.setUpdatedDate(iso(rs.getTimestamp("UPDATED_DATE")));
                        return c;
                    });
        } catch (Exception e) {
            log.warn("[kpi-db] list_capaian error", e);
            return new ArrayList<>();
        }
    }

    /**
     * upsert_capaian(): UPDATE dulu, INSERT bila belum ada baris -- pola sama
     * dengan KpiPicRequestService.grantAllYears, tanpa transaksi/history:
     * Capaian tidak menyimpan blob atau versi lama, jadi tidak butuh mesin
     * transaksi KpiDocService. c.updatedBy/createdBy sudah diisi pemanggil
     * (KpiCapaianService) sebelum masuk sini. Melempar exception ke pemanggil
     * bila gagal -- kegagalan simpan harus terlihat oleh user, bukan diam-diam
     * hilang.
     */
    public void upsertCapaian(KpiCapaian c) {
        int updated = jdbc.update(
                "UPDATE KPI_CAPAIAN_T SET CAPAIAN_TW1 = ?, CAPAIAN_TW2 = ?, CAPAIAN_TW3 = ?, CAPAIAN_TW4 = ?, "
                        + "DIALOG_TW1_DATE = ?, DIALOG_TW2_DATE = ?, DIALOG_TW3_DATE = ?, DIALOG_TW4_DATE = ?, "
                        + "UPDATED_BY = ?, UPDATED_DATE = SYSDATE "
                        + "WHERE KPI_YEAR = ? AND TARGET_NAME = ?",
                c.getCapaianTw1(), c.getCapaianTw2(), c.getCapaianTw3(), c.getCapaianTw4(),
                toSqlDate(c.getDialogTw1Date()), toSqlDate(c.getDialogTw2Date()),
                toSqlDate(c.getDialogTw3Date()), toSqlDate(c.getDialogTw4Date()),
                c.getUpdatedBy(), c.getKpiYear(), c.getTargetName());
        if (updated == 0) {
            jdbc.update(
                    "INSERT INTO KPI_CAPAIAN_T (KPI_YEAR, TARGET_NAME, "
                            + "CAPAIAN_TW1, CAPAIAN_TW2, CAPAIAN_TW3, CAPAIAN_TW4, "
                            + "DIALOG_TW1_DATE, DIALOG_TW2_DATE, DIALOG_TW3_DATE, DIALOG_TW4_DATE, "
                            + "CREATED_BY, CREATED_DATE, UPDATED_BY, UPDATED_DATE) "
                            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, SYSDATE, ?, SYSDATE)",
                    c.getKpiYear(), c.getTargetName(),
                    c.getCapaianTw1(), c.getCapaianTw2(), c.getCapaianTw3(), c.getCapaianTw4(),
                    toSqlDate(c.getDialogTw1Date()), toSqlDate(c.getDialogTw2Date()),
                    toSqlDate(c.getDialogTw3Date()), toSqlDate(c.getDialogTw4Date()),
                    c.getUpdatedBy(), c.getUpdatedBy());
        }
    }

    /** DATE (bukan TIMESTAMP) kolom Capaian -- java.sql.Date.toString() sudah yyyy-MM-dd. */
    private static String dateOnly(Date d) {
        return d == null ? null : d.toString();
    }

    private static Date toSqlDate(String isoDate) {
        return isoDate == null || isoDate.isEmpty() ? null : Date.valueOf(isoDate);
    }

    /**
     * Roster PIC aktif untuk satu tahun: satu baris per (username, target).
     * Dipakai halaman admin PIC Management untuk menampilkan siapa
     * bertanggung jawab atas department/section apa. [] on error (fail-open —
     * baca, bukan cek akses), konsisten dengan list_targets/list_docs di atas.
     */
    public List<Map<String, Object>> aclRoster(int year) {
        try {
            return jdbc.queryForList(
                    "SELECT u.USERNAME, u.DISPLAY_NAME, a.TARGET_NAME, t.ROW_LEVEL, t.DIVISION "
                            + "FROM KPI_ACL_USER_T u "
                            + "JOIN KPI_ACL_TARGET_T a ON a.USERNAME = u.USERNAME "
                            + "     AND a.KPI_YEAR = ? AND a.ACTIVE = 'Y' "
                            + "LEFT JOIN KPI_TARGET_T t ON t.KPI_YEAR = a.KPI_YEAR AND t.TARGET_NAME = a.TARGET_NAME "
                            + "WHERE u.ACTIVE = 'Y' "
                            + "ORDER BY u.DISPLAY_NAME, u.USERNAME, a.TARGET_NAME",
                    year);
        } catch (Exception e) {
            log.warn("[kpi-db] acl_roster error", e);
            return new ArrayList<>();
        }
    }

    /** ensureAclUser(): ensures a user exists in KPI_ACL_USER_T (synced from app_user / LDAP). */
    public void ensureAclUser(String username, String displayName, String authMode) {
        if (username == null || username.trim().isEmpty()) return;
        String u = username.trim();
        String disp = (displayName != null && !displayName.trim().isEmpty()) ? displayName.trim() : u;
        String mode = (authMode != null && !authMode.trim().isEmpty()) ? authMode.trim() : "LDAP";
        // Penjaganya HARUS menanyakan KPI_ACL_USER_T langsung, bukan lewat
        // aclGetUser(): fungsi itu jatuh ke app_user bila baris ACL tidak ada,
        // sehingga untuk setiap user yang bisa login ia mengembalikan non-null
        // dan insert di bawah tidak pernah jalan. Akibatnya KPI_ACL_TARGET_T
        // gagal dengan ORA-02291 (KPI_ACL_TGT_FK_USER) satu statement kemudian.
        // Ditulis sebagai satu INSERT bersyarat supaya aman dipanggil berulang.
        jdbc.update(
                "INSERT INTO KPI_ACL_USER_T "
                        + "(USERNAME, DISPLAY_NAME, AUTH_MODE, IS_ADMIN, ACTIVE, CREATED_BY, CREATED_DATE) "
                        + "SELECT ?, ?, ?, 'N', 'Y', 'SYSTEM', SYSDATE FROM dual "
                        + "WHERE NOT EXISTS (SELECT 1 FROM KPI_ACL_USER_T WHERE USERNAME = ?)",
                u, disp, mode, u);
        // Sengaja TIDAK menelan exception: baris ini adalah parent key dari
        // KPI_ACL_TARGET_T. Gagal diam-diam di sini akan muncul sebagai
        // pelanggaran FK yang membingungkan, bukan sebagai penyebabnya.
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
            log.error("[kpi-db] PERINGATAN: gagal menulis audit log "
                    + "(action=" + p.get("action") + ", result=" + p.get("result")
                    + ", actor=" + p.get("actor_user") + ")", e);
        }
    }

    private static String truncate(String s, int max) {
        if (s == null) {
            return null;
        }
        return s.length() > max ? s.substring(0, max) : s;
    }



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
                ps.setBinaryStream(i++, new java.io.ByteArrayInputStream(fb), fb.length);
            } else {
                ps.setNull(i++, java.sql.Types.BLOB);
            }
            ps.setString(i++, (String) old.get("SOURCE_PATH"));
            ps.setString(i++, (String) old.get("STATUS"));
            ps.setString(i++, (String) old.get("CREATED_BY"));
            ps.setTimestamp(i++, toTimestamp(old.get("CREATED_DATE")));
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
                    "INSERT INTO APP_FILE (FILE_ID, REF_ID, FILE_NAME, FILE_TYPE, FILE_DATA, FILE_SIZE, CREATED_BY, CREATED_DATE) "
                            + "VALUES (?, ?, ?, ?, ?, ?, 'SYSTEM', SYSTIMESTAMP)");
            int i = 1;
            ps.setString(i++, fileId);
            ps.setString(i++, refId);
            ps.setString(i++, fileName);
            ps.setString(i++, contentType);
            if (data != null) {
                ps.setBinaryStream(i++, new java.io.ByteArrayInputStream(data), data.length);
            } else {
                ps.setNull(i++, java.sql.Types.BLOB);
            }
            ps.setLong(i++, size);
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
