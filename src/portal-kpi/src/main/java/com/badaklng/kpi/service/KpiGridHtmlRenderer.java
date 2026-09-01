package com.badaklng.kpi.service;

import com.badaklng.kpi.model.KpiTargetNode;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

import java.util.List;
import java.util.Map;

/**
 * Renders the KPI grid's dynamic body -- one {@code <section class="kpi-division">}
 * per MAIN target, recursively containing its SUB/SECTION rows and their
 * filled/empty period pills -- as a raw HTML string, from the tree
 * {@link KpiTargetTreeService} builds and the (target_name, period_index)
 * document lookup {@code KpiPageController} assembles.
 *
 * <p>Implemented as plain Java string-building rather than a recursive
 * Thymeleaf fragment: Thymeleaf 3.0's {@code th:each} + {@code th:replace}
 * "gathering" model for a fragment that calls itself evaluates the
 * fragment's own parameter in the wrong scope on nested (grandchild+) calls.
 * A plain recursive Java method sidesteps that rough edge entirely and is
 * far easier to unit test than a recursive template.
 *
 * <p>The produced markup deliberately matches the shape kpi-portal.js's
 * client-side {@code wrapWithDeleteButton}/{@code buildEmptyButton} produce
 * (see kpi-portal.js), so that script's overlay pass is a no-op on first
 * paint -- the delete button's presence is a direct, server-side function of
 * "does KPI_DOC_T have a live row for this exact (target_name, period_index)
 * right now", never a client-side string match against possibly-stale/typo'd
 * data (see the KPI-portal delete-button investigation this class exists to
 * fix).
 */
@Service
public class KpiGridHtmlRenderer {

    private static final String PILL_ICON_SVG =
            "<svg viewBox=\"0 0 24 24\" fill=\"none\" xmlns=\"http://www.w3.org/2000/svg\">"
                    + "<path d=\"M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8l-6-6Z\" stroke=\"currentColor\" stroke-width=\"1.6\"/>"
                    + "<path d=\"M14 2v6h6\" stroke=\"currentColor\" stroke-width=\"1.6\"/></svg>";
    private static final String TRASH_ICON_SVG =
            "<svg viewBox=\"0 0 24 24\" fill=\"none\" xmlns=\"http://www.w3.org/2000/svg\">"
                    + "<path d=\"M4 7h16M9 7V4h6v3m-8 0 1 13a2 2 0 0 0 2 2h4a2 2 0 0 0 2-2l1-13\" stroke=\"currentColor\" "
                    + "stroke-width=\"1.6\" stroke-linecap=\"round\" stroke-linejoin=\"round\"/></svg>";
    private static final String CARET_SVG =
            "<svg viewBox=\"0 0 24 24\" fill=\"none\" xmlns=\"http://www.w3.org/2000/svg\">"
                    + "<path d=\"M9 6l6 6-6 6\" stroke=\"currentColor\" stroke-width=\"2.4\" stroke-linecap=\"round\" stroke-linejoin=\"round\"/></svg>";

    /** One {@code <section class="kpi-division">} per root (MAIN) node, concatenated. */
    public String renderDivisions(List<KpiTargetNode> roots, List<String> periods,
                                   Map<String, Map<Integer, Map<String, Object>>> docIndex,
                                   String apiBase) {
        StringBuilder sb = new StringBuilder();
        for (KpiTargetNode root : roots) {
            sb.append("<section class=\"kpi-division\">");
            sb.append("<div class=\"kpi-division-head\"><h2>")
                    .append(esc(root.getTarget().getTargetName())).append("</h2></div>\n");
            appendRow(sb, root, periods, docIndex, apiBase);
            sb.append("</section>\n");
        }
        return sb.toString();
    }

    private void appendRow(StringBuilder sb, KpiTargetNode node, List<String> periods,
                            Map<String, Map<Integer, Map<String, Object>>> docIndex, String apiBase) {
        String targetName = node.getTarget().getTargetName();
        boolean hasChildren = node.isHasChildren();

        sb.append("<div class=\"kpi-row ").append(node.getCssLevel())
                .append(hasChildren ? " has-sections\"" : "\"");
        if (hasChildren) {
            sb.append(" data-toggle=\"").append(node.getSectionAnchor()).append('"');
        }
        sb.append(">");

        sb.append("<div class=\"kpi-row-name\">");
        if (hasChildren) {
            sb.append("<span class=\"kpi-caret\">").append(CARET_SVG).append("</span>");
        }
        sb.append(esc(targetName));
        if (hasChildren) {
            sb.append(" <span class=\"kpi-badge\">").append(node.getChildren().size())
                    .append(" Section &rsaquo; klik untuk lihat</span>");
        }
        sb.append("</div>");

        sb.append("<div class=\"kpi-links\">");
        Map<Integer, Map<String, Object>> docsForTarget = docIndex.get(targetName);
        for (int i = 0; i < periods.size(); i++) {
            String period = periods.get(i);
            Map<String, Object> doc = docsForTarget == null ? null : docsForTarget.get(i);
            if (doc != null) {
                appendFilledPill(sb, targetName, i, period, doc, apiBase);
            } else {
                appendEmptyPill(sb, targetName, i, period);
            }
        }
        sb.append("</div>");
        sb.append("</div>\n");

        if (hasChildren) {
            sb.append("<div class=\"kpi-sections\" id=\"").append(node.getSectionAnchor()).append("\">");
            for (KpiTargetNode child : node.getChildren()) {
                appendRow(sb, child, periods, docIndex, apiBase);
            }
            sb.append("</div>\n");
        }
    }

    private void appendFilledPill(StringBuilder sb, String targetName, int periodIndex, String period,
                                   Map<String, Object> doc, String apiBase) {
        Object docId = doc.get("doc_id");
        String docName = String.valueOf(doc.get("doc_name"));
        sb.append("<span class=\"kpi-pill-wrap\">");
        sb.append("<a class=\"kpi-pill\" href=\"").append(apiBase).append("/file?id=").append(docId).append("&amp;dl=1\" ")
                .append("target=\"_blank\" rel=\"noopener\" ")
                .append("data-doc-id=\"").append(docId).append("\" ")
                .append("data-target-name=\"").append(esc(targetName)).append("\" ")
                .append("data-period-index=\"").append(periodIndex).append("\" ")
                .append("data-period=\"").append(esc(period)).append("\" ")
                .append("title=\"").append(esc(docName)).append("\">");
        sb.append(PILL_ICON_SVG);
        sb.append("<span class=\"lbl\">").append(esc(period)).append("</span>");
        sb.append("</a>");
        sb.append("<button type=\"button\" class=\"kpi-del-btn\" data-doc-id=\"").append(docId)
                .append("\" title=\"Hapus dokumen\" aria-label=\"Hapus dokumen\">");
        sb.append(TRASH_ICON_SVG);
        sb.append("</button>");
        sb.append("</span>");
    }

    private void appendEmptyPill(StringBuilder sb, String targetName, int periodIndex, String period) {
        sb.append("<button type=\"button\" class=\"kpi-pill is-empty\" ")
                .append("data-target-name=\"").append(esc(targetName)).append("\" ")
                .append("data-period-index=\"").append(periodIndex).append("\" ")
                .append("data-period-label=\"").append(esc(period)).append("\">");
        sb.append("<span class=\"lbl\">").append(esc(period)).append("</span> ");
        sb.append("<span class=\"up-ic\">&uarr; Upload</span>");
        sb.append("</button>");
    }

    private static String esc(String s) {
        return s == null ? "" : HtmlUtils.htmlEscape(s, "UTF-8");
    }
}
