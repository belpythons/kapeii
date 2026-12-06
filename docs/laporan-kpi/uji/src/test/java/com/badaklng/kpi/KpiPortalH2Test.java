package com.badaklng.kpi;

import com.badaklng.kpi.model.KpiCapaian;
import com.badaklng.kpi.model.KpiPicRequest;
import com.badaklng.kpi.repository.KpiDao;
import com.badaklng.kpi.repository.KpiPicRequestDao;
import com.badaklng.kpi.scheduler.KpiYearRolloverJob;
import com.badaklng.kpi.service.KpiAccessService;
import org.junit.jupiter.api.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.Year;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Uji fungsional KPI Portal pada salinan data H2 (MODE=Oracle). Kode yang diuji adalah kode produksi
 * (KpiDao, KpiPicRequestDao, KpiAccessService, KpiYearRolloverJob) yang dikompilasi dari boot/src/main/java.
 * Setiap kelas uji memakai salinan snapshot sendiri.
 */
class KpiPortalH2Test {

    static final int TAHUN = 2026;

    static H2Fixture fx;
    static KpiDao dao;
    static KpiAccessService akses;

    @BeforeAll
    static void siapkan() throws Exception {
        fx = new H2Fixture();
        dao = new KpiDao(fx.jdbc);
        akses = new KpiAccessService(dao);
    }

    @AfterAll
    static void bersih() throws Exception {
        SecurityContextHolder.clearContext();
        fx.close();
    }

    @AfterEach
    void lepasSesi() {
        SecurityContextHolder.clearContext();
    }

    static void login(String user, String... peran) {
        var auth = new UsernamePasswordAuthenticationToken(user, "x",
                java.util.Arrays.stream(peran).map(SimpleGrantedAuthority::new).toList());
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    // ---------------------------------------------------------------- KpiAccessService / KpiDao.aclCan

    @Test
    void admin_melewati_pembatasan_per_unit() {
        login("admin", "ROLE_ADMIN");
        assertTrue(akses.isAdmin());
        assertTrue(akses.canUpload("Unit yang tidak ada", TAHUN));
        assertTrue(akses.canDelete("Unit yang tidak ada", TAHUN));
    }

    @Test
    void pic_hanya_pada_unit_yang_ditanggung() {
        login("pic", "ROLE_USER");
        assertFalse(akses.isAdmin());
        assertTrue(akses.canUpload("IT Section", TAHUN));
        assertTrue(akses.canDelete("IT Section", TAHUN));
        assertFalse(akses.canUpload("Accounting Section", TAHUN), "unit di luar penanggungan harus ditolak");
        assertFalse(akses.canDelete("Accounting Section", TAHUN));
        assertEquals(List.of("Constr & Pre-Com", "Engineering & Comm", "IT Section"), akses.myTargets(TAHUN));
    }

    @Test
    void karyawan_tanpa_penanggungan_tidak_punya_hak() {
        login("user", "ROLE_USER");
        assertFalse(akses.canUpload("IT Section", TAHUN));
        assertFalse(akses.canDelete("IT Section", TAHUN));
        assertTrue(akses.myTargets(TAHUN).isEmpty());
    }

    @Test
    void tanpa_sesi_tidak_dianggap_admin() {
        assertFalse(akses.isAdmin());
    }

    @Test
    void pencabutan_penanggungan_menutup_hak() {
        login("pic", "ROLE_USER");
        assertTrue(akses.canUpload("Constr & Pre-Com", TAHUN));
        fx.jdbc.update("UPDATE KPI_ACL_TARGET_T SET ACTIVE='N' WHERE USERNAME='pic' AND KPI_YEAR=? AND TARGET_NAME='Constr & Pre-Com'", TAHUN);
        try {
            assertFalse(akses.canUpload("Constr & Pre-Com", TAHUN));
            assertFalse(akses.canDelete("Constr & Pre-Com", TAHUN));
            assertFalse(akses.myTargets(TAHUN).contains("Constr & Pre-Com"));
            // baris tidak dihapus (soft)
            assertEquals(1, fx.jdbc.queryForObject("SELECT COUNT(*) FROM KPI_ACL_TARGET_T WHERE USERNAME='pic' AND KPI_YEAR=? AND TARGET_NAME='Constr & Pre-Com'", Integer.class, TAHUN));
        } finally {
            fx.jdbc.update("UPDATE KPI_ACL_TARGET_T SET ACTIVE='Y' WHERE USERNAME='pic' AND KPI_YEAR=? AND TARGET_NAME='Constr & Pre-Com'", TAHUN);
        }
    }

    @Test
    void verb_tidak_dikenal_ditolak() {
        assertThrows(IllegalArgumentException.class, () -> dao.aclCan("pic", TAHUN, "IT Section", "READ"));
    }

    @Test
    void aclCan_gagal_tertutup_saat_basis_data_error() {
        KpiDao rusak = new KpiDao(new JdbcTemplate(new DriverManagerDataSource("jdbc:h2:mem:kosong;MODE=Oracle", "sa", "")));
        assertFalse(rusak.aclCan("admin", TAHUN, "IT Section", "UPLOAD"), "tabel tidak ada -> false (fail closed)");
        assertTrue(rusak.aclTargets("admin", TAHUN).isEmpty());
    }

    // ---------------------------------------------------------------- KpiDao.upsertCapaian

    private KpiCapaian capaian(String target, String tw1, String tw4) {
        KpiCapaian c = new KpiCapaian();
        c.setKpiYear(TAHUN);
        c.setTargetName(target);
        c.setCapaianTw1(tw1 == null ? null : new BigDecimal(tw1));
        c.setCapaianTw4(tw4 == null ? null : new BigDecimal(tw4));
        c.setDialogTw1Date("2026-04-15");
        c.setUpdatedBy("pic");
        return c;
    }

    @Test
    void upsertCapaian_menyisipkan_lalu_memperbarui_tanpa_baris_ganda() {
        String unit = fx.jdbc.queryForObject(
                "SELECT TARGET_NAME FROM KPI_TARGET_T t WHERE KPI_YEAR=? AND NOT EXISTS "
                        + "(SELECT 1 FROM KPI_CAPAIAN_T c WHERE c.KPI_YEAR=t.KPI_YEAR AND c.TARGET_NAME=t.TARGET_NAME) "
                        + "ORDER BY TARGET_NAME FETCH FIRST 1 ROWS ONLY", String.class, TAHUN);
        int sebelum = fx.jdbc.queryForObject("SELECT COUNT(*) FROM KPI_CAPAIAN_T", Integer.class);

        dao.upsertCapaian(capaian(unit, "87.5", null));          // INSERT
        assertEquals(sebelum + 1, fx.jdbc.queryForObject("SELECT COUNT(*) FROM KPI_CAPAIAN_T", Integer.class));

        dao.upsertCapaian(capaian(unit, "112.34", "101.00"));    // UPDATE, nilai di atas 100 persen
        assertEquals(sebelum + 1, fx.jdbc.queryForObject("SELECT COUNT(*) FROM KPI_CAPAIAN_T", Integer.class), "tidak boleh ada baris ganda");

        KpiCapaian baca = dao.listCapaian(TAHUN).stream().filter(x -> unit.equals(x.getTargetName())).findFirst().orElseThrow();
        assertEquals(0, new BigDecimal("112.34").compareTo(baca.getCapaianTw1()));
        assertEquals(0, new BigDecimal("101.00").compareTo(baca.getCapaianTw4()));
        assertNull(baca.getCapaianTw2());
        assertEquals("2026-04-15", baca.getDialogTw1Date());
    }

    // ---------------------------------------------------------------- hapus lunak dokumen

    @Test
    void hapus_lunak_mengarsipkan_isi_dan_tidak_menghapus_baris() {
        long id = dao.nextDocId();
        int slot = fx.jdbc.queryForObject("SELECT MIN(n) FROM (SELECT 0 n FROM DUAL UNION SELECT 1 UNION SELECT 2 UNION SELECT 3 UNION SELECT 4 UNION SELECT 5) x "
                + "WHERE n NOT IN (SELECT PERIOD_INDEX FROM KPI_DOC_T WHERE KPI_YEAR=? AND TARGET_NAME='IT Section')", Integer.class, TAHUN);
        dao.insertDoc(id, TAHUN, "IT Section", slot, "Uji", "uji.pdf", "application/pdf", 3L, "abc", null, "pic");
        int aktifSebelum = dao.listDocs(TAHUN).size();
        int riwayatSebelum = fx.jdbc.queryForObject("SELECT COUNT(*) FROM KPI_DOC_HISTORY_T", Integer.class);

        Map<String, Object> baris = dao.docForDelete(id);
        assertNotNull(baris);
        dao.insertHistory(baris, "D");
        dao.softDeleteRow(id, "pic");

        assertEquals("D", fx.jdbc.queryForObject("SELECT STATUS FROM KPI_DOC_T WHERE DOC_ID=?", String.class, id));
        assertEquals(1, fx.jdbc.queryForObject("SELECT COUNT(*) FROM KPI_DOC_T WHERE DOC_ID=?", Integer.class, id), "baris tetap ada");
        assertEquals(riwayatSebelum + 1, fx.jdbc.queryForObject("SELECT COUNT(*) FROM KPI_DOC_HISTORY_T", Integer.class));
        assertEquals("D", fx.jdbc.queryForObject("SELECT HIST_ACTION FROM KPI_DOC_HISTORY_T WHERE DOC_ID=? ORDER BY HIST_ID DESC FETCH FIRST 1 ROWS ONLY", String.class, id));
        assertEquals(aktifSebelum - 1, dao.listDocs(TAHUN).size(), "dokumen terhapus tidak tampil pada daftar");
    }

    // ---------------------------------------------------------------- Request PIC

    @Test
    void alur_request_pic_pending_ditolak_lalu_diberitahukan() {
        KpiPicRequestDao rd = new KpiPicRequestDao(fx.jdbc);
        long id = rd.insert("user", List.of("IT Section", "Accounting Section"), "user");

        KpiPicRequest p = rd.findPending("user");
        assertNotNull(p);
        assertEquals(id, p.getReqId());
        assertEquals("PENDING", p.getStatus());
        assertEquals(2, p.getLines().size());

        rd.setSelected(id, List.of("IT Section"));               // admin menyempitkan centang
        long terpilih = rd.findById(id).getLines().stream().filter(l -> l.isSelected()).count();
        assertEquals(1, terpilih);

        rd.updateStatus(id, "REJECTED", "Bukan penanggung jawab unit", "admin");
        assertNull(rd.findPending("user"), "ajuan tidak lagi PENDING");
        KpiPicRequest tolak = rd.findUnseenRejection("user");
        assertNotNull(tolak);
        assertEquals("Bukan penanggung jawab unit", tolak.getRejectReason());

        rd.markNotified(id);
        assertNull(rd.findUnseenRejection("user"), "pop-up tidak muncul lagi setelah dikonfirmasi");
        assertEquals("REJECTED", rd.findById(id).getStatus());
    }

    // ---------------------------------------------------------------- Rollover (KpiYearRolloverJob.execute)

    private static void jalankanJob(JdbcTemplate jdbc) throws Exception {
        KpiYearRolloverJob job = new KpiYearRolloverJob();
        Field f = KpiYearRolloverJob.class.getDeclaredField("jdbc");
        f.setAccessible(true);
        f.set(job, jdbc);
        job.execute(null);
    }

    @Test
    void rollover_menyalin_struktur_dan_pic_aktif_tetapi_bukan_dokumen_dan_idempoten() throws Exception {
        try (H2Fixture f = new H2Fixture()) {
            int tahun = Year.now().getValue();
            int asal = f.jdbc.queryForObject("SELECT MAX(KPI_YEAR) FROM KPI_TARGET_T WHERE KPI_YEAR < ?", Integer.class, tahun);
            // kosongkan struktur tahun berjalan pada salinan agar job punya pekerjaan (turunan tidak diperiksa)
            f.jdbc.update("DELETE FROM KPI_CAPAIAN_T WHERE KPI_YEAR = ?", tahun);   // satu-satunya FK ke KPI_TARGET_T pada skema H2
            f.jdbc.update("DELETE FROM KPI_ACL_TARGET_T WHERE KPI_YEAR = ?", tahun);
            f.jdbc.update("DELETE FROM KPI_TARGET_T WHERE KPI_YEAR = ?", tahun);
            int targetAsal = f.jdbc.queryForObject("SELECT COUNT(*) FROM KPI_TARGET_T WHERE KPI_YEAR = ?", Integer.class, asal);
            int aclAsal = f.jdbc.queryForObject("SELECT COUNT(*) FROM KPI_ACL_TARGET_T WHERE KPI_YEAR = ? AND ACTIVE='Y'", Integer.class, asal);
            int dokTahunIni = f.jdbc.queryForObject("SELECT COUNT(*) FROM KPI_DOC_T WHERE KPI_YEAR = ?", Integer.class, tahun);

            jalankanJob(f.jdbc);
            assertEquals(targetAsal, f.jdbc.queryForObject("SELECT COUNT(*) FROM KPI_TARGET_T WHERE KPI_YEAR = ?", Integer.class, tahun));
            assertEquals(aclAsal, f.jdbc.queryForObject("SELECT COUNT(*) FROM KPI_ACL_TARGET_T WHERE KPI_YEAR = ?", Integer.class, tahun));
            assertEquals(dokTahunIni, f.jdbc.queryForObject("SELECT COUNT(*) FROM KPI_DOC_T WHERE KPI_YEAR = ?", Integer.class, tahun), "dokumen tidak disalin");
            assertEquals("SCHEDULER", f.jdbc.queryForObject("SELECT MIN(CREATED_BY) FROM KPI_TARGET_T WHERE KPI_YEAR = ?", String.class, tahun));

            jalankanJob(f.jdbc);                                  // kedua kali: tidak menambah baris
            assertEquals(targetAsal, f.jdbc.queryForObject("SELECT COUNT(*) FROM KPI_TARGET_T WHERE KPI_YEAR = ?", Integer.class, tahun));
            assertEquals(aclAsal, f.jdbc.queryForObject("SELECT COUNT(*) FROM KPI_ACL_TARGET_T WHERE KPI_YEAR = ?", Integer.class, tahun));
        }
    }
}
