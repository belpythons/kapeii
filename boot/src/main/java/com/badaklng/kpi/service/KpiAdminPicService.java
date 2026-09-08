package com.badaklng.kpi.service;

import com.badaklng.kpi.model.KpiPicRosterEntry;
import com.badaklng.kpi.model.KpiPicSearchResult;
import com.badaklng.kpi.repository.KpiDao;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Modul admin "PIC Management" — setara {@code pic.html} portal 8117 persis,
 * termasuk sumber pencarian orangnya: admin mencari langsung ke view HR
 * {@code APP_PERSON} (bukan LDAP — 8117 sendiri tidak pernah memakai LDAP
 * untuk fitur ini, responsnya berlabel {@code source:"hr"}), lalu langsung
 * menambah atau mencabut department/section yang jadi tanggung jawabnya —
 * berbeda dari {@link KpiPicRequestService} yang melalui alur
 * pengajuan-persetujuan, di sini admin menulis ke KPI_ACL_TARGET_T langsung.
 *
 * <p>Sama seperti alur approval PIC request: hak berlaku untuk SEMUA tahun
 * yang punya baris target itu, bukan hanya tahun berjalan.
 */
@Service
public class KpiAdminPicService {

    private static final Logger log = LoggerFactory.getLogger(KpiAdminPicService.class);

    private final KpiDao dao;
    private final JdbcTemplate jdbc;

    public KpiAdminPicService(KpiDao dao, JdbcTemplate jdbc) {
        this.dao = dao;
        this.jdbc = jdbc;
    }

    /** Roster PIC aktif tahun terbaru, dikelompokkan per username. */
    public List<KpiPicRosterEntry> roster() {
        List<Integer> years = dao.listYears();
        if (years.isEmpty()) {
            return new ArrayList<>();
        }
        Map<String, KpiPicRosterEntry> byUser = new LinkedHashMap<>();
        for (Map<String, Object> row : dao.aclRoster(years.get(0))) {
            String username = (String) row.get("USERNAME");
            KpiPicRosterEntry entry = byUser.get(username);
            if (entry == null) {
                entry = new KpiPicRosterEntry(username, (String) row.get("DISPLAY_NAME"));
                byUser.put(username, entry);
            }
            entry.getAssignments().add(new KpiPicRosterEntry.Assignment(
                    (String) row.get("TARGET_NAME"), (String) row.get("ROW_LEVEL"), (String) row.get("DIVISION")));
        }
        return new ArrayList<>(byUser.values());
    }

    /**
     * Menambah penanggungan. Dipanggil admin langsung — bukan approve
     * pengajuan — jadi target divalidasi terhadap taxonomy tahun terbaru
     * sebelum ditulis, sama seperti validasi di {@code KpiPicRequestService#submit}.
     */
    @Transactional
    public void assign(String username, String fullName, Collection<String> targets, String admin) {
        if (username == null || username.trim().isEmpty()) {
            throw new IllegalArgumentException("Badge PIC wajib diisi.");
        }
        if (targets == null || targets.isEmpty()) {
            throw new IllegalArgumentException("Pilih minimal satu department atau section.");
        }
        String user = username.trim();
        dao.ensureAclUser(user, fullName, "LDAP");
        for (String target : targets) {
            grantAllYears(user, target.trim(), admin);
        }
    }

    /** 1 digit bisa cocok puluhan/ratusan karyawan; dibatasi di level SQL
     * (bukan dipotong sesudah balik) supaya tidak menarik seluruh tabel. */
    private static final int MAX_RESULTS = 20;

    /**
     * Cari orang langsung ke {@code APP_PERSON} (view HR
     * {@code ellora.tbl_person} yang ikut termigrasi ke ELLDEV) — sumber
     * yang sama dipakai portal 8117 (respons {@code source:"hr"} di sana).
     *
     * <p>Query angka murni (ketik awalan badge, mis. "1"/"2"/"3") dicocokkan
     * sebagai PREFIX pada {@code EMPL_ID} — "badge BERAWALAN itu". Query
     * berisi huruf dicocokkan CONTAINS pada nama maupun badge.
     */
    public List<KpiPicSearchResult> search(String query) {
        List<KpiPicSearchResult> out = new ArrayList<>();
        if (query == null || query.trim().isEmpty()) {
            return out;
        }
        String q = query.trim();
        boolean numeric = q.chars().allMatch(Character::isDigit);

        // IS_ACTIVE di APP_PERSON bertipe NUMBER (1=aktif, 0=nonaktif), BUKAN
        // 'Y'/'N' -- dibandingkan sebagai string kena ORA-01722 (Oracle
        // mencoba mengubah literal 'Y' jadi angka). EMPL_ID sendiri VARCHAR2,
        // tidak perlu TO_CHAR.
        List<Map<String, Object>> rows;
        try {
            if (numeric) {
                rows = jdbc.queryForList(
                        "SELECT * FROM (SELECT EMPL_ID, EMPL_NAME, DEPT, SECTION, POS_TITLE FROM APP_PERSON "
                                + " WHERE IS_ACTIVE = 1 AND EMPL_ID LIKE ? ORDER BY EMPL_NAME) "
                                + "WHERE ROWNUM <= " + MAX_RESULTS,
                        q + "%");
            } else {
                String contains = "%" + q.toUpperCase() + "%";
                rows = jdbc.queryForList(
                        "SELECT * FROM (SELECT EMPL_ID, EMPL_NAME, DEPT, SECTION, POS_TITLE FROM APP_PERSON "
                                + " WHERE IS_ACTIVE = 1 AND (UPPER(EMPL_NAME) LIKE ? OR UPPER(EMPL_ID) LIKE ?) "
                                + " ORDER BY EMPL_NAME) WHERE ROWNUM <= " + MAX_RESULTS,
                        contains, contains);
            }
        } catch (Exception e) {
            // Fail-soft: APP_PERSON mungkin belum ada di sebagian lingkungan
            // (mis. sebelum SyncElldev/SyncElprd dijalankan) -- pencarian
            // kosong lebih baik daripada 500 error di seluruh halaman.
            log.warn("[kpi-pic] pencarian APP_PERSON gagal untuk query '{}': {}", query, e.toString());
            return out;
        }

        for (Map<String, Object> row : rows) {
            String badge = (String) row.get("EMPL_ID");
            String name = (String) row.get("EMPL_NAME");
            KpiPicSearchResult p = new KpiPicSearchResult(badge, name == null ? badge : name);
            String dept = (String) row.get("DEPT");
            String section = (String) row.get("SECTION");
            p.setDepartment(section == null || section.trim().isEmpty() ? dept : dept + " / " + section);
            p.setPosition((String) row.get("POS_TITLE"));
            try {
                Integer count = jdbc.queryForObject(
                        "SELECT COUNT(*) FROM KPI_ACL_TARGET_T WHERE USERNAME = ? AND ACTIVE = 'Y'",
                        Integer.class, badge);
                p.setHasKpiAccess(count != null && count > 0);
            } catch (Exception e) {
                log.warn("[kpi-pic] cek has_kpi_access gagal untuk badge '{}': {}", badge, e.toString());
            }
            out.add(p);
        }
        return out;
    }

    /** Mencabut satu penanggungan dari semua tahun (soft-deactivate, bukan DELETE). */
    @Transactional
    public void revoke(String username, String target, String admin) {
        jdbc.update("UPDATE KPI_ACL_TARGET_T SET ACTIVE = 'N', UPDATED_BY = ?, UPDATED_DATE = SYSDATE "
                        + "WHERE USERNAME = ? AND TARGET_NAME = ?",
                admin, username, target);
    }

    /**
     * Mencabut beberapa penanggungan sekaligus (bisa lintas PIC berbeda),
     * satu transaksi untuk semuanya — supaya kalau salah satu pasangan gagal,
     * tidak ada yang tercabut sebagian. {@code usernames}/{@code targets}
     * sejajar indeks, sama seperti checkbox {@code targets} pada form assign.
     */
    @Transactional
    public void revokeMany(List<String> usernames, List<String> targets, String admin) {
        if (usernames == null || targets == null || usernames.size() != targets.size() || usernames.isEmpty()) {
            throw new IllegalArgumentException("Pilih minimal satu penanggungan untuk dicabut.");
        }
        for (int i = 0; i < usernames.size(); i++) {
            revoke(usernames.get(i), targets.get(i), admin);
        }
    }

    /**
     * UPDATE dulu, baru INSERT yang belum ada — identik dengan
     * {@code KpiPicRequestService.grantAllYears}: aman dipanggil berulang,
     * termasuk saat seseorang di-PIC-kan ulang setelah dicabut.
     */
    private void grantAllYears(String username, String target, String admin) {
        jdbc.update("UPDATE KPI_ACL_TARGET_T "
                        + "SET CAN_UPLOAD = 'Y', CAN_DELETE = 'Y', ACTIVE = 'Y', "
                        + "    UPDATED_BY = ?, UPDATED_DATE = SYSDATE "
                        + "WHERE USERNAME = ? AND TARGET_NAME = ?",
                admin, username, target);

        jdbc.update("INSERT INTO KPI_ACL_TARGET_T "
                        + "(USERNAME, KPI_YEAR, TARGET_NAME, CAN_UPLOAD, CAN_DELETE, ACTIVE, "
                        + " CREATED_BY, CREATED_DATE) "
                        + "SELECT ?, t.KPI_YEAR, t.TARGET_NAME, 'Y', 'Y', 'Y', ?, SYSDATE "
                        + "FROM KPI_TARGET_T t "
                        + "WHERE t.TARGET_NAME = ? AND t.ACTIVE = 'Y' "
                        + "  AND NOT EXISTS (SELECT 1 FROM KPI_ACL_TARGET_T a "
                        + "                   WHERE a.USERNAME = ? AND a.KPI_YEAR = t.KPI_YEAR "
                        + "                     AND a.TARGET_NAME = t.TARGET_NAME)",
                username, admin, target, username);
    }
}
