package com.badaklng.kpi.service;

import com.badaklng.kpi.model.KpiTargetNode;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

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
                                   String apiBase, Predicate<String> canWrite) {
        StringBuilder sb = new StringBuilder();
        for (KpiTargetNode root : roots) {
            sb.append("<section class=\"kpi-division\">");
            sb.append("<div class=\"kpi-division-head\"><h2>")
                    .append(esc(root.getTarget().getTargetName())).append("</h2></div>\n");
            appendRow(sb, root, periods, docIndex, apiBase, canWrite);
            sb.append("</section>\n");
        }
        return sb.toString();
    }

    private void appendRow(StringBuilder sb, KpiTargetNode node, List<String> periods,
                            Map<String, Map<Integer, Map<String, Object>>> docIndex, String apiBase,
                            Predicate<String> canWrite) {
        String targetName = node.getTarget().getTargetName();
        boolean hasChildren = node.isHasChildren();

        sb.append("<div class=\"kpi-row ").append(node.getCssLevel())
                .append(hasChildren ? " has-sections\"" : "\"");
        if (hasChildren) {
            // role/tabindex/aria-expanded: baris ini accordion yang sebelumnya
            // hanya bisa dibuka dengan mouse.
            sb.append(" data-toggle=\"").append(node.getSectionAnchor()).append('"')
                    .append(" role=\"button\" tabindex=\"0\" aria-expanded=\"false\"")
                    .append(" aria-controls=\"").append(node.getSectionAnchor()).append('"');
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

        // Dihitung sekali per baris, bukan per pill: satu query ACL per target,
        // bukan enam.
        sb.append(renderLinks(targetName, periods, docIndex.get(targetName), apiBase,
                canWrite.test(targetName)));
        sb.append("</div>\n");

        if (hasChildren) {
            sb.append("<div class=\"kpi-sections\" id=\"").append(node.getSectionAnchor()).append("\">");
            for (KpiTargetNode child : node.getChildren()) {
                appendRow(sb, child, periods, docIndex, apiBase, canWrite);
            }
            sb.append("</div>\n");
        }
    }

    /**
     * Satu baris pill periode untuk satu unit kerja, sebagai
     * {@code <div class="kpi-links">...</div>}.
     *
     * <p>Publik karena halaman Upload dan halaman dokumen tersendiri memakainya
     * juga. Sebelumnya Upload menggambar pill-nya sendiri di template, dan
     * keduanya sudah menyimpang: Upload memakai entitas kali (yang berarti
     * "tutup", bukan "hapus") sebagai tombol hapus, dan tidak menampilkan ikon
     * dokumen sehingga pill-nya lebih sempit daripada pill Dashboard untuk data
     * yang sama. Dengan satu penghasil markup, keduanya tidak bisa lagi berbeda.
     *
     * @param docsForTarget periodIndex ke item dokumen; null berarti belum ada
     *                      satu pun dokumen untuk unit kerja ini
     * @param canWrite      apakah pengguna boleh mengunggah/menghapus di sini
     */
    public String renderLinks(String targetName, List<String> periods,
                              Map<Integer, Map<String, Object>> docsForTarget,
                              String apiBase, boolean canWrite) {
        StringBuilder sb = new StringBuilder();
        sb.append("<div class=\"kpi-links\">");
        for (int i = 0; i < periods.size(); i++) {
            String period = periods.get(i);
            Map<String, Object> doc = docsForTarget == null ? null : docsForTarget.get(i);
            if (doc != null) {
                appendFilledPill(sb, targetName, i, period, doc, apiBase, canWrite);
            } else {
                appendEmptyPill(sb, targetName, i, period, canWrite);
            }
        }
        sb.append("</div>");
        return sb.toString();
    }

    private void appendFilledPill(StringBuilder sb, String targetName, int periodIndex, String period,
                                   Map<String, Object> doc, String apiBase, boolean canWrite) {
        Object docId = doc.get("doc_id");
        String docName = String.valueOf(doc.get("doc_name"));
        sb.append("<span class=\"kpi-pill-wrap\">");
        // Tanpa &dl=1 dan tanpa target="_blank": klik membuka viewer di halaman
        // yang sama (kpi-viewer.js). href tetap menunjuk endpoint berkas supaya
        // pill masih berfungsi kalau JavaScript mati.
        sb.append("<a class=\"kpi-pill\" data-kpi-preview href=\"")
                .append(apiBase).append("/file?id=").append(docId).append("\" ")
                .append("data-doc-id=\"").append(docId).append("\" ")
                .append("data-target-name=\"").append(esc(targetName)).append("\" ")
                .append("data-period-index=\"").append(periodIndex).append("\" ")
                .append("data-period=\"").append(esc(period)).append("\" ")
                .append("title=\"").append(esc(docName)).append("\">");
        sb.append(PILL_ICON_SVG);
        sb.append("<span class=\"lbl\">").append(esc(period)).append("</span>");
        sb.append("</a>");
        // Tombol hapus hanya untuk target yang jadi tanggung jawab user (atau
        // admin). Keputusannya diambil di server dari KPI_ACL_TARGET_T --
        // controller mengulang cek yang sama, jadi menyembunyikan tombol tidak
        // pernah menjadi satu-satunya penjaga.
        if (canWrite) {
            sb.append("<button type=\"button\" class=\"kpi-del-btn\" data-doc-id=\"").append(docId)
                    .append("\" title=\"Hapus dokumen\" aria-label=\"Hapus dokumen\">");
            sb.append(TRASH_ICON_SVG);
            sb.append("</button>");
        }
        sb.append("</span>");
    }

    private void appendEmptyPill(StringBuilder sb, String targetName, int periodIndex, String period,
                                  boolean canWrite) {
        // SELALU <button> dengan isi yang sama, apa pun izinnya. Sebelumnya tag
        // DAN isinya berganti menurut hak akses (<span>, tanpa teks "Upload"),
        // sehingga tinggi dan lebar baris berbeda antar akun untuk data yang
        // sama. Sekarang bentuknya identik dan hanya afordansinya yang mati --
        // dan disabled adalah sinyal yang dibaca screen reader, sedangkan
        // pergantian tag diam-diam tidak.
        sb.append("<button type=\"button\" class=\"kpi-pill is-empty\" ");
        if (!canWrite) {
            sb.append("disabled title=\"Anda tidak menangani unit kerja ini\" ");
        }
        sb.append("data-target-name=\"").append(esc(targetName)).append("\" ")
                .append("data-period-index=\"").append(periodIndex).append("\" ")
                .append("data-period-label=\"").append(esc(period)).append("\">");
        sb.append("<span class=\"lbl\">").append(esc(period)).append("</span>");
        // Hint "Upload" cuma untuk yang benar-benar bisa mengunggah -- kalau
        // tidak, dulu span-nya tetap dirender lalu disembunyikan lewat CSS
        // visibility:hidden, yang tetap memakan lebar (celah kosong di kanan
        // tombol). canWrite=false di sini berarti tombolnya disabled juga
        // (lihat di atas), jadi tidak ada afordansi yang perlu diberi ruang.
        if (canWrite) {
            sb.append(" <span class=\"up-ic\">&uarr; Upload</span>");
        }
        sb.append("</button>");
    }

    private static String esc(String s) {
        return s == null ? "" : HtmlUtils.htmlEscape(s, "UTF-8");
    }
}
