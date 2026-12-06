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
  add_page(101, 'Upload File',          '/upload',             'Unggah dokumen KPI sesuai penanggungan');
  add_page(102, 'Upload File Action',   '/upload/form',        'Aksi unggah / hapus dokumen');
  add_page(103, 'Dashboard KPI',        '/dashboard',          'Rekap dokumen KPI seluruh unit kerja');
  add_page(104, 'Dashboard KPI Action', '/dashboard/form',     'Aksi hapus dokumen dari dashboard');
  add_page(105, 'Request PIC',          '/pic-request',        'Pengajuan penanggungan department / section');
  add_page(106, 'PIC Request Approval', '/admin/request',      'Daftar pengajuan PIC menunggu persetujuan');
  add_page(107, 'PIC Request Action',   '/admin/request/form', 'Aksi setujui / tolak pengajuan PIC');

  FOR r IN (SELECT role_id FROM app_role WHERE role_name IN ('ADMIN', 'SYSADM')) LOOP
    grant_page(r.role_id, '/upload',             c_all);
    grant_page(r.role_id, '/upload/form',        c_all);
    grant_page(r.role_id, '/dashboard',          c_all);
    grant_page(r.role_id, '/dashboard/form',     c_all);
    grant_page(r.role_id, '/pic-request',        c_all);
    grant_page(r.role_id, '/admin/request',      c_all);
    grant_page(r.role_id, '/admin/request/form', c_all);
  END LOOP;

  FOR r IN (SELECT role_id FROM app_role WHERE role_name = 'USER') LOOP
    grant_page(r.role_id, '/upload',         'READ');
    grant_page(r.role_id, '/upload/form',    'SUBMIT,DELETE');
    grant_page(r.role_id, '/dashboard',      'READ');
    grant_page(r.role_id, '/dashboard/form', 'DELETE');
    grant_page(r.role_id, '/pic-request',    'READ,SUBMIT');
  END LOOP;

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
    grant_menu(r.role_id, '103');
  END LOOP;

  add_page(108, 'PIC Management',        '/admin/pic',      'Cari PIC di LDAP, kelola department/section yang jadi tanggung jawabnya');
  add_page(109, 'PIC Management Action', '/admin/pic/form', 'Aksi tambah / cabut penanggungan PIC');

  FOR r IN (SELECT role_id FROM app_role WHERE role_name IN ('ADMIN', 'SYSADM')) LOOP
    grant_page(r.role_id, '/admin/pic',      c_all);
    grant_page(r.role_id, '/admin/pic/form', c_all);
  END LOOP;

  add_menu('105', 'PIC Management', '108', 'bi-person-badge', 25, '101');

  FOR r IN (SELECT role_id FROM app_role WHERE role_name IN ('ADMIN', 'SYSADM')) LOOP
    grant_menu(r.role_id, '105');
  END LOOP;

  add_page(110, 'Capaian KPI',        '/capaian',      'Pelaporan capaian KPI per unit kerja');
  add_page(111, 'Capaian KPI Action', '/capaian/form', 'Aksi simpan capaian TW & tanggal performance dialogue');

  FOR r IN (SELECT role_id FROM app_role WHERE role_name IN ('ADMIN', 'SYSADM')) LOOP
    grant_page(r.role_id, '/capaian',      c_all);
    grant_page(r.role_id, '/capaian/form', c_all);
  END LOOP;

  FOR r IN (SELECT role_id FROM app_role WHERE role_name = 'USER') LOOP
    grant_page(r.role_id, '/capaian',      'READ');
    grant_page(r.role_id, '/capaian/form', 'SUBMIT');
  END LOOP;

  add_menu('106', 'Capaian KPI', '110', 'bi-bar-chart-line', 15, '101');

  FOR r IN (SELECT role_id FROM app_role WHERE role_name IN ('ADMIN', 'SYSADM')) LOOP
    grant_menu(r.role_id, '106');
  END LOOP;

  FOR r IN (SELECT role_id FROM app_role WHERE role_name = 'USER') LOOP
    grant_menu(r.role_id, '106');
  END LOOP;
END;
/

INSERT INTO app_cat (cat_type, cat_value, cat_label, cat_other1, is_active, order_by)
SELECT 'JOB_SCHEDULE', 'KPI_YEAR_ROLLOVER', 'Rollover Tahun KPI', '0 0 1 * * ?', 'Y', 8
  FROM dual
 WHERE NOT EXISTS (SELECT 1 FROM app_cat
                    WHERE cat_type = 'JOB_SCHEDULE' AND cat_value = 'KPI_YEAR_ROLLOVER');

COMMIT;
