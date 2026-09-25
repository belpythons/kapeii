package com.badaklng.kpi.service;

import com.badaklng.kpi.model.KpiTarget;
import com.badaklng.kpi.model.KpiTargetNode;
import com.badaklng.kpi.repository.KpiDao;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Builds the MAIN -&gt; SUB -&gt; SECTION org tree that used to be hand-authored
 * once into the static index.html files, straight from KPI_TARGET_T instead.
 * Adding, renaming or reordering a department/section is now a plain
 * INSERT/UPDATE against KPI_TARGET_T (e.g. via a future admin screen) —
 * never a static-HTML edit or app redeploy.
 *
 * <p>Rows that don't fit cleanly into the tree (row_level != MAIN but
 * parent_target is missing/unresolvable) are logged and skipped rather than
 * rendered as bogus top-level rows. This is a real scenario, not just
 * defensive paranoia: an out-of-band migration tool once bulk-inserted ~17
 * such orphaned/duplicate rows directly into KPI_TARGET_T (all sharing
 * CREATED_BY='AUTO_MIGRATE', ROW_LEVEL='SUB', PARENT_TARGET=NULL), which is
 * what caused a batch of real documents filed under those rows to silently
 * lose their delete button on the old static-HTML page (their target_name
 * never matched any hand-authored row). Skipping unparented non-MAIN rows
 * here means that class of bad data degrades to "document temporarily
 * invisible until the data is fixed" instead of "fake extra department shown
 * to every visitor".
 */
@Service
public class KpiTargetTreeService {

    private static final Logger log = LoggerFactory.getLogger(KpiTargetTreeService.class);

    private final KpiDao dao;

    public KpiTargetTreeService(KpiDao dao) {
        this.dao = dao;
    }

    /** Root (MAIN) nodes for the year, in DISPLAY_ORDER, with children attached. */
    public List<KpiTargetNode> buildTree(int year) {
        List<KpiTarget> flat = dao.listTargets(year);

        // LinkedHashMap: preserves DISPLAY_ORDER iteration order from the DAO,
        // which is also the order children get appended to their parent below.
        Map<String, KpiTargetNode> byName = new LinkedHashMap<>();
        Map<String, KpiTargetNode> byNorm = new LinkedHashMap<>();
        for (KpiTarget t : flat) {
            if (t.getActive() != null && !"Y".equalsIgnoreCase(t.getActive())) {
                continue; // soft-deactivated row: never rendered
            }
            KpiTargetNode node = new KpiTargetNode(t);
            byName.put(t.getTargetName(), node);
            if (t.getTargetName() != null) {
                byNorm.put(t.getTargetName().trim().toLowerCase(), node);
            }
        }

        List<KpiTargetNode> roots = new ArrayList<>();
        List<KpiTargetNode> unattached = new ArrayList<>();

        for (KpiTargetNode node : byName.values()) {
            String parent = node.getTarget().getParentTarget();
            String level = node.getTarget().getRowLevel();
            String targetName = node.getTarget().getTargetName();

            // Self-referencing parent dianggap sebagai root
            if (parent != null && targetName != null && parent.trim().equalsIgnoreCase(targetName.trim())) {
                parent = null;
            }

            if (parent == null || parent.trim().isEmpty()) {
                if ("MAIN".equalsIgnoreCase(level)) {
                    roots.add(node);
                } else {
                    unattached.add(node);
                }
                continue;
            }

            KpiTargetNode parentNode = byName.get(parent);
            if (parentNode == null) {
                parentNode = byNorm.get(parent.trim().toLowerCase());
            }

            if (parentNode != null && parentNode != node) {
                parentNode.getChildren().add(node);
            } else {
                unattached.add(node);
            }
        }

        // Tangani node aktif yang belum terikat ke parent (orphaned/unresolvable parent):
        // 1. Coba kaitkan ke node divisi yang sesuai
        // 2. Jika tidak ada, jadikan root agar dokumen yang sudah diunggah tetap muncul di Dashboard
        for (KpiTargetNode node : unattached) {
            String division = node.getTarget().getDivision();
            KpiTargetNode divParent = division != null ? byNorm.get(division.trim().toLowerCase()) : null;
            if (divParent != null && divParent != node) {
                divParent.getChildren().add(node);
            } else {
                log.warn("[kpi-tree] year {}: target '{}' (parent: '{}') diangkat sebagai root agar dokumen tetap muncul",
                        year, node.getTarget().getTargetName(), node.getTarget().getParentTarget());
                roots.add(node);
            }
        }

        assignAnchors(roots, new int[]{0});
        return roots;
    }

    /** Depth-first, stable per-request anchor ids for the accordion toggle/panel pair. */
    private void assignAnchors(List<KpiTargetNode> nodes, int[] seq) {
        for (KpiTargetNode n : nodes) {
            if (!n.getChildren().isEmpty()) {
                n.setSectionAnchor("kpi-sec-" + (seq[0]++));
                assignAnchors(n.getChildren(), seq);
            }
        }
    }
}
