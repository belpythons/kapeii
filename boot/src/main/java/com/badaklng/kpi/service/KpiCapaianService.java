package com.badaklng.kpi.service;

import com.badaklng.kpi.model.KpiCapaian;
import com.badaklng.kpi.model.KpiTarget;
import com.badaklng.kpi.model.KpiTargetNode;
import com.badaklng.kpi.repository.KpiDao;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Capaian TW &amp; tanggal Performance Dialogue per unit kerja. Konsepnya
 * disamakan dengan Upload Dokumen: PIC (KPI_ACL_TARGET_T, CAN_UPLOAD -- tidak
 * ada kolom ACL baru) hanya boleh mengisi unit kerja miliknya sendiri, dan
 * hasilnya tetap ditampilkan sebagai rollup publik di tab Dashboard (semua
 * unit kerja aktif, terisi atau tidak).
 */
@Service
public class KpiCapaianService {

    private final KpiDao dao;
    private final KpiAccessService access;
    private final KpiTargetTreeService treeService;

    public KpiCapaianService(KpiDao dao, KpiAccessService access, KpiTargetTreeService treeService) {
        this.dao = dao;
        this.access = access;
        this.treeService = treeService;
    }

    /**
     * Rollup untuk tab Dashboard: SELURUH unit kerja aktif tahun berjalan yang
     * memiliki susunan dokumen di tree Dashboard.
     *
     * <p>Urutan baris mengikuti hierarki tree (MAIN -> SUB -> SECTION, depth-first)
     * persis seperti yang tampil di grid dokumen Dashboard.
     */
    public List<DashboardRow> listForDashboard(int year) {
        Map<String, KpiCapaian> byTarget = indexByTarget(dao.listCapaian(year));
        List<DashboardRow> rows = new ArrayList<>();
        for (KpiTarget t : allTreeTargets(year)) {
            rows.add(new DashboardRow(t, byTarget.get(t.getTargetName())));
        }
        return rows;
    }

    /**
     * Baris yang boleh dikelola user di halaman /capaian: admin -> semua unit
     * kerja aktif di tree; user biasa -> hanya yang jadi tanggungannya
     * (KPI_ACL_TARGET_T), mengikuti urutan hierarki tree yang sama.
     */
    public List<Row> myRows(int year) {
        List<KpiTarget> targets = allTreeTargets(year);
        Map<String, KpiCapaian> byTarget = indexByTarget(dao.listCapaian(year));
        List<Row> rows = new ArrayList<>();

        if (access.isAdmin()) {
            for (KpiTarget t : targets) {
                rows.add(new Row(t, byTarget.get(t.getTargetName())));
            }
        } else {
            Set<String> mine = new HashSet<>(access.myTargets(year));
            for (KpiTarget t : targets) {
                if (mine.contains(t.getTargetName())) {
                    rows.add(new Row(t, byTarget.get(t.getTargetName())));
                }
            }
        }
        return rows;
    }

    private List<KpiTarget> allTreeTargets(int year) {
        List<KpiTarget> out = new ArrayList<>();
        flattenTree(treeService.buildTree(year), out);
        return out;
    }

    private static void flattenTree(List<KpiTargetNode> nodes, List<KpiTarget> out) {
        for (KpiTargetNode node : nodes) {
            out.add(node.getTarget());
            flattenTree(node.getChildren(), out);
        }
    }

    /**
     * Validasi + normalisasi + simpan satu baris. Pertahanan kedua setelah
     * JS di kpi-ui.js -- baik input "85" maupun "85%" harus lolos, di luar
     * 0-100 atau bukan angka harus ditolak sebelum sampai ke DB (CHECK
     * constraint KPI_CAPAIAN_CK_TW1/2/3 adalah lapis terakhir, bukan yang
     * pertama, supaya pesan error yang dilihat user jelas).
     *
     * @throws IllegalArgumentException nilai persen atau tanggal tidak valid
     */
    public void save(int year, String targetName, String rawTw1, String rawTw2, String rawTw3, String rawTw4,
                     String dialogTw1, String dialogTw2, String dialogTw3, String dialogTw4, String actor) {
        KpiCapaian c = new KpiCapaian();
        c.setKpiYear(year);
        c.setTargetName(targetName);
        c.setCapaianTw1(parsePercent(rawTw1));
        c.setCapaianTw2(parsePercent(rawTw2));
        c.setCapaianTw3(parsePercent(rawTw3));
        c.setCapaianTw4(parsePercent(rawTw4));
        c.setDialogTw1Date(blankToNull(dialogTw1));
        c.setDialogTw2Date(blankToNull(dialogTw2));
        c.setDialogTw3Date(blankToNull(dialogTw3));
        c.setDialogTw4Date(blankToNull(dialogTw4));
        c.setUpdatedBy(actor);
        dao.upsertCapaian(c);
    }

    /** "85", "85%", "85,5", "85.50%", "105.5%" semuanya valid; > 100% diizinkan; negatif ditolak; kosong -> null. */
    static BigDecimal parsePercent(String raw) {
        if (raw == null) {
            return null;
        }
        String s = raw.trim();
        if (s.isEmpty()) {
            return null;
        }
        if (s.endsWith("%")) {
            s = s.substring(0, s.length() - 1).trim();
        }
        BigDecimal v;
        try {
            v = new BigDecimal(s.replace(',', '.'));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Nilai capaian bukan angka: " + raw);
        }
        if (v.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Nilai capaian tidak boleh negatif: " + raw);
        }
        if (v.compareTo(new BigDecimal("999.99")) > 0) {
            throw new IllegalArgumentException("Nilai capaian maksimal 999.99%: " + raw);
        }
        return v.setScale(2, java.math.RoundingMode.HALF_UP);
    }

    private static String blankToNull(String s) {
        return s == null || s.trim().isEmpty() ? null : s.trim();
    }

    private static Map<String, KpiCapaian> indexByTarget(List<KpiCapaian> list) {
        Map<String, KpiCapaian> out = new LinkedHashMap<>();
        for (KpiCapaian c : list) {
            out.put(c.getTargetName(), c);
        }
        return out;
    }

    // ── baris tampilan ───────────────────────────────────────────────────────

    /** Satu baris rollup publik: "-" untuk field yang belum diisi. */
    public static class DashboardRow {
        private final String targetName;
        private final String path;
        private final String capaianTw1Text;
        private final String capaianTw2Text;
        private final String capaianTw3Text;
        private final String capaianTw4Text;
        private final String dialogTw1Text;
        private final String dialogTw2Text;
        private final String dialogTw3Text;
        private final String dialogTw4Text;
        private final String updatedByText;
        private final String updatedDateText;

        DashboardRow(KpiTarget target, KpiCapaian c) {
            this.targetName = target.getTargetName();
            this.path = pathOf(target);
            this.capaianTw1Text = pct(c == null ? null : c.getCapaianTw1());
            this.capaianTw2Text = pct(c == null ? null : c.getCapaianTw2());
            this.capaianTw3Text = pct(c == null ? null : c.getCapaianTw3());
            this.capaianTw4Text = pct(c == null ? null : c.getCapaianTw4());
            this.dialogTw1Text = dateOrDash(c == null ? null : c.getDialogTw1Date());
            this.dialogTw2Text = dateOrDash(c == null ? null : c.getDialogTw2Date());
            this.dialogTw3Text = dateOrDash(c == null ? null : c.getDialogTw3Date());
            this.dialogTw4Text = dateOrDash(c == null ? null : c.getDialogTw4Date());
            this.updatedByText = c == null || c.getUpdatedBy() == null ? "-" : c.getUpdatedBy();
            this.updatedDateText = c == null || c.getUpdatedDate() == null ? "-" : c.getUpdatedDate();
        }

        private static String pct(BigDecimal v) {
            return v == null ? "-" : v.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString() + "%";
        }

        private static String dateOrDash(String iso) {
            return iso == null ? "-" : iso;
        }

        public String getTargetName() { return targetName; }
        public String getPath() { return path; }
        public String getCapaianTw1Text() { return capaianTw1Text; }
        public String getCapaianTw2Text() { return capaianTw2Text; }
        public String getCapaianTw3Text() { return capaianTw3Text; }
        public String getCapaianTw4Text() { return capaianTw4Text; }
        public String getDialogTw1Text() { return dialogTw1Text; }
        public String getDialogTw2Text() { return dialogTw2Text; }
        public String getDialogTw3Text() { return dialogTw3Text; }
        public String getDialogTw4Text() { return dialogTw4Text; }
        public String getUpdatedByText() { return updatedByText; }
        public String getUpdatedDateText() { return updatedDateText; }
    }

    /** Satu baris form di halaman /capaian -- nilai mentah siap diisikan ke input. */
    public static class Row {
        private final KpiTarget target;
        private final String capaianTw1Text;
        private final String capaianTw2Text;
        private final String capaianTw3Text;
        private final String capaianTw4Text;
        private final String dialogTw1Date;
        private final String dialogTw2Date;
        private final String dialogTw3Date;
        private final String dialogTw4Date;
        private final String updatedByText;
        private final String updatedDateText;

        Row(KpiTarget target, KpiCapaian c) {
            this.target = target;
            this.capaianTw1Text = inputText(c == null ? null : c.getCapaianTw1());
            this.capaianTw2Text = inputText(c == null ? null : c.getCapaianTw2());
            this.capaianTw3Text = inputText(c == null ? null : c.getCapaianTw3());
            this.capaianTw4Text = inputText(c == null ? null : c.getCapaianTw4());
            this.dialogTw1Date = c == null ? "" : nullToEmpty(c.getDialogTw1Date());
            this.dialogTw2Date = c == null ? "" : nullToEmpty(c.getDialogTw2Date());
            this.dialogTw3Date = c == null ? "" : nullToEmpty(c.getDialogTw3Date());
            this.dialogTw4Date = c == null ? "" : nullToEmpty(c.getDialogTw4Date());
            // Status "kapan/oleh siapa terakhir diisi" -- visible di halaman
            // pengelolaan ini juga, bukan cuma di rollup Dashboard.
            this.updatedByText = c == null || c.getUpdatedBy() == null ? "-" : c.getUpdatedBy();
            this.updatedDateText = c == null || c.getUpdatedDate() == null ? "-" : c.getUpdatedDate();
        }

        private static String inputText(BigDecimal v) {
            return v == null ? "" : v.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString() + "%";
        }

        private static String nullToEmpty(String s) {
            return s == null ? "" : s;
        }

        public String getTargetName() { return target.getTargetName(); }
        public String getCapaianTw1Text() { return capaianTw1Text; }
        public String getCapaianTw2Text() { return capaianTw2Text; }
        public String getCapaianTw3Text() { return capaianTw3Text; }
        public String getCapaianTw4Text() { return capaianTw4Text; }
        public String getDialogTw1Date() { return dialogTw1Date; }
        public String getDialogTw2Date() { return dialogTw2Date; }
        public String getDialogTw3Date() { return dialogTw3Date; }
        public String getDialogTw4Date() { return dialogTw4Date; }
        public String getUpdatedByText() { return updatedByText; }
        public String getUpdatedDateText() { return updatedDateText; }

        /** "DIVISI › Department › Section" -- sama seperti KpiUploadController.Row.getPath(). */
        public String getPath() {
            return pathOf(target);
        }
    }

    /** "DIVISI › Department › Section" -- dipakai DashboardRow (breadcrumb department
     *  di rollup tab Capaian) dan Row (halaman /capaian), sama seperti
     *  KpiUploadController.Row.getPath(). */
    static String pathOf(KpiTarget target) {
        StringBuilder sb = new StringBuilder();
        String last = null;
        for (String part : new String[]{target.getDivision(), target.getParentTarget(), target.getTargetName()}) {
            if (part == null || part.isEmpty() || part.equals(last)) {
                continue;
            }
            if (sb.length() > 0) {
                sb.append(" › ");
            }
            sb.append(part);
            last = part;
        }
        return sb.toString();
    }
}
