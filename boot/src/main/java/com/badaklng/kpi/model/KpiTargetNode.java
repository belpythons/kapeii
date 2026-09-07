package com.badaklng.kpi.model;

import java.util.ArrayList;
import java.util.List;

/**
 * One node of the MAIN -&gt; SUB -&gt; SECTION org tree assembled from
 * KPI_TARGET_T for server-side rendering of the KPI grid.
 *
 * @see com.badaklng.kpi.service.KpiTargetTreeService
 */
public class KpiTargetNode {

    private final KpiTarget target;
    private final List<KpiTargetNode> children = new ArrayList<>();
    private String sectionAnchor;

    public KpiTargetNode(KpiTarget target) {
        this.target = target;
    }

    public KpiTarget getTarget() {
        return target;
    }

    public List<KpiTargetNode> getChildren() {
        return children;
    }

    public boolean isHasChildren() {
        return !children.isEmpty();
    }

    /** DOM id shared by this row's `data-toggle` and its `.kpi-sections` panel `id`.
     *  Only set when {@link #isHasChildren()}; null otherwise. */
    public String getSectionAnchor() {
        return sectionAnchor;
    }

    public void setSectionAnchor(String sectionAnchor) {
        this.sectionAnchor = sectionAnchor;
    }

    /** CSS class matching ROW_LEVEL: is-main / is-sub / is-section. */
    public String getCssLevel() {
        String lvl = target.getRowLevel();
        if ("MAIN".equals(lvl)) {
            return "is-main";
        }
        if ("SUB".equals(lvl)) {
            return "is-sub";
        }
        return "is-section";
    }
}
