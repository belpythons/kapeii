-- ============================================================================
-- 07_elldev_cleanup.sql — hapus tabel/view ELLDEV yang terbukti tidak dipakai.
--
-- SCRIPT INI UNTUK DIREVIEW DBA, BUKAN DIJALANKAN OTOMATIS. Jalankan manual
-- setelah dicek di lingkungan non-produksi dulu -- lihat DATABASE.md untuk
-- bukti lengkap di balik tiap baris (jumlah baris & sitasi "tidak dibaca kode
-- mana pun").
--
-- Idempoten: tiap DROP dibungkus EXECUTE IMMEDIATE + tangkap ORA-00942 (objek
-- tidak ada), jadi aman dijalankan ulang -- pola sama dengan 05_kpi_admin_pic.sql.
--
-- YANG SENGAJA TIDAK ADA DI SINI (dan kenapa):
--   * APP_JOB     -- 0 baris saat audit DATABASE.md ditulis, TAPI sekarang aktif
--                    dipakai scheduler Quartz baru (KpiNativeJobRegistration +
--                    AppSchedulerService, commit c6783c6). JANGAN didrop.
--   * 8 view HR (APP_PERSON, APP_POSITION_VIEW, APP_POSITION_LIST_VIEW,
--     APP_EMP_INFO_VIEW, APP_POSITION_LKP_VIEW, APP_ORGANIZATION,
--     APP_POSITION_TMP_VIEW, APP_EMP_LKP_VIEW) -- terbukti perlu untuk parity
--     pencarian PIC dengan portal 8117: APP_PERSON dipakai langsung oleh
--     KpiAdminPicService.enrich() untuk mengisi department/posisi hasil
--     pencarian LDAP. JANGAN didrop.
-- ============================================================================
SET DEFINE OFF

DECLARE
  PROCEDURE drop_table(p_name VARCHAR2) IS
  BEGIN
    EXECUTE IMMEDIATE 'DROP TABLE ' || p_name || ' CASCADE CONSTRAINTS';
  EXCEPTION
    WHEN OTHERS THEN
      IF SQLCODE != -942 THEN RAISE; END IF; -- -942 = ORA-00942: tabel tidak ada
  END;

  PROCEDURE drop_view(p_name VARCHAR2) IS
  BEGIN
    EXECUTE IMMEDIATE 'DROP VIEW ' || p_name;
  EXCEPTION
    WHEN OTHERS THEN
      IF SQLCODE != -942 THEN RAISE; END IF;
  END;
BEGIN
  -- ---- Tabel platform (com.badaklng:platform), 0 baris, belum dipakai ------
  drop_table('APP_AUDIT');  -- 0 baris (DATABASE.md §3)
  drop_table('APP_MAIL');   -- 0 baris, antrean email -- belum dipakai (§3)

  -- ---- Tabel inti KPI, tidak dibaca kode mana pun --------------------------
  -- KPI_YEAR_T: 5 baris terisi (2022-2026) TAPI KpiDashboardController
  -- sengaja mengambil tahun dari KPI_TARGET_T, bukan tabel ini -- lihat
  -- javadoc availableYears() di controller itu.
  drop_table('KPI_YEAR_T');           -- 5 baris, tidak dibaca kode mana pun (§4)
  drop_table('KPI_POSITION_ACL_T');   -- 0 baris, fitur kpi.viewAccess nonaktif (§4)
  drop_table('KPI_SCHEMA_HISTORY');   -- 12 baris, ledger migrasi PORTAL LAMA, bukan ELLDEV (§4, §9 catatan)

  -- ---- View platform murni duplikat akses tabel dasar ----------------------
  -- Berbeda dari 8 view HR di atas: keenam ini cuma reformat APP_* yang sudah
  -- dibaca langsung oleh JPA/JdbcTemplate, tidak menambah data baru.
  drop_view('APP_FILE_VIEW');
  drop_view('APP_MAIL_VIEW');
  drop_view('APP_MAIL_QUEUE_VIEW');
  drop_view('APP_MENU_VIEW');
  drop_view('APP_MENU_LVL_VIEW');
  drop_view('APP_ROLE_MENU_VIEW');
END;
/

COMMIT;
