-- ============================================================================
-- 05_kpi_admin_pic.sql — halaman, hak akses, dan menu untuk "PIC Management".
--
-- Modul admin (setara pic.html portal 8117, tanpa fitur switch akun): admin
-- mencari orang di LDAP lalu langsung menambah/mencabut department atau
-- section yang jadi tanggung jawabnya, TANPA melalui alur pengajuan
-- (KPI_PIC_REQUEST_T). Tidak ada tabel baru -- tulis langsung ke
-- KPI_ACL_TARGET_T / KPI_ACL_USER_T yang sudah ada.
--
-- Lanjutan id dari 04_kpi_pages_menu.sql (page 101..107, menu '101'..'104'):
-- page 108/109, menu '105'.
--
-- Idempoten: semua INSERT memakai WHERE NOT EXISTS (lihat 04 untuk pola sel).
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
  -- /admin/pic/form adalah URL VIRTUAL: kunci izin aksi tulis (assign/revoke),
  -- tidak ada controller yang memetakannya -- sama seperti /admin/request/form.
  add_page(108, 'PIC Management',        '/admin/pic',      'Cari PIC di LDAP, kelola department/section yang jadi tanggung jawabnya');
  add_page(109, 'PIC Management Action', '/admin/pic/form', 'Aksi tambah / cabut penanggungan PIC');

  -- ---- Hak akses -------------------------------------------------------------
  -- Khusus ADMIN/SYSADM -- TIDAK ada grant untuk USER, beda dari /pic-request
  -- yang memang untuk semua karyawan.
  FOR r IN (SELECT role_id FROM app_role WHERE role_name IN ('ADMIN', 'SYSADM')) LOOP
    grant_page(r.role_id, '/admin/pic',      c_all);
    grant_page(r.role_id, '/admin/pic/form', c_all);
  END LOOP;

  -- ---- Menu sidebar ----------------------------------------------------------
  -- '101' adalah grup KPI yang sudah ada (lihat 04_kpi_pages_menu.sql).
  add_menu('105', 'PIC Management', '108', 'bi-person-badge', 25, '101');

  FOR r IN (SELECT role_id FROM app_role WHERE role_name IN ('ADMIN', 'SYSADM')) LOOP
    grant_menu(r.role_id, '105');
  END LOOP;
END;
/

COMMIT;
