package com.badaklng.kpi.controller;

import com.badaklng.kpi.config.KpiProps;
import com.badaklng.kpi.model.KpiTargetNode;
import com.badaklng.kpi.service.KpiDocCacheService;
import com.badaklng.kpi.service.KpiGridHtmlRenderer;
import com.badaklng.kpi.service.KpiTargetTreeService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import javax.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Server-renders the KPI grid page directly from KPI_TARGET_T / KPI_DOC_T,
 * replacing the old hand-generated static index.html mirror (see
 * KpiTargetTreeService for the org-tree assembly rules).
 *
 * Deliberately a plain {@code @Controller} returning a Thymeleaf view name —
 * not the JSON {@code @RestController} KpiController — this is the only page
 * portal-kpi server-renders itself.
 *
 * Takes over the specific "/{year}/index.html" path; WebConfig's
 * ResourceHandler for "/{year}/**" still serves the CSS/JS/image assets
 * (and any legacy per-department PDFs still on disk) for every other path
 * under a year prefix, since RequestMappingHandlerMapping (this controller)
 * is tried before the low-priority static-resource handler mapping.
 */
@Controller
public class KpiPageController {

    private final KpiTargetTreeService treeService;
    private final KpiDocCacheService docCache;
    private final KpiGridHtmlRenderer renderer;
    private final KpiProps props;

    public KpiPageController(KpiTargetTreeService treeService, KpiDocCacheService docCache,
                              KpiGridHtmlRenderer renderer, KpiProps props) {
        this.treeService = treeService;
        this.docCache = docCache;
        this.renderer = renderer;
        this.props = props;
    }

    @GetMapping("/{year:\\d{4}}/index.html")
    public String index(@PathVariable("year") int year, HttpServletRequest req, Model model) {
        List<KpiTargetNode> tree = treeService.buildTree(year);

        Map<String, Object> docsBody = docCache.getDocs(year);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> docItems =
                (List<Map<String, Object>>) docsBody.getOrDefault("items", Collections.emptyList());

        // (target_name, period_index) -> doc item. Built once per request so
        // the renderer does an O(1) lookup per pill instead of a linear scan.
        Map<String, Map<Integer, Map<String, Object>>> docIndex = new HashMap<>();
        for (Map<String, Object> it : docItems) {
            Object tn = it.get("target_name");
            Object pi = it.get("period_index");
            if (tn == null || pi == null) {
                continue;
            }
            docIndex.computeIfAbsent(String.valueOf(tn), k -> new HashMap<>())
                    .put(((Number) pi).intValue(), it);
        }

        // Same fixed 6-slot period list the API/JS use, except slot 0 ("KPI
        // 2025") is re-derived for the actual requested year instead of the
        // globally-configured kpi.periods default, so this stays correct if
        // this page is ever asked to render a year other than kpi.year.
        List<String> periods = new ArrayList<>(props.periodList());
        if (!periods.isEmpty()) {
            periods.set(0, "KPI " + year);
        }

        String apiBase = req.getContextPath() + "/api/kpi";
        String bodyHtml = renderer.renderDivisions(tree, periods, docIndex, apiBase);

        model.addAttribute("year", year);
        model.addAttribute("periods", periods);
        model.addAttribute("bodyHtml", bodyHtml);
        return "kpi/index";
    }
}
