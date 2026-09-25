-- ============================================================================
-- 14_kpi_capaian.sql — KPI_CAPAIAN_T: pelaporan capaian TW & tanggal
-- Performance Dialogue per unit kerja, plus halaman/menu "Capaian".
--
-- Satu baris per (KPI_YEAR, TARGET_NAME). Diisi dari halaman /capaian oleh
-- PIC-nya (KPI_ACL_TARGET_T yang sudah ada, sama seperti Upload File --
-- TIDAK ADA kolom ACL baru, izinnya CAN_UPLOAD yang sudah ada), ditampilkan
-- sebagai tab "Capaian" di Dashboard (publik & setelah login).
--
-- DDL: pola idempoten sql/03_kpi_pic_request.sql (EXECUTE IMMEDIATE, abaikan
-- ORA-00955/ORA-01408) -- BUKAN sql/11_elldev_schema.sql yang GENERATED oleh
-- SyncElldev.java dan tidak boleh diedit tangan.
-- Halaman/menu: pola idempoten sql/04_kpi_pages_menu.sql (WHERE NOT EXISTS).
-- Id lanjutan dari yang sudah terpakai (page sampai 107, menu sampai '104').
-- ============================================================================
SET DEFINE OFF

DECLARE
  PROCEDURE ddl(p VARCHAR2) IS
  BEGIN
    EXECUTE IMMEDIATE p;
  EXCEPTION WHEN OTHERS THEN
    IF SQLCODE IN (-955, -1408) THEN NULL; ELSE RAISE; END IF;
  END;
BEGIN
  ddl('CREATE TABLE KPI_CAPAIAN_T (
         KPI_YEAR         NUMBER(4)                 NOT NULL,
         TARGET_NAME      VARCHAR2(100 CHAR)        NOT NULL,
         CAPAIAN_TW1      NUMBER(5,2),
         CAPAIAN_TW2      NUMBER(5,2),
         CAPAIAN_TW3      NUMBER(5,2),
         CAPAIAN_TW4      NUMBER(5,2),
         DIALOG_TW1_DATE  DATE,
         DIALOG_TW2_DATE  DATE,
         DIALOG_TW3_DATE  DATE,
         DIALOG_TW4_DATE  DATE,
         CREATED_BY       VARCHAR2(32)              NOT NULL,
         CREATED_DATE     DATE DEFAULT SYSDATE      NOT NULL,
         UPDATED_BY       VARCHAR2(32),
         UPDATED_DATE     DATE,
         CONSTRAINT KPI_CAPAIAN_PK PRIMARY KEY (KPI_YEAR, TARGET_NAME),
         CONSTRAINT KPI_CAPAIAN_FK_TARGET FOREIGN KEY (KPI_YEAR, TARGET_NAME)
                    REFERENCES KPI_TARGET_T (KPI_YEAR, TARGET_NAME),
         CONSTRAINT KPI_CAPAIAN_CK_TW1 CHECK (CAPAIAN_TW1 >= 0),
         CONSTRAINT KPI_CAPAIAN_CK_TW2 CHECK (CAPAIAN_TW2 >= 0),
         CONSTRAINT KPI_CAPAIAN_CK_TW3 CHECK (CAPAIAN_TW3 >= 0),
         CONSTRAINT KPI_CAPAIAN_CK_TW4 CHECK (CAPAIAN_TW4 >= 0))');
END;
/

DECLARE
  c_all CONSTANT VARCHAR2(100) := 'READ,CREATE,UPDATE,DELETE,ADD,REMOVE,SUBMIT';

  PROCEDURE add_page(p_id NUMBER, p_name VARCHAR2, p_url VARCHAR2, p_desc VARCHAR2) IS
  BEGIN
    INSERT INTO app_page (page_id, page_name, page_url, page_desc, active_flag, created_by, created_date)
    SELECT p_id, p_name, p_url, p_desc, 'Y', 'SYSTEM', SYSDATE FROM dual
     WHERE NOT EXISTS (SELECT 1 FROM app_page WHERE page_url = p_url);
  END;

  PROCEDURE grant_page(p_role VARCHAR2, p_url VARCHAR2, p_actions VARCHAR2) IS
    v_page NUMBER;
  BEGIN
    SELECT page_id INTO v_page FROM app_page WHERE page_url = p_url;
    UPDATE app_role_page SET action_code = p_actions
     WHERE role_id = p_role AND page_id = v_page;
    IF SQL%ROWCOUNT = 0 THEN
      INSERT INTO app_role_page (role_id, page_id, action_code, added_by, added_date)
      VALUES (p_role, v_page, p_actions, 'SYSTEM', SYSDATE);
    END IF;
  END;

  PROCEDURE add_menu(p_id VARCHAR2, p_name VARCHAR2, p_page VARCHAR2,
                     p_icon VARCHAR2, p_order NUMBER, p_parent VARCHAR2) IS
  BEGIN
    INSERT INTO app_menu (menu_id, menu_name, page_id, menu_icon, menu_order,
                          active_flag, parent_menu_id, created_by, created_date)
    SELECT p_id, p_name, p_page, p_icon, p_order, 'Y', p_parent, 'SYSTEM', SYSDATE FROM dual
     WHERE NOT EXISTS (SELECT 1 FROM app_menu WHERE menu_id = p_id);
  END;

  PROCEDURE grant_menu(p_role VARCHAR2, p_menu VARCHAR2) IS
  BEGIN
    INSERT INTO app_role_menu (role_id, menu_id, added_by, added_date)
    SELECT p_role, p_menu, 'SYSTEM', SYSDATE FROM dual
     WHERE NOT EXISTS (SELECT 1 FROM app_role_menu WHERE role_id = p_role AND menu_id = p_menu);
  END;

BEGIN
  -- ---- Halaman -------------------------------------------------------------
  -- /capaian/form adalah URL VIRTUAL (seperti /upload/form): kunci izin untuk
  -- aksi simpan, tidak ada controller yang memetakannya langsung.
  add_page(110, 'Capaian KPI',        '/capaian',      'Pelaporan capaian KPI per unit kerja');
  add_page(111, 'Capaian KPI Action', '/capaian/form', 'Aksi simpan capaian TW & tanggal performance dialogue');

  -- ---- Hak akses -----------------------------------------------------------
  FOR r IN (SELECT role_id FROM app_role WHERE role_name IN ('ADMIN', 'SYSADM')) LOOP
    grant_page(r.role_id, '/capaian',      c_all);
    grant_page(r.role_id, '/capaian/form', c_all);
  END LOOP;

  -- Karyawan biasa: baca + simpan, HANYA untuk unit kerja miliknya -- batas
  -- per-target ditegakkan KpiAccessService lewat KPI_ACL_TARGET_T, bukan di
  -- sini, sama persis pola /upload + /upload/form.
  FOR r IN (SELECT role_id FROM app_role WHERE role_name = 'USER') LOOP
    grant_page(r.role_id, '/capaian',      'READ');
    grant_page(r.role_id, '/capaian/form', 'SUBMIT');
  END LOOP;

  -- ---- Menu sidebar --------------------------------------------------------
  add_menu('106', 'Capaian KPI', '110', 'bi-bar-chart-line', 15, '101');

  FOR r IN (SELECT role_id FROM app_role WHERE role_name IN ('ADMIN', 'SYSADM')) LOOP
    grant_menu(r.role_id, '106');
  END LOOP;

  FOR r IN (SELECT role_id FROM app_role WHERE role_name = 'USER') LOOP
    grant_menu(r.role_id, '106');
  END LOOP;
END;
/

COMMIT;
