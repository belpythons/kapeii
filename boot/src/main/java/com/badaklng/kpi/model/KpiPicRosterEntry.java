package com.badaklng.kpi.model;

import java.util.ArrayList;
import java.util.List;

/** Satu baris roster halaman admin PIC Management: satu PIC + department/section-nya. */
public class KpiPicRosterEntry {

    private final String username;
    private final String displayName;
    private final List<Assignment> assignments = new ArrayList<>();

    public KpiPicRosterEntry(String username, String displayName) {
        this.username = username;
        this.displayName = displayName;
    }

    public String getUsername() {
        return username;
    }

    public String getDisplayName() {
        return displayName;
    }

    public List<Assignment> getAssignments() {
        return assignments;
    }

    public static class Assignment {
        private final String targetName;
        private final String rowLevel;
        private final String division;

        public Assignment(String targetName, String rowLevel, String division) {
            this.targetName = targetName;
            this.rowLevel = rowLevel;
            this.division = division;
        }

        public String getTargetName() {
            return targetName;
        }

        public String getRowLevel() {
            return rowLevel;
        }

        public String getDivision() {
            return division;
        }

        public boolean isSection() {
            return "SECTION".equals(rowLevel);
        }
    }
}
