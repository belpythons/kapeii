// ============================================================================
// SyncElprd.java — menyalin schema DAN data dari BADAK_UTIL@10.10.1.187/XE
// (Oracle 11g XE, data produksi portal 8117 asli) ke kpi@ellprd.badaklng.com/
// ELLPRD (produksi). Adaptasi LANGSUNG dari sql/SyncElldev.java yang sudah
// terbukti (dipakai sekali untuk cutover ke ELLDEV, 3 Sept 2026) -- mekanisme
// TIDAK diubah sama sekali, cuma nama berkas generated + komentar yang
// disesuaikan supaya tidak menimpa arsip 11_elldev_schema.sql/13_elldev_fk.sql.
//
// PERINGATAN -- BELUM PERNAH DIJALANKAN/DIUJI:
//   - ellprd.badaklng.com TIDAK terjangkau dari workstation development biasa
//     (DNS tidak resolve) -- hanya jaringan/VPN dengan akses produksi yang
//     bisa menjalankan ini. Jalankan dry-run dulu WAJIB sebelum --yes.
//   - application-prod.properties memakai bentuk SID (host:port:SID), beda
//     dari ELLDEV yang service-name (//host:port/service). Cek dulu bentuk
//     mana yang benar-benar didukung ELLPRD -- kalau server itu memang
//     Oracle SID-based, DST_URL di bawah harus ikut bentuk SID, bukan
//     //host:port/service seperti contoh ELLDEV.
//   - Ini cutover data PRODUKSI sungguhan. Jalankan dari jaringan yang
//     menjangkau KEDUA host (BADAK_UTIL@XE dan ELLPRD sekaligus), idealnya
//     lewat DBA/change-control, bukan otomatis tanpa pengawasan.
//
// Dijalankan langsung tanpa build (single-file source launcher JDK 11+):
//
//   $OJ = "$env:USERPROFILE\.m2\repository\com\oracle\database\jdbc\ojdbc11\23.5.0.24.07\ojdbc11-23.5.0.24.07.jar"
//   $env:SRC_URL="jdbc:oracle:thin:@//10.10.1.187:1521/XE"
//   $env:SRC_USER="BADAK_UTIL"; $env:SRC_PW="<password>"
//   $env:DST_URL="jdbc:oracle:thin:@ellprd.badaklng.com:1521:ELLPRD"   # cek bentuk SID vs service-name dulu!
//   $env:DST_USER="kpi";        $env:DST_PW="<password>"
//   java -cp $OJ -Duser.timezone=UTC -Doracle.jdbc.timezoneAsRegion=false sql\SyncElprd.java
//        -> dry-run, tidak mengubah apa pun
//   java -cp $OJ ... sql\SyncElprd.java --yes
//        -> jalankan sungguhan
//
// Kredensial dibaca dari env var, TIDAK disimpan di repo:
//   SRC_URL SRC_USER SRC_PW   DST_URL DST_USER DST_PW
//
// KENAPA JDBC, bukan dblink atau Data Pump (alasan sama seperti ELLDEV):
//   - user `kpi` kemungkinan besar juga tidak punya privilege CREATE DATABASE LINK
//   - tidak ada sqlplus/sqlcl/expdp yang terjamin tersedia
//   - hanya workstation yang menjangkau kedua host bisa menjalankan ini
//
// Aman diulang: tahap DROP+CREATE membangun ulang dari nol, dan penyalinan
// tabel LOB melewati baris yang PK-nya sudah ada di tujuan (lanjut, bukan
// mulai ulang, kalau koneksi putus di tengah ~2,5 GB).
//
// TIDAK menyentuh VIEW. Kalau ELLPRD juga punya view HR serupa ELLDEV
// (APP_PERSON, APP_ORGANIZATION, APP_EMP_*, APP_POSITION_*) yang namanya
// kebetulan berawalan APP_, filter DROP di bawah sengaja dibatasi ke
// user_tables, bukan user_objects, supaya view itu tidak ikut terhapus.
// ============================================================================

import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Blob;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class SyncElprd {

    static Connection src, dst;
    static boolean go;                       // --yes  => benar-benar mengubah
    static final Path SQL_DIR = Paths.get("sql");
    static final char SEP = 1;  // pemisah kunci gabungan

    // Tabel ber-BLOB: disalin belakangan, baris-per-baris, resumable.
    static final Set<String> LOB_TABLES =
            new LinkedHashSet<>(Arrays.asList("APP_FILE", "KPI_DOC_T", "KPI_DOC_HISTORY_T"));

    public static void main(String[] args) throws Exception {
        go = Arrays.asList(args).contains("--yes");

        src = open("SRC");
        dst = open("DST");
        src.setAutoCommit(true);
        dst.setAutoCommit(false);

        banner();
        setTransformParams();

        List<String> srcTables = strings(src, listOf("table_name", "user_tables"));
        List<String> srcSeqs = strings(src, "select sequence_name from user_sequences "
                + "where substr(sequence_name,1,8) in ('SEQ_APP_','SEQ_KPI_') order by 1");
        List<String> srcIdx = strings(src,
                "select i.index_name from user_indexes i "
                        + "where substr(i.table_name,1,4) in ('APP_','KPI_') and i.index_type <> 'LOB' "
                        + "and not exists (select 1 from user_constraints c "
                        + "where c.index_name = i.index_name and c.constraint_type in ('P','U')) "
                        + "order by 1");
        List<String> srcFks = strings(src,
                "select constraint_name from user_constraints "
                        + "where constraint_type='R' and substr(table_name,1,4) in ('APP_','KPI_') order by 1");

        List<String> dstTables = strings(dst, listOf("table_name", "user_tables"));
        List<String> dstSeqs = strings(dst, "select sequence_name from user_sequences "
                + "where substr(sequence_name,1,8) in ('SEQ_APP_','SEQ_KPI_') order by 1");
        List<String> dstViews = strings(dst, "select view_name from user_views order by 1");

        System.out.println();
        System.out.println("=== RENCANA ===");
        System.out.println("  sumber         : " + srcTables.size() + " tabel, " + srcSeqs.size()
                + " sequence, " + srcIdx.size() + " index, " + srcFks.size() + " FK");
        System.out.println("  DROP di tujuan : " + dstTables.size() + " tabel, " + dstSeqs.size() + " sequence");
        System.out.println("  view di tujuan : " + dstViews.size() + " -- TIDAK di-drop, hanya di-compile ulang");

        // Berkas DDL ditulis di kedua mode: dry-run jadi bisa diperiksa dulu.
        // Nama berkas SENGAJA beda dari SyncElldev.java (11_elldev_*/13_elldev_*)
        // supaya tidak menimpa arsip migrasi ELLDEV yang sudah ada.
        String schemaDdl = buildSchemaDdl(srcSeqs, srcTables, srcIdx);
        String fkDdl = buildFkDdl(srcFks);
        write("21_ellprd_schema.sql", schemaDdl);
        write("23_ellprd_fk.sql", fkDdl);
        write("ellprd_views_backup.sql", backupViews(dstViews));

        if (!go) {
            System.out.println();
            System.out.println("=== DRY-RUN. Tidak ada yang diubah. ===");
            System.out.println("Periksa sql/21_ellprd_schema.sql dan sql/23_ellprd_fk.sql,");
            System.out.println("lalu ulangi dengan --yes.");
            return;
        }

        drop(dstTables, dstSeqs);
        create("CREATE schema", schemaDdl);
        copyPlain(srcTables);
        copyLobs();
        create("FK", fkDdl);
        syncSequences(srcSeqs);
        recompileViews(dstViews);

        System.exit(verify(srcTables) ? 0 : 1);
    }

    // --- koneksi -----------------------------------------------------------

    static Connection open(String prefix) throws SQLException {
        return DriverManager.getConnection(env(prefix + "_URL"), env(prefix + "_USER"), env(prefix + "_PW"));
    }

    static String env(String k) {
        String v = System.getenv(k);
        if (v == null || v.isEmpty()) throw new IllegalStateException("env var " + k + " belum diisi");
        return v;
    }

    static void banner() throws SQLException {
        System.out.println("SUMBER : " + one(src));
        System.out.println("TUJUAN : " + one(dst));
    }

    static String one(Connection c) throws SQLException {
        try (Statement s = c.createStatement();
             ResultSet r = s.executeQuery("select user||' @ '||sys_context('USERENV','DB_NAME')"
                     + "||'  ('||(select banner from v$version where rownum=1)||')' from dual")) {
            r.next();
            return r.getString(1);
        }
    }

    static String listOf(String col, String tab) {
        return "select " + col + " from " + tab + " where substr(" + col + ",1,4) in ('APP_','KPI_') order by 1";
    }

    // --- DDL ---------------------------------------------------------------

    static void setTransformParams() throws SQLException {
        // EMIT_SCHEMA=FALSE: tanpa ini setiap objek keluar sebagai
        // "BADAK_UTIL"."APP_FILE" dan gagal dibuat sebagai user kpi.
        // Tablespace/storage dibuang: tujuan punya KPI_DATA/KPI_LOB sendiri.
        // CONSTRAINTS_AS_ALTER=FALSE supaya PK/UK/CHECK ikut inline -- tiap
        // GET_DDL jadi TEPAT SATU statement, tidak perlu memecah CLOB.
        // REF_CONSTRAINTS=FALSE: FK dipasang terpisah setelah data masuk.
        String p = "dbms_metadata.set_transform_param(dbms_metadata.session_transform,";
        try (Statement s = src.createStatement()) {
            s.execute("begin "
                    + p + "'EMIT_SCHEMA',false);"
                    + p + "'SEGMENT_ATTRIBUTES',false);"
                    + p + "'STORAGE',false);"
                    + p + "'TABLESPACE',false);"
                    + p + "'REF_CONSTRAINTS',false);"
                    + p + "'CONSTRAINTS',true);"
                    + p + "'CONSTRAINTS_AS_ALTER',false);"
                    + p + "'SQLTERMINATOR',false);"
                    + p + "'PRETTY',true);"
                    + "end;");
        }
    }

    static String getDdl(Connection c, String type, String name) throws SQLException {
        try (PreparedStatement p = c.prepareStatement("select dbms_metadata.get_ddl(?,?) from dual")) {
            p.setString(1, type);
            p.setString(2, name);
            try (ResultSet r = p.executeQuery()) {
                r.next();
                String d = r.getString(1).trim();
                while (d.endsWith(";") || d.endsWith("/")) d = d.substring(0, d.length() - 1).trim();
                return d;
            }
        }
    }

    static String buildSchemaDdl(List<String> seqs, List<String> tabs, List<String> idx) throws SQLException {
        StringBuilder b = new StringBuilder();
        b.append("-- GENERATED oleh sql/SyncElprd.java dari BADAK_UTIL@10.10.1.187/XE.\n");
        b.append("-- Jangan disunting tangan; perbaiki generatornya lalu jalankan ulang.\n\n");
        for (String s : seqs) b.append(getDdl(src, "SEQUENCE", s)).append("\n;\n\n");
        for (String t : tabs) b.append(getDdl(src, "TABLE", t)).append("\n;\n\n");
        for (String i : idx) b.append(getDdl(src, "INDEX", i)).append("\n;\n\n");
        return b.toString();
    }

    static String buildFkDdl(List<String> fks) throws SQLException {
        StringBuilder b = new StringBuilder();
        b.append("-- GENERATED oleh sql/SyncElprd.java. Dipasang SESUDAH data masuk.\n\n");
        for (String f : fks) b.append(getDdl(src, "REF_CONSTRAINT", f)).append("\n;\n\n");
        return b.toString();
    }

    static String backupViews(List<String> views) throws SQLException {
        StringBuilder b = new StringBuilder();
        b.append("-- Cadangan DDL view kpi@ELLPRD sebelum sinkronisasi.\n");
        b.append("-- View TIDAK di-drop oleh SyncElprd; berkas ini jaring pengaman saja.\n\n");
        for (String v : views) {
            try {
                b.append(getDdl(dst, "VIEW", v)).append("\n;\n\n");
            } catch (SQLException e) {
                b.append("-- GAGAL ekstrak ").append(v).append(": ").append(e.getMessage()).append("\n\n");
            }
        }
        return b.toString();
    }

    static void write(String name, String body) throws java.io.IOException {
        Path p = SQL_DIR.resolve(name);
        Files.write(p, body.getBytes(StandardCharsets.UTF_8));
        System.out.println("  tulis " + p);
    }

    // --- DROP / CREATE -----------------------------------------------------

    static void drop(List<String> tables, List<String> seqs) throws SQLException {
        System.out.println();
        System.out.println("=== DROP di tujuan ===");
        try (Statement s = dst.createStatement()) {
            for (String t : tables) {
                s.execute("drop table " + t + " cascade constraints purge");
                System.out.println("  - table " + t);
            }
            for (String q : seqs) {
                s.execute("drop sequence " + q);
                System.out.println("  - sequence " + q);
            }
        }
        dst.commit();
    }

    static void create(String label, String script) throws SQLException {
        System.out.println();
        System.out.println("=== " + label + " ===");
        int n = 0;
        try (Statement s = dst.createStatement()) {
            for (String stmt : script.split("\n;\n")) {
                String d = stripComments(stmt);
                if (d.isEmpty()) continue;
                try {
                    s.execute(d);
                    n++;
                } catch (SQLException e) {
                    System.out.println();
                    System.out.println("!!! GAGAL:");
                    System.out.println(d);
                    System.out.println("--> " + e.getMessage());
                    throw e;
                }
            }
        }
        dst.commit();
        System.out.println("  " + n + " statement OK");
    }

    static String stripComments(String s) {
        StringBuilder b = new StringBuilder();
        for (String line : s.split("\n")) if (!line.trim().startsWith("--")) b.append(line).append('\n');
        return b.toString().trim();
    }

    // --- salin data --------------------------------------------------------

    static void copyPlain(List<String> tables) throws SQLException {
        System.out.println();
        System.out.println("=== Salin data (tabel tanpa BLOB) ===");
        for (String t : tables) if (!LOB_TABLES.contains(t)) copy(t, 500, false);
    }

    static void copyLobs() throws SQLException {
        System.out.println();
        System.out.println("=== Salin data (tabel BLOB, ~2,5 GB) ===");
        for (String t : LOB_TABLES) copy(t, 10, true);
    }

    /** Menyalin satu tabel. commit tiap commitEvery baris; kalau resume, lewati PK yang sudah ada. */
    static void copy(String table, int commitEvery, boolean resume) throws SQLException {
        List<String> cols = strings(src,
                "select column_name from user_tab_columns where table_name='" + table + "' order by column_id");
        String colList = String.join(",", cols);
        StringBuilder marks = new StringBuilder("?");
        for (int i = 1; i < cols.size(); i++) marks.append(",?");

        // Resume: kunci baris yang sudah ada di tujuan (hanya untuk tabel LOB).
        List<String> pk = resume ? pkColumns(table) : Collections.<String>emptyList();
        Set<String> done = new HashSet<>();
        List<Integer> pkIdx = new ArrayList<>();
        if (!pk.isEmpty()) {
            try (Statement s = dst.createStatement();
                 ResultSet r = s.executeQuery("select " + String.join(",", pk) + " from " + table)) {
                while (r.next()) {
                    StringBuilder k = new StringBuilder();
                    for (int i = 1; i <= pk.size(); i++) k.append(r.getString(i)).append(SEP);
                    done.add(k.toString());
                }
            }
            if (!done.isEmpty()) System.out.println("  " + table + ": " + done.size() + " baris sudah ada, dilanjutkan");
            for (String c : pk) pkIdx.add(cols.indexOf(c) + 1);
        }

        long rows = 0, bytes = 0, skipped = 0;
        boolean batched = commitEvery > 100;
        try (Statement ss = src.createStatement();
             PreparedStatement ps = dst.prepareStatement(
                     "insert into " + table + " (" + colList + ") values (" + marks + ")")) {
            ss.setFetchSize(batched ? 1000 : 20);
            try (ResultSet rs = ss.executeQuery("select " + colList + " from " + table)) {
                ResultSetMetaData md = rs.getMetaData();
                while (rs.next()) {
                    if (!pkIdx.isEmpty()) {
                        StringBuilder k = new StringBuilder();
                        for (int i : pkIdx) k.append(rs.getString(i)).append(SEP);
                        if (done.contains(k.toString())) { skipped++; continue; }
                    }
                    for (int i = 1; i <= cols.size(); i++) bytes += bind(rs, ps, i, md.getColumnType(i));
                    rows++;
                    if (batched) {
                        ps.addBatch();
                        if (rows % commitEvery == 0) { ps.executeBatch(); dst.commit(); }
                    } else {
                        ps.executeUpdate();
                        if (rows % commitEvery == 0) {
                            dst.commit();
                            System.out.printf("    %s %d baris, %.0f MB%n", table, rows, bytes / 1048576.0);
                        }
                    }
                }
                if (batched && rows % commitEvery != 0) ps.executeBatch();
                dst.commit();
            }
        }
        System.out.printf("  %-22s %6d baris%s%s%n", table, rows,
                bytes > 0 ? String.format(" / %.0f MB", bytes / 1048576.0) : "",
                skipped > 0 ? " (" + skipped + " dilewati)" : "");
    }

    static List<String> pkColumns(String table) throws SQLException {
        return strings(src, "select cc.column_name from user_constraints c "
                + "join user_cons_columns cc on cc.constraint_name=c.constraint_name "
                + "where c.table_name='" + table + "' and c.constraint_type='P' order by cc.position");
    }

    /** Memindah satu kolom; mengembalikan perkiraan byte LOB yang mengalir. */
    static long bind(ResultSet rs, PreparedStatement ps, int i, int type) throws SQLException {
        switch (type) {
            case Types.BLOB: {
                // Streaming: 2 GB tidak boleh mampir ke heap.
                Blob b = rs.getBlob(i);
                if (b == null || rs.wasNull()) { ps.setNull(i, Types.BLOB); return 0; }
                long len = b.length();
                InputStream in = b.getBinaryStream();
                ps.setBinaryStream(i, in, len);
                return len;
            }
            case Types.CLOB:
            case Types.NCLOB: {
                String v = rs.getString(i);
                if (v == null) ps.setNull(i, Types.CLOB); else ps.setString(i, v);
                return v == null ? 0 : v.length();
            }
            case Types.TIMESTAMP:
            case Types.TIMESTAMP_WITH_TIMEZONE:
            case Types.DATE:
            case Types.TIME: {
                Timestamp v = rs.getTimestamp(i);
                if (v == null) ps.setNull(i, Types.TIMESTAMP); else ps.setTimestamp(i, v);
                return 0;
            }
            case Types.NUMERIC:
            case Types.DECIMAL:
            case Types.BIGINT:
            case Types.INTEGER:
            case Types.SMALLINT:
            case Types.TINYINT: {
                BigDecimal v = rs.getBigDecimal(i);
                if (v == null) ps.setNull(i, Types.NUMERIC); else ps.setBigDecimal(i, v);
                return 0;
            }
            case Types.DOUBLE:
            case Types.FLOAT:
            case Types.REAL: {
                double v = rs.getDouble(i);
                if (rs.wasNull()) ps.setNull(i, Types.DOUBLE); else ps.setDouble(i, v);
                return 0;
            }
            default: {
                String v = rs.getString(i);
                if (v == null) ps.setNull(i, Types.VARCHAR); else ps.setString(i, v);
                return 0;
            }
        }
    }

    // --- sequence / view ---------------------------------------------------

    static void syncSequences(List<String> seqs) throws SQLException {
        // Diselaraskan dari last_number sumber, bukan MAX(id) tabel: last_number
        // selalu >= nilai terpakai tertinggi, jadi tidak perlu tahu sequence mana
        // memasok kolom mana. Tanpa ini, upload dokumen pertama kena ORA-00001.
        System.out.println();
        System.out.println("=== Sequence ===");
        try (Statement s = dst.createStatement()) {
            for (String q : seqs) {
                long last, inc;
                try (PreparedStatement p = src.prepareStatement(
                        "select last_number, increment_by from user_sequences where sequence_name=?")) {
                    p.setString(1, q);
                    try (ResultSet r = p.executeQuery()) {
                        if (!r.next()) continue;
                        last = r.getLong(1);
                        inc = r.getLong(2);
                    }
                }
                try { s.execute("drop sequence " + q); } catch (SQLException ignored) { /* belum ada */ }
                s.execute("create sequence " + q + " start with " + last + " increment by " + inc + " nocache nocycle");
                System.out.println("  " + q + " -> " + last);
            }
        }
        dst.commit();
    }

    static void recompileViews(List<String> views) throws SQLException {
        System.out.println();
        System.out.println("=== Compile ulang view ===");
        try (Statement s = dst.createStatement()) {
            for (String v : views) {
                try {
                    s.execute("alter view " + v + " compile");
                } catch (SQLException e) {
                    System.out.println("  ! " + v + ": " + e.getMessage());
                }
            }
        }
        for (String v : strings(dst, "select object_type||' '||object_name from user_objects "
                + "where status<>'VALID' order by 1")) System.out.println("  INVALID: " + v);
    }

    // --- verifikasi --------------------------------------------------------

    static boolean verify(List<String> tables) throws SQLException {
        // KpiDao sengaja fail-open: tabel yang gagal tersalin muncul sebagai grid
        // KOSONG tanpa error apa pun. Bagian ini satu-satunya yang membuktikan
        // penyalinan berhasil.
        System.out.println();
        System.out.println("=== VERIFIKASI ===");
        boolean ok = true;

        for (String t : tables) {
            long a = num(src, "select count(*) from " + t);
            long b = num(dst, "select count(*) from " + t);
            if (a != b) {
                System.out.printf("  ! %-22s sumber=%d tujuan=%d%n", t, a, b);
                ok = false;
            }
        }
        System.out.println("  jumlah baris " + (ok ? "cocok semua" : "TIDAK COCOK"));

        String[][] lobs = {{"APP_FILE", "FILE_DATA"}, {"KPI_DOC_T", "DOC_FILE"}, {"KPI_DOC_HISTORY_T", "DOC_FILE"}};
        for (String[] c : lobs) {
            String q = "select nvl(sum(dbms_lob.getlength(" + c[1] + ")),0) from " + c[0];
            long a = num(src, q), b = num(dst, q);
            System.out.printf("  %-22s BLOB sumber=%.1f MB tujuan=%.1f MB %s%n",
                    c[0], a / 1048576.0, b / 1048576.0, a == b ? "OK" : "!! BEDA");
            if (a != b) ok = false;
        }

        long bad = num(dst, "select count(*) from app_file where nvl(dbms_lob.getlength(file_data),-1) <> file_size");
        System.out.println("  APP_FILE panjang BLOB <> FILE_SIZE : " + bad + (bad == 0 ? " OK" : " !!"));
        if (bad != 0) ok = false;

        long inv = num(dst, "select count(*) from user_objects where status<>'VALID'");
        System.out.println("  objek INVALID di tujuan            : " + inv + (inv == 0 ? " OK" : " !!"));
        if (inv != 0) ok = false;

        System.out.println();
        System.out.println(ok ? "=== SELESAI. Semua cocok. ===" : "=== ADA SELISIH. Periksa di atas. ===");
        return ok;
    }

    // --- util --------------------------------------------------------------

    static List<String> strings(Connection c, String q) throws SQLException {
        List<String> out = new ArrayList<>();
        try (Statement s = c.createStatement(); ResultSet r = s.executeQuery(q)) {
            while (r.next()) out.add(r.getString(1));
        }
        return out;
    }

    static long num(Connection c, String q) throws SQLException {
        try (Statement s = c.createStatement(); ResultSet r = s.executeQuery(q)) {
            r.next();
            return r.getLong(1);
        }
    }
}
