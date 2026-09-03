-- ============================================================================
-- 00_precheck.sql — READ-ONLY. Jalankan dulu sebelum skrip mana pun.
-- Schema BADAK_UTIL adalah schema BERSAMA (ada MG_*, SPARK_*, SHEQ_*, KPI_*).
-- JANGAN PERNAH menjalankan platform/sql/01_ddl.sql di sini: skrip itu DROP
-- app_page/app_menu/app_user dan akan menghancurkan data portal KPI 8117.
-- ============================================================================

-- Tabel platform & KPI yang sudah ada
SELECT table_name FROM user_tables
 WHERE table_name LIKE 'APP\_%' ESCAPE '\' OR table_name LIKE 'KPI\_%' ESCAPE '\'
 ORDER BY 1;

-- Sequence
SELECT sequence_name, last_number FROM user_sequences ORDER BY 1;

-- Isi tabel kunci
SELECT role_id, role_name, active_flag FROM app_role ORDER BY role_id;
SELECT page_id, page_name, page_url FROM app_page ORDER BY page_id;
SELECT menu_id, parent_menu_id, menu_name, page_id, menu_order FROM app_menu ORDER BY menu_order;
SELECT username, full_name, auth_type, active_flag FROM app_user ORDER BY username;

-- Tipe kolom — schema ini MENYIMPANG dari DDL platform 1.2.2 (lihat 02_platform_fixups.sql)
SELECT table_name, column_name, data_type||'('||data_length||')' AS typ, nullable
  FROM user_tab_columns WHERE table_name LIKE 'APP\_%' ESCAPE '\'
 ORDER BY table_name, column_id;

-- ----------------------------------------------------------------------------
-- HASIL saat dijalankan 2026-09-03 (BADAK_UTIL @ XE):
--
--   ADA    : APP_AUDIT, APP_CAT, APP_FILE, APP_MENU, APP_PAGE, APP_PARAMETER,
--            APP_ROLE, APP_ROLE_MENU, APP_ROLE_PAGE, APP_USER, APP_USER_ROLE
--   HILANG : APP_LOG, APP_ERROR, APP_JOB, APP_MAIL   -> dibuat oleh 01_*
--   Seed platform sudah terpasang & sudah di-branding KPI:
--            app_role 1=ADMIN 2=SYSADM 3=USER; app_page 1..18; app_menu 1..13;
--            app_user admin/sysadm/presdir; APP_NAME='KPI Portal'
--   admin/admin123 valid (hash BCrypt bawaan platform).
--   TIDAK ADA satu pun foreign key di tabel APP_*.
--
--   Penyimpangan tipe vs DDL platform 1.2.2 (dibiarkan, Oracle konversi implisit):
--     app_role.role_id       VARCHAR2(32)  (platform: NUMBER)
--     app_menu.menu_id       VARCHAR2(32)  (platform: NUMBER)
--     app_menu.page_id       VARCHAR2(64)  (platform: NUMBER)
--     app_role_page.role_id  VARCHAR2(36)
--     app_user.user_id       VARCHAR2(32)  <-- INI MASALAH, lihat 02_*
--     app_file punya kolom tambahan CREATED_BY/CREATED_DATE NOT NULL, tetapi
--       keduanya ber-DEFAULT ('MIGRATE' / SYSTIMESTAMP) sehingga insert
--       platform yang tidak menyebut kolom itu tetap berhasil.
-- ----------------------------------------------------------------------------
