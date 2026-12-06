START TRANSACTION;

INSERT INTO app_role (role_id, role_name, active_flag, role_desc, created_by, created_date) VALUES
('1', 'ADMIN',  'Y', 'Administrator',         'SYSTEM', NOW()),
('2', 'SYSADM', 'Y', 'System Administrator',  'SYSTEM', NOW()),
('3', 'USER',   'Y', 'Standard User / Pegawai', 'SYSTEM', NOW())
ON DUPLICATE KEY UPDATE role_name = VALUES(role_name);

INSERT INTO app_page (page_id, page_name, page_url, page_desc, active_flag, created_by, created_date) VALUES
(101, 'Upload File',          '/upload',             'Unggah dokumen KPI sesuai penanggungan', 'Y', 'SYSTEM', NOW()),
(102, 'Upload File Action',   '/upload/form',        'Aksi unggah / hapus dokumen',            'Y', 'SYSTEM', NOW()),
(103, 'Dashboard KPI',        '/dashboard',          'Rekap dokumen KPI seluruh unit kerja',   'Y', 'SYSTEM', NOW()),
(104, 'Dashboard KPI Action', '/dashboard/form',     'Aksi hapus dokumen dari dashboard',      'Y', 'SYSTEM', NOW()),
(105, 'Request PIC',          '/pic-request',        'Pengajuan penanggungan department / section', 'Y', 'SYSTEM', NOW()),
(106, 'PIC Request Approval', '/admin/request',      'Daftar pengajuan PIC menunggu persetujuan', 'Y', 'SYSTEM', NOW()),
(107, 'PIC Request Action',   '/admin/request/form', 'Aksi setujui / tolak pengajuan PIC',     'Y', 'SYSTEM', NOW()),
(108, 'PIC Management',        '/admin/pic',          'Cari PIC di LDAP, kelola department/section yang jadi tanggung jawabnya', 'Y', 'SYSTEM', NOW()),
(109, 'PIC Management Action', '/admin/pic/form',     'Aksi tambah / cabut penanggungan PIC',   'Y', 'SYSTEM', NOW()),
(110, 'Capaian KPI',          '/capaian',            'Pelaporan capaian KPI per unit kerja',   'Y', 'SYSTEM', NOW()),
(111, 'Capaian KPI Action',   '/capaian/form',       'Aksi simpan capaian TW & tanggal performance dialogue', 'Y', 'SYSTEM', NOW())
ON DUPLICATE KEY UPDATE
  page_name = VALUES(page_name),
  page_desc = VALUES(page_desc);

INSERT INTO app_role_page (role_id, page_id, action_code, added_by, added_date)
SELECT 
  r.role_id, 
  p.page_id, 
  'READ,CREATE,UPDATE,DELETE,ADD,REMOVE,SUBMIT' AS action_code, 
  'SYSTEM', 
  NOW()
FROM app_role r
CROSS JOIN app_page p
WHERE r.role_name IN ('ADMIN', 'SYSADM')
  AND p.page_url IN (
    '/upload', '/upload/form', 
    '/dashboard', '/dashboard/form', 
    '/pic-request', 
    '/admin/request', '/admin/request/form', 
    '/admin/pic', '/admin/pic/form', 
    '/capaian', '/capaian/form'
  )
ON DUPLICATE KEY UPDATE action_code = VALUES(action_code);

INSERT INTO app_role_page (role_id, page_id, action_code, added_by, added_date)
SELECT 
  r.role_id, 
  p.page_id, 
  m.action_code, 
  'SYSTEM', 
  NOW()
FROM app_role r
JOIN (
  SELECT '/upload'        AS page_url, 'READ'          AS action_code UNION ALL
  SELECT '/upload/form'   AS page_url, 'SUBMIT,DELETE' AS action_code UNION ALL
  SELECT '/dashboard'     AS page_url, 'READ'          AS action_code UNION ALL
  SELECT '/dashboard/form'AS page_url, 'DELETE'        AS action_code UNION ALL
  SELECT '/pic-request'   AS page_url, 'READ,SUBMIT'   AS action_code UNION ALL
  SELECT '/capaian'       AS page_url, 'READ'          AS action_code UNION ALL
  SELECT '/capaian/form'  AS page_url, 'SUBMIT'        AS action_code
) m
JOIN app_page p ON p.page_url = m.page_url
WHERE r.role_name = 'USER'
ON DUPLICATE KEY UPDATE action_code = VALUES(action_code);

INSERT INTO app_menu (menu_id, menu_name, page_id, menu_icon, menu_order, active_flag, parent_menu_id, created_by, created_date) VALUES
('101', 'KPI',           NULL,  'bi-clipboard-data', 20, 'Y', NULL,  'SYSTEM', NOW()),
('102', 'Upload File',   '101', 'bi-cloud-arrow-up', 10, 'Y', '101', 'SYSTEM', NOW()),
('103', 'Dashboard KPI', '103', 'bi-grid-3x3-gap',   20, 'Y', '101', 'SYSTEM', NOW()),
('104', 'Requested',     '106', 'bi-inbox',          30, 'Y', '101', 'SYSTEM', NOW()),
('105', 'PIC Management', '108', 'bi-person-badge', 25, 'Y', '101', 'SYSTEM', NOW()),
('106', 'Capaian KPI',   '110', 'bi-bar-chart-line', 15, 'Y', '101', 'SYSTEM', NOW())
ON DUPLICATE KEY UPDATE
  menu_name      = VALUES(menu_name),
  page_id        = VALUES(page_id),
  menu_icon      = VALUES(menu_icon),
  menu_order     = VALUES(menu_order),
  parent_menu_id = VALUES(parent_menu_id);

INSERT INTO app_role_menu (role_id, menu_id, added_by, added_date)
SELECT r.role_id, m.menu_id, 'SYSTEM', NOW()
FROM app_role r
CROSS JOIN app_menu m
WHERE r.role_name IN ('ADMIN', 'SYSADM')
  AND m.menu_id IN ('101', '102', '103', '104', '105', '106')
ON DUPLICATE KEY UPDATE added_date = VALUES(added_date);

INSERT INTO app_role_menu (role_id, menu_id, added_by, added_date)
SELECT r.role_id, m.menu_id, 'SYSTEM', NOW()
FROM app_role r
CROSS JOIN app_menu m
WHERE r.role_name = 'USER'
  AND m.menu_id IN ('101', '102', '103', '106')
ON DUPLICATE KEY UPDATE added_date = VALUES(added_date);

INSERT INTO app_cat (cat_type, cat_value, cat_label, cat_other1, is_active, order_by) VALUES
('JOB_SCHEDULE', 'KPI_YEAR_ROLLOVER', 'Rollover Tahun KPI', '0 0 1 * * ?', 'Y', 8)
ON DUPLICATE KEY UPDATE
  cat_label  = VALUES(cat_label),
  cat_other1 = VALUES(cat_other1),
  is_active  = VALUES(is_active),
  order_by   = VALUES(order_by);

COMMIT;
