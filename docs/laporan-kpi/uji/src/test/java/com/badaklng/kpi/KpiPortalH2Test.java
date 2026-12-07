package com.badaklng.kpi;

import com.badaklng.kpi.config.KpiProps;
import com.badaklng.kpi.controller.KpiFileController;
import com.badaklng.kpi.model.KpiCapaian;
import com.badaklng.kpi.model.KpiPicRequest;
import com.badaklng.kpi.repository.KpiDao;
import com.badaklng.kpi.repository.KpiPicRequestDao;
import com.badaklng.kpi.scheduler.KpiYearRolloverJob;
import com.badaklng.kpi.service.KpiAccessService;
import com.badaklng.kpi.service.KpiAuditService;
import com.badaklng.kpi.service.KpiPicRequestService;
import org.junit.jupiter.api.*;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.mock.web.MockHttpServletRequest;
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
 * Uji fungsional KPI Portal pada salinan data H2 (MODE=Oracle).
 * Kode yang diuji adalah kelas produksi di modul boot (KpiAccessService, KpiDao,
 * KpiPicRequestDao, KpiPicRequestService, KpiFileController, KpiYearRolloverJob).
 */
class KpiPortalH2Test {

    static final int TAHUN = 2026;

    static H2Fixture fx;
    static KpiDao dao;
    static KpiAccessService akses;
    static KpiPicRequestDao reqDao;
    static KpiPicRequestService reqSvc;

    @BeforeAll
    static void siapkan() throws Exception {
        fx = new H2Fixture();
        dao = new KpiDao(fx.jdbc);
        akses = new KpiAccessService(dao);
        reqDao = new KpiPicRequestDao(fx.jdbc);
        reqSvc = new KpiPicRequestService(reqDao, dao, fx.jdbc);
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

    // ---------------------------------------------------------------- KpiAccessService & KpiDao.aclCan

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
    void tanpa_login_tidak_punya_hak_dan_bukan_admin() {
        assertFalse(akses.isAdmin());
        assertFalse(akses.canUpload("IT Section", TAHUN));
        assertFalse(akses.canDelete("IT Section", TAHUN));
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

        dao.upsertCapaian(capaian(unit, "87.5", null));
        assertEquals(sebelum + 1, fx.jdbc.queryForObject("SELECT COUNT(*) FROM KPI_CAPAIAN_T", Integer.class));

        dao.upsertCapaian(capaian(unit, "112.34", "101.00"));
        assertEquals(sebelum + 1, fx.jdbc.queryForObject("SELECT COUNT(*) FROM KPI_CAPAIAN_T", Integer.class), "tidak boleh ada baris ganda");

        KpiCapaian baca = dao.listCapaian(TAHUN).stream().filter(x -> unit.equals(x.getTargetName())).findFirst().orElseThrow();
        assertEquals(0, new BigDecimal("112.34").compareTo(baca.getCapaianTw1()));
        assertEquals(0, new BigDecimal("101.00").compareTo(baca.getCapaianTw4()));
        assertNull(baca.getCapaianTw2());
        assertEquals("2026-04-15", baca.getDialogTw1Date());
    }

    // ---------------------------------------------------------------- Alur Request PIC (KpiPicRequestService)

    @Test
    void request_pic_submit_tidak_valid_dan_pending_ganda_ditolak() {
        assertThrows(IllegalArgumentException.class, () -> reqSvc.submit("user", List.of(), "user"));
        assertThrows(IllegalArgumentException.class, () -> reqSvc.submit("user", List.of("UNIT_TIDAK_ADA"), "user"));

        long id = reqSvc.submit("user", List.of("IT Section"), "user");
        try {
            assertThrows(IllegalStateException.class, () -> reqSvc.submit("user", List.of("IT Section"), "user"),
                    "ajuan PENDING ganda harus ditolak");
        } finally {
            fx.jdbc.update("DELETE FROM KPI_PIC_REQUEST_D_T WHERE REQ_ID=?", id);
            fx.jdbc.update("DELETE FROM KPI_PIC_REQUEST_T WHERE REQ_ID=?", id);
        }
    }

    @Test
    void request_pic_approve_menulis_acl_pada_tiap_tahun() throws Exception {
        try (H2Fixture f = new H2Fixture()) {
            KpiDao d = new KpiDao(f.jdbc);
            KpiPicRequestDao rd = new KpiPicRequestDao(f.jdbc);
            KpiPicRequestService svc = new KpiPicRequestService(rd, d, f.jdbc);

            long id = svc.submit("user", List.of("IT Section", "Accounting Section"), "user");
            svc.approve(id, List.of("IT Section"), "admin");

            KpiPicRequest saved = svc.find(id);
            assertEquals("APPROVED", saved.getStatus());

            int tahunDenganIt = f.jdbc.queryForObject(
                    "SELECT COUNT(DISTINCT KPI_YEAR) FROM KPI_TARGET_T WHERE TARGET_NAME='IT Section'", Integer.class);
            int aclUntukUser = f.jdbc.queryForObject(
                    "SELECT COUNT(*) FROM KPI_ACL_TARGET_T WHERE USERNAME='user' AND TARGET_NAME='IT Section' AND ACTIVE='Y'", Integer.class);
            assertTrue(tahunDenganIt > 1);
            assertEquals(tahunDenganIt, aclUntukUser, "hak harus ditulis pada tiap tahun");
            assertEquals(0, f.jdbc.queryForObject(
                    "SELECT COUNT(*) FROM KPI_ACL_TARGET_T WHERE USERNAME='user' AND TARGET_NAME='Accounting Section'", Integer.class));
        }
    }

    @Test
    void request_pic_reject_menyimpan_alasan_dan_acknowledge_hanya_pemilik() throws Exception {
        try (H2Fixture f = new H2Fixture()) {
            KpiDao d = new KpiDao(f.jdbc);
            KpiPicRequestDao rd = new KpiPicRequestDao(f.jdbc);
            KpiPicRequestService svc = new KpiPicRequestService(rd, d, f.jdbc);

            long id = svc.submit("user", List.of("IT Section"), "user");
            svc.reject(id, "Bukan penanggung jawab unit", "admin");

            assertEquals("N", f.jdbc.queryForObject("SELECT NOTIFIED FROM KPI_PIC_REQUEST_T WHERE REQ_ID=?", String.class, id));
            KpiPicRequest unseen = svc.unseenRejection("user");
            assertNotNull(unseen);
            assertEquals("Bukan penanggung jawab unit", unseen.getRejectReason());

            // Bukan pemilik: tidak boleh menutup notifikasi
            svc.acknowledge(id, "pic");
            assertEquals("N", f.jdbc.queryForObject("SELECT NOTIFIED FROM KPI_PIC_REQUEST_T WHERE REQ_ID=?", String.class, id));
            assertNotNull(svc.unseenRejection("user"));

            // Pemilik: menutup notifikasi
            svc.acknowledge(id, "user");
            assertEquals("Y", f.jdbc.queryForObject("SELECT NOTIFIED FROM KPI_PIC_REQUEST_T WHERE REQ_ID=?", String.class, id));
            assertNull(svc.unseenRejection("user"));
        }
    }

    // ---------------------------------------------------------------- Soft delete & penolakan file D

    @Test
    void hapus_lunak_mengarsipkan_isi_dan_berkas_d_tidak_dilayani() {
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

        KpiFileController fileCtrl = new KpiFileController(new KpiProps(), dao, new KpiAuditService(dao, new KpiProps()), akses);
        MockHttpServletRequest req = new MockHttpServletRequest();
        ResponseEntity<?> resp = fileCtrl.file(String.valueOf(id), "0", req);
        assertEquals(HttpStatus.NOT_FOUND, resp.getStatusCode(), "berkas berstatus D tidak boleh dilayani");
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
            f.jdbc.update("DELETE FROM KPI_CAPAIAN_T WHERE KPI_YEAR = ?", tahun);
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

            jalankanJob(f.jdbc);
            assertEquals(targetAsal, f.jdbc.queryForObject("SELECT COUNT(*) FROM KPI_TARGET_T WHERE KPI_YEAR = ?", Integer.class, tahun));
            assertEquals(aclAsal, f.jdbc.queryForObject("SELECT COUNT(*) FROM KPI_ACL_TARGET_T WHERE KPI_YEAR = ?", Integer.class, tahun));
        }
    }
}
