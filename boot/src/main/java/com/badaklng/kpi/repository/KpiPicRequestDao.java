package com.badaklng.kpi.repository;

import com.badaklng.kpi.model.KpiPicRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * KPI_PIC_REQUEST_T / KPI_PIC_REQUEST_D_T.
 *
 * <p>Memakai JdbcTemplate, bukan JPA, mengikuti {@link KpiDao} — seluruh tabel
 * KPI_* di schema ini dikelola SQL tangan dan {@code ddl-auto=none}.
 *
 * <p>Berbeda dari KpiDao yang sengaja fail-open (grid tidak boleh 500 hanya
 * karena satu query gagal), di sini kegagalan DILEMPARKAN: pengajuan hak akses
 * yang diam-diam gagal jauh lebih berbahaya daripada halaman error.
 */
@Repository
public class KpiPicRequestDao {

    private final JdbcTemplate jdbc;

    public KpiPicRequestDao(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // ── tulis ────────────────────────────────────────────────────────────────

    /** Menyimpan satu pengajuan baru berstatus PENDING; mengembalikan REQ_ID. */
    public long insert(String username, Collection<String> targets, String actor) {
        long reqId = jdbc.queryForObject("SELECT SEQ_KPI_PIC_REQ.NEXTVAL FROM dual", Long.class);
        jdbc.update("INSERT INTO KPI_PIC_REQUEST_T "
                        + "(REQ_ID, USERNAME, STATUS, NOTIFIED, CREATED_BY, CREATED_DATE) "
                        + "VALUES (?, ?, 'PENDING', 'N', ?, SYSDATE)",
                reqId, username, actor);
        for (String t : targets) {
            jdbc.update("INSERT INTO KPI_PIC_REQUEST_D_T (REQ_ID, TARGET_NAME, SELECTED) "
                    + "VALUES (?, ?, 'Y')", reqId, t);
        }
        return reqId;
    }

    /** Menyetel ulang centang admin sebelum approve. */
    public void setSelected(long reqId, Collection<String> selected) {
        jdbc.update("UPDATE KPI_PIC_REQUEST_D_T SET SELECTED = 'N' WHERE REQ_ID = ?", reqId);
        for (String t : selected) {
            jdbc.update("UPDATE KPI_PIC_REQUEST_D_T SET SELECTED = 'Y' "
                    + "WHERE REQ_ID = ? AND TARGET_NAME = ?", reqId, t);
        }
    }

    public void updateStatus(long reqId, String status, String rejectReason, String actor) {
        jdbc.update("UPDATE KPI_PIC_REQUEST_T "
                        + "SET STATUS = ?, REJECT_REASON = ?, NOTIFIED = 'N', "
                        + "    UPDATED_BY = ?, UPDATED_DATE = SYSDATE "
                        + "WHERE REQ_ID = ?",
                status, rejectReason, actor, reqId);
    }

    /** Menandai pop-up penolakan sudah dilihat user, agar tidak muncul lagi. */
    public void markNotified(long reqId) {
        jdbc.update("UPDATE KPI_PIC_REQUEST_T SET NOTIFIED = 'Y' WHERE REQ_ID = ?", reqId);
    }

    // ── baca ─────────────────────────────────────────────────────────────────

    public KpiPicRequest findById(long reqId) {
        List<KpiPicRequest> rows = query(" WHERE r.REQ_ID = ?", new Object[]{reqId});
        return rows.isEmpty() ? null : rows.get(0);
    }

    /** Pengajuan PENDING milik user, null bila tidak ada. */
    public KpiPicRequest findPending(String username) {
        List<KpiPicRequest> rows = query(
                " WHERE r.USERNAME = ? AND r.STATUS = 'PENDING' ORDER BY r.REQ_ID DESC",
                new Object[]{username});
        return rows.isEmpty() ? null : rows.get(0);
    }

    /**
     * Penolakan terakhir yang belum dilihat user. Inilah pemicu pop-up
     * pemberitahuan setelah login.
     */
    public KpiPicRequest findUnseenRejection(String username) {
        List<KpiPicRequest> rows = query(
                " WHERE r.USERNAME = ? AND r.STATUS = 'REJECTED' AND r.NOTIFIED = 'N' "
                        + "ORDER BY r.REQ_ID DESC",
                new Object[]{username});
        return rows.isEmpty() ? null : rows.get(0);
    }

    /** Daftar untuk halaman admin. status null = semua. */
    public List<KpiPicRequest> list(String status) {
        if (status == null || status.isEmpty()) {
            return query(" ORDER BY CASE WHEN r.STATUS = 'PENDING' THEN 0 ELSE 1 END, r.REQ_ID DESC",
                    new Object[]{});
        }
        return query(" WHERE r.STATUS = ? ORDER BY r.REQ_ID DESC", new Object[]{status});
    }

    // ── internal ─────────────────────────────────────────────────────────────

    /**
     * Satu query header + satu query detail, bukan N+1. full_name di-LEFT JOIN
     * dari app_user karena pengaju bisa saja belum pernah dibuatkan barisnya
     * (mis. baris warisan) — kolomnya boleh null, tampilan jatuh ke username.
     */
    private List<KpiPicRequest> query(String whereOrder, Object[] args) {
        final Map<Long, KpiPicRequest> byId = new LinkedHashMap<Long, KpiPicRequest>();
        jdbc.query("SELECT r.REQ_ID, r.USERNAME, r.STATUS, r.REJECT_REASON, r.NOTIFIED, "
                        + "       r.CREATED_BY, r.CREATED_DATE, r.UPDATED_BY, r.UPDATED_DATE, "
                        + "       u.FULL_NAME "
                        + "FROM KPI_PIC_REQUEST_T r "
                        + "LEFT JOIN APP_USER u ON u.USERNAME = r.USERNAME"
                        + whereOrder,
                args,
                rs -> {
                    KpiPicRequest r = new KpiPicRequest();
                    r.setReqId(rs.getLong("REQ_ID"));
                    r.setUsername(rs.getString("USERNAME"));
                    r.setStatus(rs.getString("STATUS"));
                    r.setRejectReason(rs.getString("REJECT_REASON"));
                    r.setNotified(rs.getString("NOTIFIED"));
                    r.setCreatedBy(rs.getString("CREATED_BY"));
                    r.setCreatedDate(rs.getTimestamp("CREATED_DATE"));
                    r.setUpdatedBy(rs.getString("UPDATED_BY"));
                    r.setUpdatedDate(rs.getTimestamp("UPDATED_DATE"));
                    r.setFullName(rs.getString("FULL_NAME"));
                    byId.put(r.getReqId(), r);
                });

        if (byId.isEmpty()) {
            return new ArrayList<KpiPicRequest>();
        }
        loadLines(byId);
        return new ArrayList<KpiPicRequest>(byId.values());
    }

    /**
     * Detail di-join ke KPI_TARGET_T hanya untuk label (level / division /
     * parent). DISTINCT karena target yang sama ada di setiap tahun, sedangkan
     * pengajuan bersifat lintas tahun. MAX() memilih satu label yang mewakili —
     * hierarki sebuah section praktis tidak berubah antar tahun, dan kalaupun
     * berubah ini hanya memengaruhi teks yang ditampilkan, bukan hak akses.
     */
    private void loadLines(final Map<Long, KpiPicRequest> byId) {
        StringBuilder in = new StringBuilder();
        List<Object> args = new ArrayList<Object>();
        for (Long id : byId.keySet()) {
            in.append(in.length() == 0 ? "?" : ",?");
            args.add(id);
        }
        jdbc.query("SELECT d.REQ_ID, d.TARGET_NAME, d.SELECTED, "
                        + "       MAX(t.ROW_LEVEL) AS ROW_LEVEL, MAX(t.DIVISION) AS DIVISION, "
                        + "       MAX(t.PARENT_TARGET) AS PARENT_TARGET "
                        + "FROM KPI_PIC_REQUEST_D_T d "
                        + "LEFT JOIN KPI_TARGET_T t ON t.TARGET_NAME = d.TARGET_NAME "
                        + "WHERE d.REQ_ID IN (" + in + ") "
                        + "GROUP BY d.REQ_ID, d.TARGET_NAME, d.SELECTED "
                        + "ORDER BY d.REQ_ID, MAX(t.DIVISION), d.TARGET_NAME",
                args.toArray(),
                rs -> {
                    KpiPicRequest.Line line = new KpiPicRequest.Line();
                    line.setTargetName(rs.getString("TARGET_NAME"));
                    line.setSelected("Y".equals(rs.getString("SELECTED")));
                    line.setRowLevel(rs.getString("ROW_LEVEL"));
                    line.setDivision(rs.getString("DIVISION"));
                    line.setParentTarget(rs.getString("PARENT_TARGET"));
                    KpiPicRequest req = byId.get(rs.getLong("REQ_ID"));
                    if (req != null) {
                        req.getLines().add(line);
                    }
                });
    }
}
