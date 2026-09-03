-- ============================================================================
-- 04_kpi_pages_menu.sql — daftarkan halaman KPI, hak akses, dan menu sidebar.
--
-- Catatan tipe kolom di schema ini (lihat 00_precheck.sql):
--   app_page.page_id       NUMBER        -> id numerik 101..107
--   app_menu.menu_id       VARCHAR2(32)  -> string '101'..'104'
--   app_menu.page_id       VARCHAR2(64)  -> string, di-join implisit ke NUMBER
--   app_role.role_id       VARCHAR2(32)  -> '1'=ADMIN '2'=SYSADM '3'=USER
--
-- Rentang id 101..107 / '101'..'104' dipilih di atas seed platform (18 / 13)
-- dan di bawah SEQ_APP_PAGE/MENU yang mulai dari 200, jadi tidak akan bentrok
-- dengan halaman/menu yang dibuat lewat UI admin.
--
-- Role yang dipakai untuk karyawan biasa adalah 'USER' (role_id 3) yang SUDAH
-- ADA -- tidak membuat role baru. ADMIN & SYSADM diberi semua action code pada
-- semua halaman: inilah "akun demo admin/admin123 bypass semua role dan page
-- access control" -- bypass lewat data, bukan lewat kode.
--
-- Idempoten: semua INSERT memakai WHERE NOT EXISTS.
-- ============================================================================
SET DEFINE OFF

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
  -- URL ber-akhiran /form adalah URL VIRTUAL: tidak ada controller yang
  -- memetakannya. Keberadaannya murni sebagai kunci izin untuk aksi tulis,
  -- mengikuti pola halaman admin bawaan platform.
  add_page(101, 'Upload File',          '/upload',             'Unggah dokumen KPI sesuai penanggungan');
  add_page(102, 'Upload File Action',   '/upload/form',        'Aksi unggah / hapus dokumen');
  add_page(103, 'Dashboard KPI',        '/dashboard',          'Rekap dokumen KPI seluruh unit kerja');
  add_page(104, 'Dashboard KPI Action', '/dashboard/form',     'Aksi hapus dokumen dari dashboard');
  add_page(105, 'Request PIC',          '/pic-request',        'Pengajuan penanggungan department / section');
  add_page(106, 'PIC Request Approval', '/admin/request',      'Daftar pengajuan PIC menunggu persetujuan');
  add_page(107, 'PIC Request Action',   '/admin/request/form', 'Aksi setujui / tolak pengajuan PIC');

  -- ---- Hak akses -----------------------------------------------------------
  FOR r IN (SELECT role_id FROM app_role WHERE role_name IN ('ADMIN', 'SYSADM')) LOOP
    grant_page(r.role_id, '/upload',             c_all);
    grant_page(r.role_id, '/upload/form',        c_all);
    grant_page(r.role_id, '/dashboard',          c_all);
    grant_page(r.role_id, '/dashboard/form',     c_all);
    grant_page(r.role_id, '/pic-request',        c_all);
    grant_page(r.role_id, '/admin/request',      c_all);
    grant_page(r.role_id, '/admin/request/form', c_all);
  END LOOP;

  -- Karyawan biasa: baca dashboard & halaman unggah, boleh mengunggah dan
  -- menghapus -- tapi HANYA untuk target miliknya. Batas per-target itu
  -- ditegakkan KpiAccessService lewat KPI_ACL_TARGET_T, bukan di sini;
  -- action code hanya membuka tombolnya.
  FOR r IN (SELECT role_id FROM app_role WHERE role_name = 'USER') LOOP
    grant_page(r.role_id, '/upload',         'READ');
    grant_page(r.role_id, '/upload/form',    'SUBMIT,DELETE');
    grant_page(r.role_id, '/dashboard',      'READ');
    grant_page(r.role_id, '/dashboard/form', 'DELETE');
    grant_page(r.role_id, '/pic-request',    'READ,SUBMIT');
  END LOOP;

  -- ---- Menu sidebar --------------------------------------------------------
  -- '101' adalah grup (page_id NULL). Platform menjatuhkan child yang parent-nya
  -- tidak ikut di-grant, jadi setiap role yang boleh melihat leaf HARUS juga
  -- diberi grup '101'.
  -- /kpi/pic-request sengaja tanpa menu: diakses dari tombol di halaman Upload File.
  add_menu('101', 'KPI',           NULL,  'bi-clipboard-data',  20, NULL);
  add_menu('102', 'Upload File',   '101', 'bi-cloud-arrow-up',  10, '101');
  add_menu('103', 'Dashboard KPI', '103', 'bi-grid-3x3-gap',    20, '101');
  add_menu('104', 'Requested',     '106', 'bi-inbox',           30, '101');

  FOR r IN (SELECT role_id FROM app_role WHERE role_name IN ('ADMIN', 'SYSADM')) LOOP
    grant_menu(r.role_id, '101');
    grant_menu(r.role_id, '102');
    grant_menu(r.role_id, '103');
    grant_menu(r.role_id, '104');
  END LOOP;

  FOR r IN (SELECT role_id FROM app_role WHERE role_name = 'USER') LOOP
    grant_menu(r.role_id, '101');
    grant_menu(r.role_id, '102');
    grant_menu(r.role_id, '103');   -- TANPA '104': Requested khusus admin
  END LOOP;
END;
/

COMMIT;
