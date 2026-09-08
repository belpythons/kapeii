package com.badaklng.kpi.service;

import com.badaklng.kpi.model.KpiPicRosterEntry;
import com.badaklng.kpi.repository.KpiDao;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Modul admin "PIC Management" (setara {@code pic.html} portal 8117, tanpa
 * fitur switch akun): admin mencari orang lewat {@link KpiLdapPicService} lalu
 * langsung menambah atau mencabut department/section yang jadi tanggung
 * jawabnya — berbeda dari {@link KpiPicRequestService} yang melalui alur
 * pengajuan-persetujuan, di sini admin menulis ke KPI_ACL_TARGET_T langsung.
 *
 * <p>Sama seperti alur approval PIC request: hak berlaku untuk SEMUA tahun
 * yang punya baris target itu, bukan hanya tahun berjalan.
 */
@Service
public class KpiAdminPicService {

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

    /** Mencabut satu penanggungan dari semua tahun (soft-deactivate, bukan DELETE). */
    @Transactional
    public void revoke(String username, String target, String admin) {
        jdbc.update("UPDATE KPI_ACL_TARGET_T SET ACTIVE = 'N', UPDATED_BY = ?, UPDATED_DATE = SYSDATE "
                        + "WHERE USERNAME = ? AND TARGET_NAME = ?",
                admin, username, target);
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
