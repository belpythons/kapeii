package com.badaklng.kpi.controller;

import com.badaklng.kpi.config.KpiProps;
import com.badaklng.kpi.model.KpiPicRequest;
import com.badaklng.kpi.model.KpiTarget;
import com.badaklng.kpi.repository.KpiDao;
import com.badaklng.kpi.service.KpiAccessService;
import com.badaklng.kpi.service.KpiDocCacheService;
import com.badaklng.kpi.service.KpiGridHtmlRenderer;
import com.badaklng.kpi.service.KpiPicRequestService;
import com.badaklng.platform.security.PageAccessGuard;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import jakarta.servlet.http.HttpServletRequest;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Halaman Upload File — laman pertama setelah login.
 *
 * <p>Tiga keadaan, sesuai rancangan:
 * <ol>
 *   <li>Punya penanggungan → daftar slot dokumen untuk department/section-nya
 *       saja, lengkap dengan jabaran divisi &rsaquo; department &rsaquo; section.</li>
 *   <li>Belum punya penanggungan dan belum pernah mengajukan → layar kosong
 *       berisi penjelasan + tombol Request Person In Charge.</li>
 *   <li>Pengajuan masih menunggu → spanduk pemberitahuan.</li>
 * </ol>
 * Admin selalu masuk keadaan 1 dengan SELURUH target.
 */
@Controller
public class KpiUploadController {

    static final String LIST_URL = "/upload";
    static final String FORM_URL = "/upload/form";

    private final KpiDao dao;
    private final KpiProps props;
    private final KpiDocCacheService docCache;
    private final KpiAccessService access;
    private final KpiPicRequestService requests;
    private final KpiGridHtmlRenderer renderer;
    private final PageAccessGuard guard;

    public KpiUploadController(KpiDao dao, KpiProps props, KpiDocCacheService docCache,
                               KpiAccessService access, KpiPicRequestService requests,
                               KpiGridHtmlRenderer renderer, PageAccessGuard guard) {
        this.dao = dao;
        this.props = props;
        this.docCache = docCache;
        this.access = access;
        this.requests = requests;
        this.renderer = renderer;
        this.guard = guard;
    }

    @GetMapping("/upload")
    public String upload(@RequestParam(name = "year", required = false) Integer yearParam,
                         HttpServletRequest req, Model model) {
        model.addAttribute("pageTitle", guard.require(LIST_URL));

        String username = access.currentUsername();
        List<Integer> years = years();
        int year = yearParam != null && years.contains(yearParam) ? yearParam : years.get(0);

        model.addAttribute("year", year);
        model.addAttribute("years", years);
        model.addAttribute("isAdmin", access.isAdmin());

        // Pop-up penolakan: muncul sekali, sampai user menutupnya.
        model.addAttribute("rejection", requests.unseenRejection(username));

        List<Row> rows = rowsFor(username, year, req.getContextPath() + "/api/kpi");
        model.addAttribute("rows", rows);

        if (rows.isEmpty()) {
            // Membedakan "belum pernah mengajukan" dari "sedang menunggu".
            KpiPicRequest pending = requests.pendingOf(username);
            model.addAttribute("pending", pending);
        }
        return "kpi/upload";
    }

    // ── penyusunan baris ─────────────────────────────────────────────────────

    /** Satu department/section milik user, dengan 6 slot periodenya. */
    public static class Row {
        private final KpiTarget target;
        private final List<Slot> slots;
        /** Markup pill dari KpiGridHtmlRenderer -- sama persis dengan Dashboard. */
        private final String linksHtml;

        Row(KpiTarget target, List<Slot> slots, String linksHtml) {
            this.target = target;
            this.slots = slots;
            this.linksHtml = linksHtml;
        }

        public KpiTarget getTarget() { return target; }
        public List<Slot> getSlots() { return slots; }
        public String getLinksHtml() { return linksHtml; }
        public String getTargetName() { return target.getTargetName(); }

        /**
         * "DIVISI &rsaquo; DEPARTMENT &rsaquo; Section" -- jabaran yang diminta.
         *
         * <p>Segmen yang sama berturut-turut dilewati. Untuk baris level MAIN,
         * DIVISION dan TARGET_NAME berisi nilai yang sama, sehingga tanpa
         * penyaringan ini jalurnya terbaca "PRESIDENT DIRECTOR & CEO ›
         * PRESIDENT DIRECTOR & CEO".
         */
        public String getPath() {
            StringBuilder sb = new StringBuilder();
            String last = null;
            for (String part : new String[]{
                    target.getDivision(), target.getParentTarget(), target.getTargetName()}) {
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

        public int getFilledCount() {
            int n = 0;
            for (Slot s : slots) {
                if (s.isFilled()) n++;
            }
            return n;
        }
    }

    /** Satu slot periode: terisi (punya docId) atau kosong. */
    public static class Slot {
        private final int index;
        private final String label;
        private final Long docId;
        private final String docName;

        Slot(int index, String label, Long docId, String docName) {
            this.index = index;
            this.label = label;
            this.docId = docId;
            this.docName = docName;
        }

        public int getIndex() { return index; }
        public String getLabel() { return label; }
        public Long getDocId() { return docId; }
        public String getDocName() { return docName; }
        public boolean isFilled() { return docId != null; }
    }

    private List<Row> rowsFor(String username, int year, String apiBase) {
        List<KpiTarget> targets = dao.listTargets(year);
        Map<String, KpiTarget> byName = new LinkedHashMap<String, KpiTarget>();
        for (KpiTarget t : targets) {
            if ("Y".equals(t.getActive())) {
                byName.put(t.getTargetName(), t);
            }
        }

        List<String> mine;
        if (access.isAdmin()) {
            // Admin boleh mengunggah untuk semua department/section. Level MAIN
            // (direktorat) ikut, karena di grid pun MAIN punya slot dokumen.
            mine = new ArrayList<String>(byName.keySet());
        } else {
            mine = new ArrayList<String>();
            for (String t : dao.aclTargets(username, year)) {
                if (byName.containsKey(t)) {
                    mine.add(t);
                }
            }
        }

        Map<String, Map<Integer, Map<String, Object>>> docIndex = indexDocs(year);
        List<String> periods = periodsFor(year);

        List<Row> rows = new ArrayList<Row>();
        for (String name : mine) {
            Map<Integer, Map<String, Object>> docs = docIndex.get(name);
            List<Slot> slots = new ArrayList<Slot>();
            for (int i = 0; i < periods.size(); i++) {
                Map<String, Object> doc = docs == null ? null : docs.get(i);
                if (doc == null) {
                    slots.add(new Slot(i, periods.get(i), null, null));
                } else {
                    slots.add(new Slot(i, periods.get(i),
                            ((Number) doc.get("doc_id")).longValue(),
                            String.valueOf(doc.get("doc_name"))));
                }
            }
            // Markup pill dibuat KpiGridHtmlRenderer, bukan template: halaman ini
            // dan Dashboard menampilkan data yang sama, jadi harus dari satu
            // penghasil. Sebelumnya template menggambar sendiri dan sudah
            // menyimpang (tanpa ikon dokumen, tombol hapus berupa tanda kali).
            // Baris ini selalu milik user, jadi canWrite = true.
            String links = renderer.renderLinks(name, periods, docs, apiBase, true);
            rows.add(new Row(byName.get(name), slots, links));
        }
        return rows;
    }

    List<String> periodsFor(int year) {
        List<String> periods = new ArrayList<String>(props.periodList());
        if (!periods.isEmpty()) {
            periods.set(0, "KPI " + year);
        }
        return periods;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Map<Integer, Map<String, Object>>> indexDocs(int year) {
        Map<String, Object> body = docCache.getDocs(year);
        List<Map<String, Object>> items =
                (List<Map<String, Object>>) body.getOrDefault("items", Collections.emptyList());
        Map<String, Map<Integer, Map<String, Object>>> index =
                new HashMap<String, Map<Integer, Map<String, Object>>>();
        for (Map<String, Object> it : items) {
            Object tn = it.get("target_name");
            Object pi = it.get("period_index");
            if (tn == null || pi == null) {
                continue;
            }
            String key = String.valueOf(tn);
            Map<Integer, Map<String, Object>> perTarget = index.get(key);
            if (perTarget == null) {
                perTarget = new HashMap<Integer, Map<String, Object>>();
                index.put(key, perTarget);
            }
            perTarget.put(((Number) pi).intValue(), it);
        }
        return index;
    }

    private List<Integer> years() {
        List<Integer> years = dao.listYears();
        if (years.isEmpty()) {
            years = new ArrayList<Integer>(Collections.singletonList(props.getYear()));
        }
        return years;
    }
}
