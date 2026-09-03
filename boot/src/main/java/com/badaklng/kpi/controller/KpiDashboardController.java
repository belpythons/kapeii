package com.badaklng.kpi.controller;

import com.badaklng.kpi.config.KpiProps;
import com.badaklng.kpi.model.KpiTargetNode;
import com.badaklng.kpi.repository.KpiDao;
import com.badaklng.kpi.service.KpiAccessService;
import com.badaklng.kpi.service.KpiDocCacheService;
import com.badaklng.kpi.service.KpiGridHtmlRenderer;
import com.badaklng.kpi.service.KpiTargetTreeService;
import com.badaklng.platform.security.PageAccessGuard;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import javax.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Dashboard KPI — grid rekap dokumen, mekanismenya sama persis dengan portal
 * 8117: pohon dibangun dari KPI_TARGET_T, isian pill dari KPI_DOC_T, dan HTML-nya
 * dirender {@link KpiGridHtmlRenderer}.
 *
 * <p>Dua hal yang berbeda dari 8117:
 * <ul>
 *   <li>Filter periode (7 tombol, murni CSS) diganti pemilih TAHUN yang
 *       merender ulang di server. Filter lama juga menyembunyikan SEMUA pill
 *       kosong karena pill terisi memakai {@code data-period} sedangkan pill
 *       kosong memakai {@code data-period-label} — bug itu ikut hilang.</li>
 *   <li>Tombol hapus hanya muncul pada target yang jadi tanggung jawab user.</li>
 * </ul>
 */
@Controller
public class KpiDashboardController {

    static final String LIST_URL = "/dashboard";
    static final String FORM_URL = "/dashboard/form";

    private final KpiDao dao;
    private final KpiProps props;
    private final KpiTargetTreeService treeService;
    private final KpiDocCacheService docCache;
    private final KpiGridHtmlRenderer renderer;
    private final KpiAccessService access;
    private final PageAccessGuard guard;

    public KpiDashboardController(KpiDao dao, KpiProps props, KpiTargetTreeService treeService,
                                  KpiDocCacheService docCache, KpiGridHtmlRenderer renderer,
                                  KpiAccessService access, PageAccessGuard guard) {
        this.dao = dao;
        this.props = props;
        this.treeService = treeService;
        this.docCache = docCache;
        this.renderer = renderer;
        this.access = access;
        this.guard = guard;
    }

    @GetMapping("/dashboard")
    public String dashboard(@RequestParam(name = "year", required = false) Integer yearParam,
                            HttpServletRequest req, Model model) {
        model.addAttribute("pageTitle", guard.require(LIST_URL));

        List<Integer> years = availableYears();
        int year = resolveYear(yearParam, years);

        List<KpiTargetNode> tree = treeService.buildTree(year);
        Map<String, Map<Integer, Map<String, Object>>> docIndex = indexDocs(year);
        List<String> periods = periodsFor(year);

        // Cache hak tulis per target: satu baris grid dipanggil sekali, dan grid
        // punya ~44 target x 6 pill. Tanpa cache ini setiap pill jadi satu query.
        final Map<String, Boolean> writableCache = new HashMap<String, Boolean>();
        final int y = year;
        String bodyHtml = renderer.renderDivisions(tree, periods, docIndex,
                req.getContextPath() + "/api/kpi",
                targetName -> {
                    Boolean cached = writableCache.get(targetName);
                    if (cached == null) {
                        cached = access.canDelete(targetName, y);
                        writableCache.put(targetName, cached);
                    }
                    return cached;
                });

        model.addAttribute("year", year);
        model.addAttribute("years", years);
        model.addAttribute("bodyHtml", bodyHtml);
        model.addAttribute("docCount", countDocs(docIndex));
        model.addAttribute("slotCount", countSlots(tree) * periods.size());
        return "kpi/dashboard";
    }

    // ── helper ───────────────────────────────────────────────────────────────

    /**
     * Tahun yang tersedia diambil dari KPI_TARGET_T, BUKAN dari KPI_YEAR_T.
     * KPI_YEAR_T memang ada di produksi tapi tidak ada satu pun kode yang
     * membacanya, dan isinya tidak dijamin sinkron dengan data yang benar-benar
     * punya target.
     */
    List<Integer> availableYears() {
        List<Integer> years = dao.listYears();
        if (years.isEmpty()) {
            years = new ArrayList<Integer>(Collections.singletonList(props.getYear()));
        }
        return years;
    }

    private int resolveYear(Integer requested, List<Integer> years) {
        if (requested != null && years.contains(requested)) {
            return requested;
        }
        return years.get(0);
    }

    /**
     * Slot 0 selalu diturunkan ulang jadi "KPI &lt;tahun&gt;" supaya label tetap
     * benar saat menampilkan tahun selain kpi.year yang dikonfigurasi.
     */
    List<String> periodsFor(int year) {
        List<String> periods = new ArrayList<String>(props.periodList());
        if (!periods.isEmpty()) {
            periods.set(0, "KPI " + year);
        }
        return periods;
    }

    /** (target_name, period_index) -> item dokumen, sekali per request. */
    @SuppressWarnings("unchecked")
    Map<String, Map<Integer, Map<String, Object>>> indexDocs(int year) {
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

    private int countDocs(Map<String, Map<Integer, Map<String, Object>>> index) {
        int n = 0;
        for (Map<Integer, Map<String, Object>> perTarget : index.values()) {
            n += perTarget.size();
        }
        return n;
    }

    private int countSlots(List<KpiTargetNode> nodes) {
        int n = 0;
        for (KpiTargetNode node : nodes) {
            n += 1 + countSlots(node.getChildren());
        }
        return n;
    }
}
