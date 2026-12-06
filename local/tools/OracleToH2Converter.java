import java.io.InputStream;
import java.sql.Blob;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * One-time converter: copies all 21 KPI/Platform tables + BLOBs from
 * temporary Docker Oracle XE 11g (BADAK_UTIL) into a local file-based H2
 * database (MODE=Oracle), verifies 1:1 row counts & BLOB byte totals,
 * syncs sequences, and applies H2 views/migrations/demo seeders.
 */
public class OracleToH2Converter {

    private static final String[] TABLES_IN_ORDER = {
        "APP_PARAMETER",
        "APP_CAT",
        "APP_ROLE",
        "APP_PAGE",
        "APP_MENU",
        "APP_ROLE_PAGE",
        "APP_ROLE_MENU",
        "APP_USER",
        "APP_USER_ROLE",
        "APP_FILE",
        "APP_AUDIT",
        "KPI_YEAR_T",
        "KPI_TARGET_T",
        "KPI_ACL_USER_T",
        "KPI_ACL_TARGET_T",
        "KPI_HR_EMPLOYEE_T",
        "KPI_POSITION_ACL_T",
        "KPI_DOC_T",
        "KPI_DOC_HISTORY_T",
        "KPI_AUDIT_LOG_T",
        "KPI_SCHEMA_HISTORY"
    };

    public static void main(String[] args) throws Exception {
        String oraUrl  = prop("ora.url",  "jdbc:oracle:thin:@//localhost:15211/XE");
        String oraUser = prop("ora.user", "BADAK_UTIL");
        String oraPass = prop("ora.pass", "Badak2026");

        String h2Path  = prop("h2.path",  "./local/data/kpi");
        String sqlDir  = prop("sql.dir",  "./local/sql-h2");
        String h2Url   = "jdbc:h2:file:" + h2Path + ";MODE=Oracle;DATABASE_TO_UPPER=TRUE;DEFAULT_NULL_ORDERING=HIGH";

        System.out.println("=== Oracle -> H2 Converter ===");
        System.out.println("Oracle: " + oraUrl + " (" + oraUser + ")");
        System.out.println("H2:     " + h2Url);

        try (Connection ora = DriverManager.getConnection(oraUrl, oraUser, oraPass);
             Connection h2  = DriverManager.getConnection(h2Url, "sa", "")) {

            h2.setAutoCommit(false);

            System.out.println("\n[1/5] Creating H2 schema...");
            runScript(h2, sqlDir + "/01_h2_schema.sql");
            h2.commit();

            System.out.println("[2/5] Copying 21 tables from Oracle to H2...");
            for (String table : TABLES_IN_ORDER) {
                copyTable(ora, h2, table);
            }

            System.out.println("[3/5] Syncing sequences...");
            syncSequence(ora, h2, "SEQ_KPI_DOC",         "KPI_DOC_T",         "DOC_ID",  1000);
            syncSequence(ora, h2, "SEQ_KPI_DOC_HISTORY", "KPI_DOC_HISTORY_T", "HIST_ID", 1000);
            syncSequence(ora, h2, "SEQ_KPI_AUDIT_LOG",   "KPI_AUDIT_LOG_T",   "LOG_ID",  1000);
            syncSequence(ora, h2, "SEQ_APP_JOB",         "APP_JOB",           "JOB_ID",  1);
            restartSequence(h2, "SEQ_APP_PAGE", 200);
            restartSequence(h2, "SEQ_APP_MENU", 200);
            restartSequence(h2, "SEQ_APP_ROLE", 200);
            restartSequence(h2, "SEQ_KPI_PIC_REQ", 100);
            h2.commit();

            System.out.println("[4/5] Verifying row counts and BLOB byte totals...");
            boolean ok = verify(ora, h2);
            if (!ok) {
                System.err.println("VERIFICATION FAILED! Aborting.");
                System.exit(1);
            }

            System.out.println("[5/5] Applying H2 views, migrations (01-17), and demo seeder...");
            runScript(h2, sqlDir + "/02_h2_views_and_migrations.sql");
            runScript(h2, sqlDir + "/03_h2_demo_seeder.sql");
            h2.commit();

            try (Statement st = h2.createStatement()) {
                st.execute("SHUTDOWN COMPACT");
            }
            System.out.println("\nSUCCESS! H2 database ready at: " + h2Path + ".mv.db");
        }
    }

    private static void runScript(Connection h2, String path) throws Exception {
        String norm = path.replace("\\", "/");
        try (Statement st = h2.createStatement()) {
            st.execute("RUNSCRIPT FROM '" + norm + "' CHARSET 'UTF-8'");
        }
    }

    private static void copyTable(Connection ora, Connection h2, String table) throws Exception {
        try (Statement h2Del = h2.createStatement()) {
            h2Del.execute("DELETE FROM " + table);
        }

        String selectSql = "SELECT * FROM " + table;
        try (Statement st = ora.createStatement();
             ResultSet rs = st.executeQuery(selectSql)) {
            st.setFetchSize(200);
            ResultSetMetaData meta = rs.getMetaData();
            int cols = meta.getColumnCount();

            StringBuilder colNames = new StringBuilder();
            StringBuilder placeholders = new StringBuilder();
            for (int c = 1; c <= cols; c++) {
                if (c > 1) {
                    colNames.append(", ");
                    placeholders.append(", ");
                }
                colNames.append(meta.getColumnName(c));
                placeholders.append("?");
            }

            String insertSql = "INSERT INTO " + table + " (" + colNames + ") VALUES (" + placeholders + ")";
            long count = 0;
            boolean hasLob = false;
            for (int c = 1; c <= cols; c++) {
                int t = meta.getColumnType(c);
                if (t == Types.BLOB || t == Types.CLOB || t == Types.LONGVARBINARY) {
                    hasLob = true;
                    break;
                }
            }

            try (PreparedStatement ps = h2.prepareStatement(insertSql)) {
                while (rs.next()) {
                    for (int c = 1; c <= cols; c++) {
                        int type = meta.getColumnType(c);
                        if (type == Types.BLOB || type == Types.LONGVARBINARY) {
                            Blob b = rs.getBlob(c);
                            if (b == null) {
                                ps.setNull(c, Types.BLOB);
                            } else {
                                byte[] bytes = b.getBytes(1, (int) b.length());
                                ps.setBytes(c, bytes);
                                b.free();
                            }
                        } else if (type == Types.TIMESTAMP || type == Types.TIMESTAMP_WITH_TIMEZONE || type == Types.DATE) {
                            java.sql.Timestamp ts = rs.getTimestamp(c);
                            if (ts == null) {
                                ps.setNull(c, Types.TIMESTAMP);
                            } else {
                                ps.setTimestamp(c, ts);
                            }
                        } else if (type == Types.NUMERIC || type == Types.DECIMAL || type == Types.INTEGER || type == Types.BIGINT || type == Types.SMALLINT) {
                            java.math.BigDecimal bd = rs.getBigDecimal(c);
                            if (bd == null) {
                                ps.setNull(c, Types.NUMERIC);
                            } else {
                                ps.setBigDecimal(c, bd);
                            }
                        } else {
                            String s = rs.getString(c);
                            if (s == null) {
                                ps.setNull(c, Types.VARCHAR);
                            } else {
                                ps.setString(c, s);
                            }
                        }
                    }
                    if (hasLob) {
                        ps.executeUpdate();
                        if (++count % 25 == 0) {
                            h2.commit();
                        }
                    } else {
                        ps.addBatch();
                        if (++count % 500 == 0) {
                            ps.executeBatch();
                            h2.commit();
                        }
                    }
                }
                if (!hasLob && count % 500 != 0) {
                    ps.executeBatch();
                }
                h2.commit();
            }
            System.out.printf("  - %-22s : %d rows%n", table, count);
        }
    }

    private static void syncSequence(Connection ora, Connection h2, String seqName, String table, String pkCol, long minVal) throws Exception {
        long next = minVal;
        try (Statement st = h2.createStatement();
             ResultSet rs = st.executeQuery("SELECT COALESCE(MAX(" + pkCol + "), 0) + 1 FROM " + table)) {
            if (rs.next()) {
                next = Math.max(minVal, rs.getLong(1));
            }
        }
        try (Statement st = ora.createStatement();
             ResultSet rs = st.executeQuery("SELECT LAST_NUMBER FROM USER_SEQUENCES WHERE SEQUENCE_NAME = '" + seqName + "'")) {
            if (rs.next()) {
                next = Math.max(next, rs.getLong(1));
            }
        } catch (Exception ignored) {}
        restartSequence(h2, seqName, next);
    }

    private static void restartSequence(Connection h2, String seqName, long nextVal) throws Exception {
        try (Statement st = h2.createStatement()) {
            st.execute("ALTER SEQUENCE " + seqName + " RESTART WITH " + nextVal);
        }
    }

    private static boolean verify(Connection ora, Connection h2) throws Exception {
        boolean allOk = true;
        for (String table : TABLES_IN_ORDER) {
            long oraCnt = countRows(ora, table);
            long h2Cnt  = countRows(h2, table);
            String mark = (oraCnt == h2Cnt) ? "OK" : "MISMATCH";
            if (oraCnt != h2Cnt) allOk = false;
            System.out.printf("  %-22s Oracle=%-6d H2=%-6d [%s]%n", table, oraCnt, h2Cnt, mark);
        }
        allOk &= verifyBlobSum(ora, h2, "APP_FILE",          "FILE_DATA");
        allOk &= verifyBlobSum(ora, h2, "KPI_DOC_HISTORY_T", "DOC_FILE");
        allOk &= verifyBlobSum(ora, h2, "KPI_DOC_T",         "DOC_FILE");
        return allOk;
    }

    private static boolean verifyBlobSum(Connection ora, Connection h2, String table, String col) throws Exception {
        long oraBytes = sumOracleBlob(ora, table, col);
        long h2Bytes  = sumH2Blob(h2, table, col);
        boolean ok = (oraBytes == h2Bytes);
        System.out.printf("  BLOB %-17s Oracle=%-12d H2=%-12d [%s]%n", table + "." + col, oraBytes, h2Bytes, ok ? "OK" : "MISMATCH");
        return ok;
    }

    private static long countRows(Connection c, String table) throws Exception {
        try (Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM " + table)) {
            return rs.next() ? rs.getLong(1) : -1;
        }
    }

    private static long sumOracleBlob(Connection c, String table, String col) throws Exception {
        try (Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT COALESCE(SUM(DBMS_LOB.GETLENGTH(" + col + ")), 0) FROM " + table)) {
            return rs.next() ? rs.getLong(1) : -1;
        }
    }

    private static long sumH2Blob(Connection c, String table, String col) throws Exception {
        try (Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT COALESCE(SUM(OCTET_LENGTH(" + col + ")), 0) FROM " + table)) {
            return rs.next() ? rs.getLong(1) : -1;
        }
    }

    private static String prop(String key, String def) {
        String v = System.getProperty(key);
        return (v == null || v.trim().isEmpty()) ? def : v.trim();
    }
}
