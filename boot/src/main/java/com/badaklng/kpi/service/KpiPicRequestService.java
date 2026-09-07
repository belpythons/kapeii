package com.badaklng.kpi.service;

import com.badaklng.kpi.model.KpiPicRequest;
import com.badaklng.kpi.model.KpiTarget;
import com.badaklng.kpi.repository.KpiDao;
import com.badaklng.kpi.repository.KpiPicRequestDao;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Alur pengajuan PIC: user mengajukan, admin menyetujui atau menolak.
 *
 * <p>Hak akses yang dihasilkan TIDAK disimpan di tabel pengajuan — approve
 * menulis ke {@code KPI_ACL_TARGET_T} yang sudah ada dan dipakai bersama portal
 * 8117, sehingga PIC yang disetujui di sini langsung berlaku di sana juga.
 */
@Service
public class KpiPicRequestService {

    private final KpiPicRequestDao requestDao;
    private final KpiDao dao;
    private final JdbcTemplate jdbc;

    public KpiPicRequestService(KpiPicRequestDao requestDao, KpiDao dao, JdbcTemplate jdbc) {
        this.requestDao = requestDao;
        this.dao = dao;
        this.jdbc = jdbc;
    }

    // ── user ─────────────────────────────────────────────────────────────────

    /**
     * Department/section yang boleh dipilih di halaman request: hanya level SUB
     * (department) dan SECTION. Level MAIN adalah direktorat — bukan sesuatu
     * yang di-PIC-kan per orang. Diambil dari tahun terbaru karena pengajuan
     * berlaku untuk semua tahun.
     */
    public List<KpiTarget> selectableTargets() {
        List<Integer> years = dao.listYears();
        if (years.isEmpty()) {
            return new ArrayList<KpiTarget>();
        }
        List<KpiTarget> out = new ArrayList<KpiTarget>();
        for (KpiTarget t : dao.listTargets(years.get(0))) {
            if (!"Y".equals(t.getActive())) {
                continue;
            }
            if ("SUB".equals(t.getRowLevel()) || "SECTION".equals(t.getRowLevel())) {
                out.add(t);
            }
        }
        return out;
    }

    /**
     * Menyimpan pengajuan. Menolak bila daftar kosong, bila user sudah punya
     * pengajuan PENDING, atau bila ada target yang tidak dikenal.
     *
     * @return REQ_ID yang dibuat
     * @throws IllegalStateException  sudah ada pengajuan menunggu
     * @throws IllegalArgumentException daftar kosong / target tak dikenal
     */
    @Transactional
    public long submit(String username, Collection<String> targets, String actor) {
        if (targets == null || targets.isEmpty()) {
            throw new IllegalArgumentException("Pilih minimal satu department atau section.");
        }
        if (requestDao.findPending(username) != null) {
            throw new IllegalStateException("Anda sudah memiliki pengajuan yang menunggu persetujuan.");
        }
        Set<String> known = new LinkedHashSet<String>();
        for (KpiTarget t : selectableTargets()) {
            known.add(t.getTargetName());
        }
        Set<String> clean = new LinkedHashSet<String>();
        for (String t : targets) {
            String v = t == null ? "" : t.trim();
            if (!known.contains(v)) {
                throw new IllegalArgumentException("Target tidak dikenal: " + v);
            }
            clean.add(v);
        }
        return requestDao.insert(username, clean, actor);
    }

    public KpiPicRequest pendingOf(String username) {
        return requestDao.findPending(username);
    }

    /** Penolakan yang belum dilihat — memicu pop-up setelah login. */
    public KpiPicRequest unseenRejection(String username) {
        return requestDao.findUnseenRejection(username);
    }

    public void acknowledge(long reqId, String username) {
        KpiPicRequest r = requestDao.findById(reqId);
        // Hanya pemilik pengajuan yang boleh menutup notifikasinya sendiri.
        if (r != null && r.getUsername().equals(username)) {
            requestDao.markNotified(reqId);
        }
    }

    // ── admin ────────────────────────────────────────────────────────────────

    public List<KpiPicRequest> list(String status) {
        return requestDao.list(status);
    }

    public KpiPicRequest find(long reqId) {
        return requestDao.findById(reqId);
    }

    /**
     * Menyetujui pengajuan. {@code selected} adalah daftar target hasil centang
     * terakhir admin — boleh lebih sedikit dari yang diminta user.
     *
     * <p>Untuk tiap target yang disetujui, hak ditulis ke KPI_ACL_TARGET_T pada
     * SETIAP tahun yang punya target itu — inilah aturan "berlaku untuk semua
     * tahun, tidak hanya tahun ini" yang dikonfirmasikan ke user saat submit.
     */
    @Transactional
    public void approve(long reqId, Collection<String> selected, String admin) {
        KpiPicRequest req = requestDao.findById(reqId);
        if (req == null) {
            throw new IllegalArgumentException("Pengajuan tidak ditemukan.");
        }
        Set<String> requested = new LinkedHashSet<String>();
        for (KpiPicRequest.Line l : req.getLines()) {
            requested.add(l.getTargetName());
        }
        Set<String> keep = resolveApproved(requested, selected);

        requestDao.setSelected(reqId, keep);
        requestDao.updateStatus(reqId, KpiPicRequest.APPROVED, null, admin);

        // KPI_ACL_USER_T dibutuhkan portal 8117 untuk menampilkan chip "PIC: ..."
        dao.ensureAclUser(req.getUsername(),
                req.getFullName() == null ? req.getUsername() : req.getFullName(), "LDAP");

        for (String target : keep) {
            grantAllYears(req.getUsername(), target, admin);
        }
    }

    /**
     * Menentukan target mana yang benar-benar disetujui.
     *
     * <p>Admin hanya boleh MENGURANGI daftar yang diajukan user, tidak pernah
     * menambah: form approve mengirim kembali nilai checkbox, dan nilai itu
     * datang dari browser. Tanpa penyaringan ini seseorang bisa memberi dirinya
     * penanggungan apa pun hanya dengan menyunting HTML sebelum submit.
     *
     * @throws IllegalArgumentException bila tidak ada satu pun yang tersisa
     */
    static Set<String> resolveApproved(Set<String> requested, Collection<String> selected) {
        Set<String> keep = new LinkedHashSet<String>();
        if (selected != null) {
            for (String s : selected) {
                if (requested.contains(s)) {
                    keep.add(s);
                }
            }
        }
        if (keep.isEmpty()) {
            throw new IllegalArgumentException(
                    "Minimal satu department atau section harus tetap tercentang untuk disetujui.");
        }
        return keep;
    }

    @Transactional
    public void reject(long reqId, String reason, String admin) {
        if (reason == null || reason.trim().isEmpty()) {
            throw new IllegalArgumentException("Alasan penolakan wajib diisi.");
        }
        if (requestDao.findById(reqId) == null) {
            throw new IllegalArgumentException("Pengajuan tidak ditemukan.");
        }
        requestDao.updateStatus(reqId, KpiPicRequest.REJECTED, reason.trim(), admin);
    }

    /**
     * UPDATE dulu, baru INSERT yang belum ada.
     *
     * <p>Sengaja BUKAN pola "nonaktifkan lalu insert" milik
     * {@code KpiDao.upsertPic}: pola itu kena ORA-00001 bila baris nonaktif
     * untuk (username, tahun, target) yang sama sudah pernah ada — dan itu
     * persis yang terjadi saat seseorang di-PIC-kan ulang setelah dicabut.
     * Bentuk di bawah aman dijalankan berulang kali.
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
