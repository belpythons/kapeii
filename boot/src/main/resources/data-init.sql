-- ============================================================
-- H2 Seed Data â€” data-init.sql
-- Auto-executed on H2 profile startup via spring.sql.init
-- All statements use MERGE INTO for idempotent re-runs.
-- ============================================================
-- ------------------------------------------------------------
-- APP_PARAMETER
-- ------------------------------------------------------------
MERGE INTO app_parameter (param_id, param_value, param_desc) KEY (param_id)
VALUES (
        'APP_NAME',
        'PTB Skeleton Apps',
        'Application display name'
    );
MERGE INTO app_parameter (param_id, param_value, param_desc) KEY (param_id)
VALUES (
        'MAIL_FROM',
        'noreply@example.com',
        'Default From: address used by MailJob when sending queued mail'
    );
MERGE INTO app_parameter (param_id, param_value, param_desc) KEY (param_id)
VALUES (
        'ADMIN_MAIL',
        '',
        'Recipient(s) for unhandled-exception notifications. Comma-separated. Leave empty to disable.'
    );
MERGE INTO app_parameter (param_id, param_value, param_desc) KEY (param_id)
VALUES (
        'MAIL_SERVER',
        'host=smtp.example.com,port=587,user=,password=,starttls=true',
        'SMTP relay used by MailJob. Comma-separated key=value: host, port, user, password, starttls'
    );
-- ------------------------------------------------------------
-- APP_CAT â€” BOOL type (used by Y/N select fields in all forms)
-- ------------------------------------------------------------
MERGE INTO app_cat (
    cat_type,
    cat_value,
    cat_label,
    is_active,
    order_by
) KEY (cat_type, cat_value)
VALUES ('BOOL', 'Y', 'Yes', 'Y', 1);
MERGE INTO app_cat (
    cat_type,
    cat_value,
    cat_label,
    is_active,
    order_by
) KEY (cat_type, cat_value)
VALUES ('BOOL', 'N', 'No', 'Y', 2);
-- ------------------------------------------------------------
-- APP_CAT â€” JOB_SCHEDULE type (used by AppJob.jobSchedule)
-- cat_other1 holds the Quartz cron expression; edit in the catalog UI to retune.
-- ------------------------------------------------------------
MERGE INTO app_cat (cat_type, cat_value, cat_label, cat_other1, is_active, order_by)
KEY (cat_type, cat_value) VALUES ('JOB_SCHEDULE', 'MIN',     'Every Minute', '0 * * * * ?',   'Y', 1);
MERGE INTO app_cat (cat_type, cat_value, cat_label, cat_other1, is_active, order_by)
KEY (cat_type, cat_value) VALUES ('JOB_SCHEDULE', 'HOUR',    'Hourly',       '0 0 * * * ?',   'Y', 2);
MERGE INTO app_cat (cat_type, cat_value, cat_label, cat_other1, is_active, order_by)
KEY (cat_type, cat_value) VALUES ('JOB_SCHEDULE', 'DAILY',   'Daily',        '0 0 0 * * ?',   'Y', 3);
MERGE INTO app_cat (cat_type, cat_value, cat_label, cat_other1, is_active, order_by)
KEY (cat_type, cat_value) VALUES ('JOB_SCHEDULE', 'WEEKLY',  'Weekly',       '0 0 0 ? * MON', 'Y', 4);
MERGE INTO app_cat (cat_type, cat_value, cat_label, cat_other1, is_active, order_by)
KEY (cat_type, cat_value) VALUES ('JOB_SCHEDULE', 'MONTHLY', 'Monthly',      '0 0 0 1 * ?',   'Y', 5);
MERGE INTO app_cat (cat_type, cat_value, cat_label, cat_other1, is_active, order_by)
KEY (cat_type, cat_value) VALUES ('JOB_SCHEDULE', 'YEARLY',  'Yearly',       '0 0 0 1 1 ?',   'Y', 6);
-- Special schedule for MailJob â€” drains the AppMail queue every minute.
-- Bound to MailJob.class via MailJobRegistration (registry override in AppSchedulerService).
MERGE INTO app_cat (cat_type, cat_value, cat_label, cat_other1, is_active, order_by)
KEY (cat_type, cat_value) VALUES ('JOB_SCHEDULE', 'MAIL',    'Mail Sender',  '0 * * * * ?',   'Y', 7);
-- Rollover struktur department/section KPI_TARGET_T ke tahun berjalan.
-- Bound to KpiYearRolloverJob.class via KpiNativeJobRegistration.
MERGE INTO app_cat (cat_type, cat_value, cat_label, cat_other1, is_active, order_by)
KEY (cat_type, cat_value) VALUES ('JOB_SCHEDULE', 'KPI_YEAR_ROLLOVER', 'Rollover Tahun KPI', '0 0 1 * * ?', 'Y', 8);
-- ------------------------------------------------------------
-- APP_CAT â€” PAGE_ACTION (drives per-page action grants in app_role_page.action_code)
-- ------------------------------------------------------------
MERGE INTO app_cat (cat_type, cat_value, cat_label, is_active, order_by)
KEY (cat_type, cat_value) VALUES ('PAGE_ACTION', 'READ',   'Read',   'Y', 10);
MERGE INTO app_cat (cat_type, cat_value, cat_label, is_active, order_by)
KEY (cat_type, cat_value) VALUES ('PAGE_ACTION', 'CREATE', 'Create', 'Y', 20);
MERGE INTO app_cat (cat_type, cat_value, cat_label, is_active, order_by)
KEY (cat_type, cat_value) VALUES ('PAGE_ACTION', 'UPDATE', 'Update', 'Y', 30);
MERGE INTO app_cat (cat_type, cat_value, cat_label, is_active, order_by)
KEY (cat_type, cat_value) VALUES ('PAGE_ACTION', 'DELETE', 'Delete', 'Y', 40);
MERGE INTO app_cat (cat_type, cat_value, cat_label, is_active, order_by)
KEY (cat_type, cat_value) VALUES ('PAGE_ACTION', 'ADD',    'Add',    'Y', 50);
MERGE INTO app_cat (cat_type, cat_value, cat_label, is_active, order_by)
KEY (cat_type, cat_value) VALUES ('PAGE_ACTION', 'REMOVE', 'Remove', 'Y', 60);
MERGE INTO app_cat (cat_type, cat_value, cat_label, is_active, order_by)
KEY (cat_type, cat_value) VALUES ('PAGE_ACTION', 'SUBMIT', 'Submit', 'Y', 70);
-- ------------------------------------------------------------
-- APP_ROLE
-- ------------------------------------------------------------
MERGE INTO app_role (
    role_id,
    role_name,
    role_desc,
    active_flag,
    created_by,
    created_date
) KEY (role_id)
VALUES (
        1,
        'ADMIN',
        'Full system administrator',
        'Y',
        'system',
        CURRENT_TIMESTAMP
    );
MERGE INTO app_role (
    role_id,
    role_name,
    role_desc,
    active_flag,
    created_by,
    created_date
) KEY (role_id)
VALUES (
        2,
        'SYSADM',
        'System administration',
        'Y',
        'system',
        CURRENT_TIMESTAMP
    );
MERGE INTO app_role (
    role_id,
    role_name,
    role_desc,
    active_flag,
    created_by,
    created_date
) KEY (role_id)
VALUES (
        3,
        'USER',
        'Karyawan / Standard User',
        'Y',
        'system',
        CURRENT_TIMESTAMP
    );
-- ------------------------------------------------------------
-- APP_PAGE
-- ------------------------------------------------------------
MERGE INTO app_page (
    page_id,
    page_name,
    page_url,
    page_desc,
    active_flag,
    created_by,
    created_date
) KEY (page_id)
VALUES (
        1,
        'User Management',
        '/admin/user',
        'View user list',
        'Y',
        'system',
        CURRENT_TIMESTAMP
    );
MERGE INTO app_page (
    page_id,
    page_name,
    page_url,
    page_desc,
    active_flag,
    created_by,
    created_date
) KEY (page_id)
VALUES (
        2,
        'User Form',
        '/admin/user/form',
        'Create / edit / delete users',
        'Y',
        'system',
        CURRENT_TIMESTAMP
    );
MERGE INTO app_page (
    page_id,
    page_name,
    page_url,
    page_desc,
    active_flag,
    created_by,
    created_date
) KEY (page_id)
VALUES (
        3,
        'Role Management',
        '/admin/role',
        'View role list',
        'Y',
        'system',
        CURRENT_TIMESTAMP
    );
MERGE INTO app_page (
    page_id,
    page_name,
    page_url,
    page_desc,
    active_flag,
    created_by,
    created_date
) KEY (page_id)
VALUES (
        4,
        'Role Form',
        '/admin/role/form',
        'Create / edit / delete roles',
        'Y',
        'system',
        CURRENT_TIMESTAMP
    );
MERGE INTO app_page (
    page_id,
    page_name,
    page_url,
    page_desc,
    active_flag,
    created_by,
    created_date
) KEY (page_id)
VALUES (
        5,
        'Page Management',
        '/admin/page',
        'View page list',
        'Y',
        'system',
        CURRENT_TIMESTAMP
    );
MERGE INTO app_page (
    page_id,
    page_name,
    page_url,
    page_desc,
    active_flag,
    created_by,
    created_date
) KEY (page_id)
VALUES (
        6,
        'Page Form',
        '/admin/page/form',
        'Create / edit / delete pages',
        'Y',
        'system',
        CURRENT_TIMESTAMP
    );
MERGE INTO app_page (
    page_id,
    page_name,
    page_url,
    page_desc,
    active_flag,
    created_by,
    created_date
) KEY (page_id)
VALUES (
        7,
        'Menu Management',
        '/admin/menu',
        'View menu list',
        'Y',
        'system',
        CURRENT_TIMESTAMP
    );
MERGE INTO app_page (
    page_id,
    page_name,
    page_url,
    page_desc,
    active_flag,
    created_by,
    created_date
) KEY (page_id)
VALUES (
        8,
        'Menu Form',
        '/admin/menu/form',
        'Create / edit / delete menus',
        'Y',
        'system',
        CURRENT_TIMESTAMP
    );
MERGE INTO app_page (
    page_id,
    page_name,
    page_url,
    page_desc,
    active_flag,
    created_by,
    created_date
) KEY (page_id)
VALUES (
        9,
        'Activity Log',
        '/admin/log',
        'View activity log',
        'Y',
        'system',
        CURRENT_TIMESTAMP
    );
MERGE INTO app_page (
    page_id,
    page_name,
    page_url,
    page_desc,
    active_flag,
    created_by,
    created_date
) KEY (page_id)
VALUES (
        10,
        'Parameters',
        '/admin/parameter',
        'View parameter list',
        'Y',
        'system',
        CURRENT_TIMESTAMP
    );
MERGE INTO app_page (
    page_id,
    page_name,
    page_url,
    page_desc,
    active_flag,
    created_by,
    created_date
) KEY (page_id)
VALUES (
        11,
        'Parameter Form',
        '/admin/parameter/form',
        'Edit parameters',
        'Y',
        'system',
        CURRENT_TIMESTAMP
    );
MERGE INTO app_page (
    page_id,
    page_name,
    page_url,
    page_desc,
    active_flag,
    created_by,
    created_date
) KEY (page_id)
VALUES (
        12,
        'Catalog Management',
        '/admin/cat',
        'View catalog list',
        'Y',
        'system',
        CURRENT_TIMESTAMP
    );
MERGE INTO app_page (
    page_id,
    page_name,
    page_url,
    page_desc,
    active_flag,
    created_by,
    created_date
) KEY (page_id)
VALUES (
        13,
        'Catalog Form',
        '/admin/cat/form',
        'Create / edit / delete catalog entries',
        'Y',
        'system',
        CURRENT_TIMESTAMP
    );
MERGE INTO app_page (
    page_id,
    page_name,
    page_url,
    page_desc,
    active_flag,
    created_by,
    created_date
) KEY (page_id)
VALUES (
        14,
        'Error Log',
        '/admin/error',
        'View captured application errors',
        'Y',
        'system',
        CURRENT_TIMESTAMP
    );
MERGE INTO app_page (
    page_id,
    page_name,
    page_url,
    page_desc,
    active_flag,
    created_by,
    created_date
) KEY (page_id)
VALUES (
        15,
        'Job Management',
        '/admin/job',
        'View scheduled job list',
        'Y',
        'system',
        CURRENT_TIMESTAMP
    );
MERGE INTO app_page (
    page_id,
    page_name,
    page_url,
    page_desc,
    active_flag,
    created_by,
    created_date
) KEY (page_id)
VALUES (
        16,
        'Job Form',
        '/admin/job/form',
        'Create / edit / delete scheduled jobs',
        'Y',
        'system',
        CURRENT_TIMESTAMP
    );
MERGE INTO app_page (
    page_id,
    page_name,
    page_url,
    page_desc,
    active_flag,
    created_by,
    created_date
) KEY (page_id)
VALUES (
        17,
        'Scheduler Monitor',
        '/admin/scheduler',
        'Monitor and start/stop Quartz schedulers',
        'Y',
        'system',
        CURRENT_TIMESTAMP
    );
MERGE INTO app_page (
    page_id,
    page_name,
    page_url,
    page_desc,
    active_flag,
    created_by,
    created_date
) KEY (page_id)
VALUES (
        18,
        'Mail Log',
        '/admin/mail',
        'View outbound email queue and delivery status',
        'Y',
        'system',
        CURRENT_TIMESTAMP
    );
MERGE INTO app_page (
    page_id,
    page_name,
    page_url,
    page_desc,
    active_flag,
    created_by,
    created_date
) KEY (page_id)
VALUES (
        101,
        'Upload File',
        '/upload',
        'Unggah dokumen KPI sesuai penanggungan',
        'Y',
        'system',
        CURRENT_TIMESTAMP
    );
MERGE INTO app_page (
    page_id,
    page_name,
    page_url,
    page_desc,
    active_flag,
    created_by,
    created_date
) KEY (page_id)
VALUES (
        102,
        'Upload File Action',
        '/upload/form',
        'Aksi unggah / hapus dokumen',
        'Y',
        'system',
        CURRENT_TIMESTAMP
    );
MERGE INTO app_page (
    page_id,
    page_name,
    page_url,
    page_desc,
    active_flag,
    created_by,
    created_date
) KEY (page_id)
VALUES (
        103,
        'Dashboard KPI',
        '/dashboard',
        'Rekap dokumen KPI seluruh unit kerja',
        'Y',
        'system',
        CURRENT_TIMESTAMP
    );
MERGE INTO app_page (
    page_id,
    page_name,
    page_url,
    page_desc,
    active_flag,
    created_by,
    created_date
) KEY (page_id)
VALUES (
        104,
        'Dashboard KPI Action',
        '/dashboard/form',
        'Aksi hapus dokumen dari dashboard',
        'Y',
        'system',
        CURRENT_TIMESTAMP
    );
MERGE INTO app_page (
    page_id,
    page_name,
    page_url,
    page_desc,
    active_flag,
    created_by,
    created_date
) KEY (page_id)
VALUES (
        105,
        'Request PIC',
        '/pic-request',
        'Pengajuan penanggungan department / section',
        'Y',
        'system',
        CURRENT_TIMESTAMP
    );
MERGE INTO app_page (
    page_id,
    page_name,
    page_url,
    page_desc,
    active_flag,
    created_by,
    created_date
) KEY (page_id)
VALUES (
        106,
        'PIC Request Approval',
        '/admin/request',
        'Daftar pengajuan PIC menunggu persetujuan',
        'Y',
        'system',
        CURRENT_TIMESTAMP
    );
MERGE INTO app_page (
    page_id,
    page_name,
    page_url,
    page_desc,
    active_flag,
    created_by,
    created_date
) KEY (page_id)
VALUES (
        107,
        'PIC Request Action',
        '/admin/request/form',
        'Aksi setujui / tolak pengajuan PIC',
        'Y',
        'system',
        CURRENT_TIMESTAMP
    );
MERGE INTO app_page (
    page_id,
    page_name,
    page_url,
    page_desc,
    active_flag,
    created_by,
    created_date
) KEY (page_id)
VALUES (
        108,
        'PIC Management',
        '/admin/pic',
        'Cari PIC di LDAP, kelola department/section yang jadi tanggung jawabnya',
        'Y',
        'system',
        CURRENT_TIMESTAMP
    );
MERGE INTO app_page (
    page_id,
    page_name,
    page_url,
    page_desc,
    active_flag,
    created_by,
    created_date
) KEY (page_id)
VALUES (
        109,
        'PIC Management Action',
        '/admin/pic/form',
        'Aksi tambah / cabut penanggungan PIC',
        'Y',
        'system',
        CURRENT_TIMESTAMP
    );
-- ------------------------------------------------------------
-- APP_MENU  (3-level tree: Administration > System Adm. > items)
-- ------------------------------------------------------------
-- Level 1
MERGE INTO app_menu (
    menu_id,
    menu_name,
    page_id,
    menu_icon,
    menu_order,
    active_flag,
    parent_menu_id,
    created_by,
    created_date
) KEY (menu_id)
VALUES (
        1,
        'Administration',
        NULL,
        'bi-gear-wide-connected',
        10,
        'Y',
        NULL,
        'system',
        CURRENT_TIMESTAMP
    );
-- Level 2
MERGE INTO app_menu (
    menu_id,
    menu_name,
    page_id,
    menu_icon,
    menu_order,
    active_flag,
    parent_menu_id,
    created_by,
    created_date
) KEY (menu_id)
VALUES (
        2,
        'System Adm.',
        NULL,
        'bi-sliders',
        10,
        'Y',
        1,
        'system',
        CURRENT_TIMESTAMP
    );
-- Level 3
MERGE INTO app_menu (
    menu_id,
    menu_name,
    page_id,
    menu_icon,
    menu_order,
    active_flag,
    parent_menu_id,
    created_by,
    created_date
) KEY (menu_id)
VALUES (
        3,
        'User Management',
        1,
        'bi-people-fill',
        10,
        'Y',
        2,
        'system',
        CURRENT_TIMESTAMP
    );
MERGE INTO app_menu (
    menu_id,
    menu_name,
    page_id,
    menu_icon,
    menu_order,
    active_flag,
    parent_menu_id,
    created_by,
    created_date
) KEY (menu_id)
VALUES (
        4,
        'Role Management',
        3,
        'bi-shield-check',
        20,
        'Y',
        2,
        'system',
        CURRENT_TIMESTAMP
    );
MERGE INTO app_menu (
    menu_id,
    menu_name,
    page_id,
    menu_icon,
    menu_order,
    active_flag,
    parent_menu_id,
    created_by,
    created_date
) KEY (menu_id)
VALUES (
        5,
        'Page Management',
        5,
        'bi-file-earmark',
        30,
        'Y',
        2,
        'system',
        CURRENT_TIMESTAMP
    );
MERGE INTO app_menu (
    menu_id,
    menu_name,
    page_id,
    menu_icon,
    menu_order,
    active_flag,
    parent_menu_id,
    created_by,
    created_date
) KEY (menu_id)
VALUES (
        6,
        'Menu Management',
        7,
        'bi-layout-sidebar',
        40,
        'Y',
        2,
        'system',
        CURRENT_TIMESTAMP
    );
MERGE INTO app_menu (
    menu_id,
    menu_name,
    page_id,
    menu_icon,
    menu_order,
    active_flag,
    parent_menu_id,
    created_by,
    created_date
) KEY (menu_id)
VALUES (
        7,
        'Activity Log',
        9,
        'bi-journal-text',
        50,
        'Y',
        2,
        'system',
        CURRENT_TIMESTAMP
    );
MERGE INTO app_menu (
    menu_id,
    menu_name,
    page_id,
    menu_icon,
    menu_order,
    active_flag,
    parent_menu_id,
    created_by,
    created_date
) KEY (menu_id)
VALUES (
        8,
        'Parameters',
        10,
        'bi-sliders2',
        60,
        'Y',
        2,
        'system',
        CURRENT_TIMESTAMP
    );
MERGE INTO app_menu (
    menu_id,
    menu_name,
    page_id,
    menu_icon,
    menu_order,
    active_flag,
    parent_menu_id,
    created_by,
    created_date
) KEY (menu_id)
VALUES (
        9,
        'Catalog',
        12,
        'bi-tags-fill',
        70,
        'Y',
        2,
        'system',
        CURRENT_TIMESTAMP
    );
MERGE INTO app_menu (
    menu_id,
    menu_name,
    page_id,
    menu_icon,
    menu_order,
    active_flag,
    parent_menu_id,
    created_by,
    created_date
) KEY (menu_id)
VALUES (
        10,
        'Error Log',
        14,
        'bi-bug-fill',
        80,
        'Y',
        2,
        'system',
        CURRENT_TIMESTAMP
    );
MERGE INTO app_menu (
    menu_id,
    menu_name,
    page_id,
    menu_icon,
    menu_order,
    active_flag,
    parent_menu_id,
    created_by,
    created_date
) KEY (menu_id)
VALUES (
        11,
        'Job Management',
        15,
        'bi-clock-history',
        90,
        'Y',
        2,
        'system',
        CURRENT_TIMESTAMP
    );
MERGE INTO app_menu (
    menu_id,
    menu_name,
    page_id,
    menu_icon,
    menu_order,
    active_flag,
    parent_menu_id,
    created_by,
    created_date
) KEY (menu_id)
VALUES (
        12,
        'Scheduler Monitor',
        17,
        'bi-stopwatch',
        100,
        'Y',
        2,
        'system',
        CURRENT_TIMESTAMP
    );
MERGE INTO app_menu (
    menu_id,
    menu_name,
    page_id,
    menu_icon,
    menu_order,
    active_flag,
    parent_menu_id,
    created_by,
    created_date
) KEY (menu_id)
VALUES (
        13,
        'Mail Log',
        18,
        'bi-envelope-paper',
        110,
        'Y',
        2,
        'system',
        CURRENT_TIMESTAMP
    );
MERGE INTO app_menu (
    menu_id,
    menu_name,
    page_id,
    menu_icon,
    menu_order,
    active_flag,
    parent_menu_id,
    created_by,
    created_date
) KEY (menu_id)
VALUES (
        101,
        'KPI',
        NULL,
        'bi-clipboard-data',
        20,
        'Y',
        NULL,
        'system',
        CURRENT_TIMESTAMP
    );
MERGE INTO app_menu (
    menu_id,
    menu_name,
    page_id,
    menu_icon,
    menu_order,
    active_flag,
    parent_menu_id,
    created_by,
    created_date
) KEY (menu_id)
VALUES (
        102,
        'Upload File',
        101,
        'bi-cloud-arrow-up',
        10,
        'Y',
        101,
        'system',
        CURRENT_TIMESTAMP
    );
MERGE INTO app_menu (
    menu_id,
    menu_name,
    page_id,
    menu_icon,
    menu_order,
    active_flag,
    parent_menu_id,
    created_by,
    created_date
) KEY (menu_id)
VALUES (
        103,
        'Dashboard KPI',
        103,
        'bi-grid-3x3-gap',
        20,
        'Y',
        101,
        'system',
        CURRENT_TIMESTAMP
    );
MERGE INTO app_menu (
    menu_id,
    menu_name,
    page_id,
    menu_icon,
    menu_order,
    active_flag,
    parent_menu_id,
    created_by,
    created_date
) KEY (menu_id)
VALUES (
        104,
        'Requested',
        106,
        'bi-inbox',
        30,
        'Y',
        101,
        'system',
        CURRENT_TIMESTAMP
    );
MERGE INTO app_menu (
    menu_id,
    menu_name,
    page_id,
    menu_icon,
    menu_order,
    active_flag,
    parent_menu_id,
    created_by,
    created_date
) KEY (menu_id)
VALUES (
        105,
        'PIC Management',
        108,
        'bi-person-badge',
        25,
        'Y',
        101,
        'system',
        CURRENT_TIMESTAMP
    );
-- ------------------------------------------------------------
-- APP_ROLE_PAGE â€” ADMIN and SYSADM get all pages
-- ------------------------------------------------------------
MERGE INTO app_role_page (role_id, page_id, action_code, added_by, added_date) KEY (role_id, page_id)
VALUES (1, 1, 'READ,CREATE,UPDATE,DELETE,ADD,REMOVE,SUBMIT', 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_page (role_id, page_id, action_code, added_by, added_date) KEY (role_id, page_id)
VALUES (1, 2, 'READ,CREATE,UPDATE,DELETE,ADD,REMOVE,SUBMIT', 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_page (role_id, page_id, action_code, added_by, added_date) KEY (role_id, page_id)
VALUES (1, 3, 'READ,CREATE,UPDATE,DELETE,ADD,REMOVE,SUBMIT', 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_page (role_id, page_id, action_code, added_by, added_date) KEY (role_id, page_id)
VALUES (1, 4, 'READ,CREATE,UPDATE,DELETE,ADD,REMOVE,SUBMIT', 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_page (role_id, page_id, action_code, added_by, added_date) KEY (role_id, page_id)
VALUES (1, 5, 'READ,CREATE,UPDATE,DELETE,ADD,REMOVE,SUBMIT', 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_page (role_id, page_id, action_code, added_by, added_date) KEY (role_id, page_id)
VALUES (1, 6, 'READ,CREATE,UPDATE,DELETE,ADD,REMOVE,SUBMIT', 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_page (role_id, page_id, action_code, added_by, added_date) KEY (role_id, page_id)
VALUES (1, 7, 'READ,CREATE,UPDATE,DELETE,ADD,REMOVE,SUBMIT', 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_page (role_id, page_id, action_code, added_by, added_date) KEY (role_id, page_id)
VALUES (1, 8, 'READ,CREATE,UPDATE,DELETE,ADD,REMOVE,SUBMIT', 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_page (role_id, page_id, action_code, added_by, added_date) KEY (role_id, page_id)
VALUES (1, 9, 'READ,CREATE,UPDATE,DELETE,ADD,REMOVE,SUBMIT', 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_page (role_id, page_id, action_code, added_by, added_date) KEY (role_id, page_id)
VALUES (1, 10, 'READ,CREATE,UPDATE,DELETE,ADD,REMOVE,SUBMIT', 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_page (role_id, page_id, action_code, added_by, added_date) KEY (role_id, page_id)
VALUES (1, 11, 'READ,CREATE,UPDATE,DELETE,ADD,REMOVE,SUBMIT', 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_page (role_id, page_id, action_code, added_by, added_date) KEY (role_id, page_id)
VALUES (1, 12, 'READ,CREATE,UPDATE,DELETE,ADD,REMOVE,SUBMIT', 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_page (role_id, page_id, action_code, added_by, added_date) KEY (role_id, page_id)
VALUES (1, 13, 'READ,CREATE,UPDATE,DELETE,ADD,REMOVE,SUBMIT', 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_page (role_id, page_id, action_code, added_by, added_date) KEY (role_id, page_id)
VALUES (1, 14, 'READ,CREATE,UPDATE,DELETE,ADD,REMOVE,SUBMIT', 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_page (role_id, page_id, action_code, added_by, added_date) KEY (role_id, page_id)
VALUES (1, 15, 'READ,CREATE,UPDATE,DELETE,ADD,REMOVE,SUBMIT', 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_page (role_id, page_id, action_code, added_by, added_date) KEY (role_id, page_id)
VALUES (1, 16, 'READ,CREATE,UPDATE,DELETE,ADD,REMOVE,SUBMIT', 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_page (role_id, page_id, action_code, added_by, added_date) KEY (role_id, page_id)
VALUES (1, 17, 'READ,CREATE,UPDATE,DELETE,ADD,REMOVE,SUBMIT', 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_page (role_id, page_id, action_code, added_by, added_date) KEY (role_id, page_id)
VALUES (1, 18, 'READ,CREATE,UPDATE,DELETE,ADD,REMOVE,SUBMIT', 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_page (role_id, page_id, action_code, added_by, added_date) KEY (role_id, page_id)
VALUES (2, 1, 'READ,CREATE,UPDATE,DELETE,ADD,REMOVE,SUBMIT', 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_page (role_id, page_id, action_code, added_by, added_date) KEY (role_id, page_id)
VALUES (2, 2, 'READ,CREATE,UPDATE,DELETE,ADD,REMOVE,SUBMIT', 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_page (role_id, page_id, action_code, added_by, added_date) KEY (role_id, page_id)
VALUES (2, 3, 'READ,CREATE,UPDATE,DELETE,ADD,REMOVE,SUBMIT', 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_page (role_id, page_id, action_code, added_by, added_date) KEY (role_id, page_id)
VALUES (2, 4, 'READ,CREATE,UPDATE,DELETE,ADD,REMOVE,SUBMIT', 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_page (role_id, page_id, action_code, added_by, added_date) KEY (role_id, page_id)
VALUES (2, 5, 'READ,CREATE,UPDATE,DELETE,ADD,REMOVE,SUBMIT', 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_page (role_id, page_id, action_code, added_by, added_date) KEY (role_id, page_id)
VALUES (2, 6, 'READ,CREATE,UPDATE,DELETE,ADD,REMOVE,SUBMIT', 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_page (role_id, page_id, action_code, added_by, added_date) KEY (role_id, page_id)
VALUES (2, 7, 'READ,CREATE,UPDATE,DELETE,ADD,REMOVE,SUBMIT', 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_page (role_id, page_id, action_code, added_by, added_date) KEY (role_id, page_id)
VALUES (2, 8, 'READ,CREATE,UPDATE,DELETE,ADD,REMOVE,SUBMIT', 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_page (role_id, page_id, action_code, added_by, added_date) KEY (role_id, page_id)
VALUES (2, 9, 'READ,CREATE,UPDATE,DELETE,ADD,REMOVE,SUBMIT', 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_page (role_id, page_id, action_code, added_by, added_date) KEY (role_id, page_id)
VALUES (2, 10, 'READ,CREATE,UPDATE,DELETE,ADD,REMOVE,SUBMIT', 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_page (role_id, page_id, action_code, added_by, added_date) KEY (role_id, page_id)
VALUES (2, 11, 'READ,CREATE,UPDATE,DELETE,ADD,REMOVE,SUBMIT', 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_page (role_id, page_id, action_code, added_by, added_date) KEY (role_id, page_id)
VALUES (2, 12, 'READ,CREATE,UPDATE,DELETE,ADD,REMOVE,SUBMIT', 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_page (role_id, page_id, action_code, added_by, added_date) KEY (role_id, page_id)
VALUES (2, 13, 'READ,CREATE,UPDATE,DELETE,ADD,REMOVE,SUBMIT', 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_page (role_id, page_id, action_code, added_by, added_date) KEY (role_id, page_id)
VALUES (2, 14, 'READ,CREATE,UPDATE,DELETE,ADD,REMOVE,SUBMIT', 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_page (role_id, page_id, action_code, added_by, added_date) KEY (role_id, page_id)
VALUES (2, 15, 'READ,CREATE,UPDATE,DELETE,ADD,REMOVE,SUBMIT', 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_page (role_id, page_id, action_code, added_by, added_date) KEY (role_id, page_id)
VALUES (2, 16, 'READ,CREATE,UPDATE,DELETE,ADD,REMOVE,SUBMIT', 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_page (role_id, page_id, action_code, added_by, added_date) KEY (role_id, page_id)
VALUES (2, 17, 'READ,CREATE,UPDATE,DELETE,ADD,REMOVE,SUBMIT', 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_page (role_id, page_id, action_code, added_by, added_date) KEY (role_id, page_id)
VALUES (2, 18, 'READ,CREATE,UPDATE,DELETE,ADD,REMOVE,SUBMIT', 'system', CURRENT_TIMESTAMP);
-- KPI page grants for ADMIN (1) & SYSADM (2)
MERGE INTO app_role_page (role_id, page_id, action_code, added_by, added_date) KEY (role_id, page_id)
VALUES (1, 101, 'READ,CREATE,UPDATE,DELETE,ADD,REMOVE,SUBMIT', 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_page (role_id, page_id, action_code, added_by, added_date) KEY (role_id, page_id)
VALUES (1, 102, 'READ,CREATE,UPDATE,DELETE,ADD,REMOVE,SUBMIT', 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_page (role_id, page_id, action_code, added_by, added_date) KEY (role_id, page_id)
VALUES (1, 103, 'READ,CREATE,UPDATE,DELETE,ADD,REMOVE,SUBMIT', 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_page (role_id, page_id, action_code, added_by, added_date) KEY (role_id, page_id)
VALUES (1, 104, 'READ,CREATE,UPDATE,DELETE,ADD,REMOVE,SUBMIT', 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_page (role_id, page_id, action_code, added_by, added_date) KEY (role_id, page_id)
VALUES (1, 105, 'READ,CREATE,UPDATE,DELETE,ADD,REMOVE,SUBMIT', 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_page (role_id, page_id, action_code, added_by, added_date) KEY (role_id, page_id)
VALUES (1, 106, 'READ,CREATE,UPDATE,DELETE,ADD,REMOVE,SUBMIT', 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_page (role_id, page_id, action_code, added_by, added_date) KEY (role_id, page_id)
VALUES (1, 107, 'READ,CREATE,UPDATE,DELETE,ADD,REMOVE,SUBMIT', 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_page (role_id, page_id, action_code, added_by, added_date) KEY (role_id, page_id)
VALUES (1, 108, 'READ,CREATE,UPDATE,DELETE,ADD,REMOVE,SUBMIT', 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_page (role_id, page_id, action_code, added_by, added_date) KEY (role_id, page_id)
VALUES (1, 109, 'READ,CREATE,UPDATE,DELETE,ADD,REMOVE,SUBMIT', 'system', CURRENT_TIMESTAMP);

MERGE INTO app_role_page (role_id, page_id, action_code, added_by, added_date) KEY (role_id, page_id)
VALUES (2, 101, 'READ,CREATE,UPDATE,DELETE,ADD,REMOVE,SUBMIT', 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_page (role_id, page_id, action_code, added_by, added_date) KEY (role_id, page_id)
VALUES (2, 102, 'READ,CREATE,UPDATE,DELETE,ADD,REMOVE,SUBMIT', 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_page (role_id, page_id, action_code, added_by, added_date) KEY (role_id, page_id)
VALUES (2, 103, 'READ,CREATE,UPDATE,DELETE,ADD,REMOVE,SUBMIT', 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_page (role_id, page_id, action_code, added_by, added_date) KEY (role_id, page_id)
VALUES (2, 104, 'READ,CREATE,UPDATE,DELETE,ADD,REMOVE,SUBMIT', 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_page (role_id, page_id, action_code, added_by, added_date) KEY (role_id, page_id)
VALUES (2, 105, 'READ,CREATE,UPDATE,DELETE,ADD,REMOVE,SUBMIT', 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_page (role_id, page_id, action_code, added_by, added_date) KEY (role_id, page_id)
VALUES (2, 106, 'READ,CREATE,UPDATE,DELETE,ADD,REMOVE,SUBMIT', 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_page (role_id, page_id, action_code, added_by, added_date) KEY (role_id, page_id)
VALUES (2, 107, 'READ,CREATE,UPDATE,DELETE,ADD,REMOVE,SUBMIT', 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_page (role_id, page_id, action_code, added_by, added_date) KEY (role_id, page_id)
VALUES (2, 108, 'READ,CREATE,UPDATE,DELETE,ADD,REMOVE,SUBMIT', 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_page (role_id, page_id, action_code, added_by, added_date) KEY (role_id, page_id)
VALUES (2, 109, 'READ,CREATE,UPDATE,DELETE,ADD,REMOVE,SUBMIT', 'system', CURRENT_TIMESTAMP);

-- KPI page grants for USER (3)
MERGE INTO app_role_page (role_id, page_id, action_code, added_by, added_date) KEY (role_id, page_id)
VALUES (3, 101, 'READ', 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_page (role_id, page_id, action_code, added_by, added_date) KEY (role_id, page_id)
VALUES (3, 102, 'SUBMIT,DELETE', 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_page (role_id, page_id, action_code, added_by, added_date) KEY (role_id, page_id)
VALUES (3, 103, 'READ', 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_page (role_id, page_id, action_code, added_by, added_date) KEY (role_id, page_id)
VALUES (3, 104, 'DELETE', 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_page (role_id, page_id, action_code, added_by, added_date) KEY (role_id, page_id)
VALUES (3, 105, 'READ,SUBMIT', 'system', CURRENT_TIMESTAMP);
-- ------------------------------------------------------------
-- APP_ROLE_MENU â€” ADMIN and SYSADM get all menus
-- ------------------------------------------------------------
MERGE INTO app_role_menu (role_id, menu_id, added_by, added_date) KEY (role_id, menu_id)
VALUES (1, 1, 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_menu (role_id, menu_id, added_by, added_date) KEY (role_id, menu_id)
VALUES (1, 2, 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_menu (role_id, menu_id, added_by, added_date) KEY (role_id, menu_id)
VALUES (1, 3, 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_menu (role_id, menu_id, added_by, added_date) KEY (role_id, menu_id)
VALUES (1, 4, 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_menu (role_id, menu_id, added_by, added_date) KEY (role_id, menu_id)
VALUES (1, 5, 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_menu (role_id, menu_id, added_by, added_date) KEY (role_id, menu_id)
VALUES (1, 6, 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_menu (role_id, menu_id, added_by, added_date) KEY (role_id, menu_id)
VALUES (1, 7, 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_menu (role_id, menu_id, added_by, added_date) KEY (role_id, menu_id)
VALUES (1, 8, 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_menu (role_id, menu_id, added_by, added_date) KEY (role_id, menu_id)
VALUES (1, 9, 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_menu (role_id, menu_id, added_by, added_date) KEY (role_id, menu_id)
VALUES (1, 10, 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_menu (role_id, menu_id, added_by, added_date) KEY (role_id, menu_id)
VALUES (1, 11, 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_menu (role_id, menu_id, added_by, added_date) KEY (role_id, menu_id)
VALUES (1, 12, 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_menu (role_id, menu_id, added_by, added_date) KEY (role_id, menu_id)
VALUES (1, 13, 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_menu (role_id, menu_id, added_by, added_date) KEY (role_id, menu_id)
VALUES (2, 1, 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_menu (role_id, menu_id, added_by, added_date) KEY (role_id, menu_id)
VALUES (2, 2, 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_menu (role_id, menu_id, added_by, added_date) KEY (role_id, menu_id)
VALUES (2, 3, 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_menu (role_id, menu_id, added_by, added_date) KEY (role_id, menu_id)
VALUES (2, 4, 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_menu (role_id, menu_id, added_by, added_date) KEY (role_id, menu_id)
VALUES (2, 5, 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_menu (role_id, menu_id, added_by, added_date) KEY (role_id, menu_id)
VALUES (2, 6, 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_menu (role_id, menu_id, added_by, added_date) KEY (role_id, menu_id)
VALUES (2, 7, 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_menu (role_id, menu_id, added_by, added_date) KEY (role_id, menu_id)
VALUES (2, 8, 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_menu (role_id, menu_id, added_by, added_date) KEY (role_id, menu_id)
VALUES (2, 9, 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_menu (role_id, menu_id, added_by, added_date) KEY (role_id, menu_id)
VALUES (2, 10, 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_menu (role_id, menu_id, added_by, added_date) KEY (role_id, menu_id)
VALUES (2, 11, 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_menu (role_id, menu_id, added_by, added_date) KEY (role_id, menu_id)
VALUES (2, 12, 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_menu (role_id, menu_id, added_by, added_date) KEY (role_id, menu_id)
VALUES (2, 13, 'system', CURRENT_TIMESTAMP);
-- KPI menu grants for ADMIN (1) & SYSADM (2)
MERGE INTO app_role_menu (role_id, menu_id, added_by, added_date) KEY (role_id, menu_id)
VALUES (1, 101, 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_menu (role_id, menu_id, added_by, added_date) KEY (role_id, menu_id)
VALUES (1, 102, 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_menu (role_id, menu_id, added_by, added_date) KEY (role_id, menu_id)
VALUES (1, 103, 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_menu (role_id, menu_id, added_by, added_date) KEY (role_id, menu_id)
VALUES (1, 104, 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_menu (role_id, menu_id, added_by, added_date) KEY (role_id, menu_id)
VALUES (1, 105, 'system', CURRENT_TIMESTAMP);

MERGE INTO app_role_menu (role_id, menu_id, added_by, added_date) KEY (role_id, menu_id)
VALUES (2, 101, 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_menu (role_id, menu_id, added_by, added_date) KEY (role_id, menu_id)
VALUES (2, 102, 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_menu (role_id, menu_id, added_by, added_date) KEY (role_id, menu_id)
VALUES (2, 103, 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_menu (role_id, menu_id, added_by, added_date) KEY (role_id, menu_id)
VALUES (2, 104, 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_menu (role_id, menu_id, added_by, added_date) KEY (role_id, menu_id)
VALUES (2, 105, 'system', CURRENT_TIMESTAMP);

-- KPI menu grants for USER (3)
MERGE INTO app_role_menu (role_id, menu_id, added_by, added_date) KEY (role_id, menu_id)
VALUES (3, 101, 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_menu (role_id, menu_id, added_by, added_date) KEY (role_id, menu_id)
VALUES (3, 102, 'system', CURRENT_TIMESTAMP);
MERGE INTO app_role_menu (role_id, menu_id, added_by, added_date) KEY (role_id, menu_id)
VALUES (3, 103, 'system', CURRENT_TIMESTAMP);
-- ------------------------------------------------------------
-- APP_USER
-- Fixed UUIDs so re-runs don't create duplicates.
-- Password: admin123 / user123 (BCrypt $2a$10$...)
-- ------------------------------------------------------------
MERGE INTO app_user (
    user_id,
    username,
    password,
    full_name,
    email,
    auth_type,
    active_flag,
    created_by,
    created_date
) KEY (user_id)
VALUES (
        '00000000-0000-0000-0000-000000000001',
        'admin',
        '$2a$10$ub/VgpQZ3L5Pme.NO7zHru42lm5IFJ/rjxiogDHjjXKK/mPnxZAnS',
        'Administrator',
        'admin@example.com',
        'LOCAL',
        'Y',
        'system',
        CURRENT_TIMESTAMP
    );
MERGE INTO app_user (
    user_id,
    username,
    password,
    full_name,
    email,
    auth_type,
    active_flag,
    created_by,
    created_date
) KEY (user_id)
VALUES (
        '00000000-0000-0000-0000-000000000002',
        'sysadm',
        '$2a$10$ub/VgpQZ3L5Pme.NO7zHru42lm5IFJ/rjxiogDHjjXKK/mPnxZAnS',
        'System Admin',
        'sysadm@example.com',
        'LOCAL',
        'Y',
        'system',
        CURRENT_TIMESTAMP
    );
MERGE INTO app_user (
    user_id,
    username,
    password,
    full_name,
    email,
    auth_type,
    active_flag,
    created_by,
    created_date
) KEY (user_id)
VALUES (
        '00000000-0000-0000-0000-000000000010',
        'user',
        '$2a$10$Bpe6Lz1m2320YntDO7KuCOcdM0lx9Ml5FjuLL8ntgpAPhBBTMY1X.',
        'Demo User',
        'demo@badaklng.com',
        'LOCAL',
        'Y',
        'system',
        CURRENT_TIMESTAMP
    );
-- ------------------------------------------------------------
-- APP_USER_ROLE
-- ------------------------------------------------------------
MERGE INTO app_user_role (user_id, role_id, added_by, added_date) KEY (user_id, role_id)
VALUES (
        '00000000-0000-0000-0000-000000000001',
        1,
        'system',
        CURRENT_TIMESTAMP
    );
MERGE INTO app_user_role (user_id, role_id, added_by, added_date) KEY (user_id, role_id)
VALUES (
        '00000000-0000-0000-0000-000000000002',
        2,
        'system',
        CURRENT_TIMESTAMP
    );
MERGE INTO app_user_role (user_id, role_id, added_by, added_date) KEY (user_id, role_id)
VALUES (
        '00000000-0000-0000-0000-000000000010',
        3,
        'system',
        CURRENT_TIMESTAMP
    );
-- ------------------------------------------------------------
-- Advance sequences past the highest ID currently in each table.
-- Using MAX(id)+1 makes this safe on every restart, even after
-- the UI has inserted rows beyond the original seed range.
-- ------------------------------------------------------------
ALTER SEQUENCE seq_app_role RESTART WITH (SELECT COALESCE(MAX(role_id), 0) + 1 FROM app_role);
ALTER SEQUENCE seq_app_page RESTART WITH (SELECT COALESCE(MAX(page_id), 0) + 1 FROM app_page);
ALTER SEQUENCE seq_app_menu RESTART WITH (SELECT COALESCE(MAX(menu_id), 0) + 1 FROM app_menu);
ALTER SEQUENCE seq_app_job  RESTART WITH (SELECT COALESCE(MAX(job_id),  0) + 1 FROM app_job);

-- ============================================================
-- KPI Core Schema & Tables (for H2 Local Environment)
-- ============================================================

CREATE SEQUENCE IF NOT EXISTS SEQ_KPI_PIC_REQ START WITH 1 INCREMENT BY 1;
CREATE SEQUENCE IF NOT EXISTS SEQ_KPI_DOC START WITH 1 INCREMENT BY 1;
CREATE SEQUENCE IF NOT EXISTS SEQ_KPI_DOC_HISTORY START WITH 1 INCREMENT BY 1;
CREATE SEQUENCE IF NOT EXISTS SEQ_KPI_AUDIT_LOG START WITH 1 INCREMENT BY 1;

CREATE TABLE IF NOT EXISTS KPI_TARGET_T (
    KPI_YEAR INT NOT NULL,
    TARGET_NAME VARCHAR(100) NOT NULL,
    ROW_LEVEL VARCHAR(10) NOT NULL,
    PARENT_TARGET VARCHAR(100),
    DIVISION VARCHAR(100),
    DISPLAY_ORDER INT NOT NULL,
    ACTIVE VARCHAR(1) DEFAULT 'Y' NOT NULL,
    CREATED_BY VARCHAR(50) DEFAULT 'SYSTEM' NOT NULL,
    CREATED_DATE TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL,
    UPDATED_BY VARCHAR(50),
    UPDATED_DATE TIMESTAMP,
    CONSTRAINT PK_KPI_TARGET PRIMARY KEY (KPI_YEAR, TARGET_NAME)
);

CREATE TABLE IF NOT EXISTS KPI_DOC_T (
    DOC_ID BIGINT NOT NULL,
    KPI_YEAR INT NOT NULL,
    TARGET_NAME VARCHAR(100) NOT NULL,
    PERIOD_INDEX INT NOT NULL,
    PERIOD_LABEL VARCHAR(50) NOT NULL,
    DOC_NAME VARCHAR(255) NOT NULL,
    CONTENT_TYPE VARCHAR(100) NOT NULL,
    DOC_SIZE BIGINT NOT NULL,
    DOC_SHA256 VARCHAR(64) NOT NULL,
    DOC_FILE BLOB,
    APP_FILE_ID VARCHAR(36),
    SOURCE_PATH VARCHAR(500),
    STATUS VARCHAR(1) DEFAULT 'A' NOT NULL,
    CREATED_BY VARCHAR(50) NOT NULL,
    CREATED_DATE TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL,
    UPDATED_BY VARCHAR(50),
    UPDATED_DATE TIMESTAMP,
    CONSTRAINT PK_KPI_DOC PRIMARY KEY (DOC_ID),
    CONSTRAINT UK_KPI_DOC_SLOT UNIQUE (KPI_YEAR, TARGET_NAME, PERIOD_INDEX)
);

CREATE TABLE IF NOT EXISTS KPI_DOC_HISTORY_T (
    HIST_ID BIGINT NOT NULL PRIMARY KEY,
    HIST_ACTION VARCHAR(1) NOT NULL,
    HIST_DATE TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL,
    HIST_ACTOR VARCHAR(50) NOT NULL,
    DOC_ID BIGINT NOT NULL,
    KPI_YEAR INT NOT NULL,
    TARGET_NAME VARCHAR(100) NOT NULL,
    PERIOD_INDEX INT NOT NULL,
    PERIOD_LABEL VARCHAR(50) NOT NULL,
    DOC_NAME VARCHAR(255) NOT NULL,
    CONTENT_TYPE VARCHAR(100) NOT NULL,
    DOC_SIZE BIGINT NOT NULL,
    DOC_SHA256 VARCHAR(64) NOT NULL,
    DOC_FILE BLOB,
    SOURCE_PATH VARCHAR(500),
    STATUS VARCHAR(1) NOT NULL,
    CREATED_BY VARCHAR(50) NOT NULL,
    CREATED_DATE TIMESTAMP NOT NULL,
    UPDATED_BY VARCHAR(50),
    UPDATED_DATE TIMESTAMP
);

CREATE TABLE IF NOT EXISTS KPI_ACL_USER_T (
    USERNAME VARCHAR(64) NOT NULL PRIMARY KEY,
    DISPLAY_NAME VARCHAR(100) NOT NULL,
    AUTH_MODE VARCHAR(20) DEFAULT 'LOCAL' NOT NULL,
    IS_ADMIN VARCHAR(1) DEFAULT 'N' NOT NULL,
    ACTIVE VARCHAR(1) DEFAULT 'Y' NOT NULL,
    CREATED_BY VARCHAR(50) DEFAULT 'SYSTEM' NOT NULL,
    CREATED_DATE TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL,
    UPDATED_BY VARCHAR(50),
    UPDATED_DATE TIMESTAMP
);

CREATE TABLE IF NOT EXISTS KPI_ACL_TARGET_T (
    USERNAME VARCHAR(64) NOT NULL,
    KPI_YEAR INT NOT NULL,
    TARGET_NAME VARCHAR(100) NOT NULL,
    CAN_UPLOAD VARCHAR(1) DEFAULT 'Y' NOT NULL,
    CAN_DELETE VARCHAR(1) DEFAULT 'Y' NOT NULL,
    ACTIVE VARCHAR(1) DEFAULT 'Y' NOT NULL,
    CREATED_BY VARCHAR(50) DEFAULT 'SYSTEM' NOT NULL,
    CREATED_DATE TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL,
    UPDATED_BY VARCHAR(50),
    UPDATED_DATE TIMESTAMP,
    CONSTRAINT PK_KPI_ACL_TARGET PRIMARY KEY (USERNAME, KPI_YEAR, TARGET_NAME)
);

CREATE TABLE IF NOT EXISTS KPI_AUDIT_LOG_T (
    LOG_ID BIGINT NOT NULL PRIMARY KEY,
    LOG_DATE TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL,
    ACTION VARCHAR(50) NOT NULL,
    RESULT VARCHAR(20) NOT NULL,
    DENY_REASON VARCHAR(200),
    AUTH_METHOD VARCHAR(20),
    ACTOR_USER VARCHAR(64),
    ACTOR_IP VARCHAR(50),
    KPI_YEAR INT,
    TARGET_NAME VARCHAR(100),
    PERIOD_INDEX INT,
    DOC_ID BIGINT,
    DOC_NAME VARCHAR(255),
    DOC_SIZE BIGINT,
    MESSAGE VARCHAR(500),
    USER_AGENT VARCHAR(300)
);

CREATE TABLE IF NOT EXISTS KPI_PIC_REQUEST_T (
    REQ_ID BIGINT NOT NULL PRIMARY KEY,
    USERNAME VARCHAR(64) NOT NULL,
    STATUS VARCHAR(10) DEFAULT 'PENDING' NOT NULL,
    REJECT_REASON VARCHAR(500),
    NOTIFIED VARCHAR(1) DEFAULT 'N' NOT NULL,
    CREATED_BY VARCHAR(50) NOT NULL,
    CREATED_DATE TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL,
    UPDATED_BY VARCHAR(50),
    UPDATED_DATE TIMESTAMP
);

CREATE TABLE IF NOT EXISTS KPI_PIC_REQUEST_D_T (
    REQ_ID BIGINT NOT NULL,
    TARGET_NAME VARCHAR(100) NOT NULL,
    SELECTED VARCHAR(1) DEFAULT 'Y' NOT NULL,
    CONSTRAINT PK_KPI_PIC_REQUEST_D PRIMARY KEY (REQ_ID, TARGET_NAME)
);

-- Seed Initial Target Taxonomy for 2026
MERGE INTO KPI_TARGET_T (KPI_YEAR, TARGET_NAME, ROW_LEVEL, PARENT_TARGET, DIVISION, DISPLAY_ORDER, ACTIVE)
KEY (KPI_YEAR, TARGET_NAME)
VALUES (2026, 'PRESIDENT DIRECTOR & CEO', 'MAIN', NULL, NULL, 10, 'Y');
MERGE INTO KPI_TARGET_T (KPI_YEAR, TARGET_NAME, ROW_LEVEL, PARENT_TARGET, DIVISION, DISPLAY_ORDER, ACTIVE)
KEY (KPI_YEAR, TARGET_NAME)
VALUES (2026, 'INTERNAL AUDIT DEPT', 'SUB', 'PRESIDENT DIRECTOR & CEO', 'PRESIDENT DIRECTOR & CEO', 20, 'Y');
MERGE INTO KPI_TARGET_T (KPI_YEAR, TARGET_NAME, ROW_LEVEL, PARENT_TARGET, DIVISION, DISPLAY_ORDER, ACTIVE)
KEY (KPI_YEAR, TARGET_NAME)
VALUES (2026, 'F & A DEPT', 'SUB', 'PRESIDENT DIRECTOR & CEO', 'PRESIDENT DIRECTOR & CEO', 30, 'Y');
MERGE INTO KPI_TARGET_T (KPI_YEAR, TARGET_NAME, ROW_LEVEL, PARENT_TARGET, DIVISION, DISPLAY_ORDER, ACTIVE)
KEY (KPI_YEAR, TARGET_NAME)
VALUES (2026, 'IT Section', 'SECTION', 'F & A DEPT', 'PRESIDENT DIRECTOR & CEO', 40, 'Y');
MERGE INTO KPI_TARGET_T (KPI_YEAR, TARGET_NAME, ROW_LEVEL, PARENT_TARGET, DIVISION, DISPLAY_ORDER, ACTIVE)
KEY (KPI_YEAR, TARGET_NAME)
VALUES (2026, 'Accounting Section', 'SECTION', 'F & A DEPT', 'PRESIDENT DIRECTOR & CEO', 50, 'Y');
MERGE INTO KPI_TARGET_T (KPI_YEAR, TARGET_NAME, ROW_LEVEL, PARENT_TARGET, DIVISION, DISPLAY_ORDER, ACTIVE)
KEY (KPI_YEAR, TARGET_NAME)
VALUES (2026, 'Legal Section', 'SECTION', 'PRESIDENT DIRECTOR & CEO', 'PRESIDENT DIRECTOR & CEO', 60, 'Y');

-- Seed Initial Target Taxonomy for 2025
MERGE INTO KPI_TARGET_T (KPI_YEAR, TARGET_NAME, ROW_LEVEL, PARENT_TARGET, DIVISION, DISPLAY_ORDER, ACTIVE)
KEY (KPI_YEAR, TARGET_NAME)
VALUES (2025, 'PRESIDENT DIRECTOR & CEO', 'MAIN', NULL, NULL, 10, 'Y');
MERGE INTO KPI_TARGET_T (KPI_YEAR, TARGET_NAME, ROW_LEVEL, PARENT_TARGET, DIVISION, DISPLAY_ORDER, ACTIVE)
KEY (KPI_YEAR, TARGET_NAME)
VALUES (2025, 'INTERNAL AUDIT DEPT', 'SUB', 'PRESIDENT DIRECTOR & CEO', 'PRESIDENT DIRECTOR & CEO', 20, 'Y');
MERGE INTO KPI_TARGET_T (KPI_YEAR, TARGET_NAME, ROW_LEVEL, PARENT_TARGET, DIVISION, DISPLAY_ORDER, ACTIVE)
KEY (KPI_YEAR, TARGET_NAME)
VALUES (2025, 'F & A DEPT', 'SUB', 'PRESIDENT DIRECTOR & CEO', 'PRESIDENT DIRECTOR & CEO', 30, 'Y');
MERGE INTO KPI_TARGET_T (KPI_YEAR, TARGET_NAME, ROW_LEVEL, PARENT_TARGET, DIVISION, DISPLAY_ORDER, ACTIVE)
KEY (KPI_YEAR, TARGET_NAME)
VALUES (2025, 'IT Section', 'SECTION', 'F & A DEPT', 'PRESIDENT DIRECTOR & CEO', 40, 'Y');
MERGE INTO KPI_TARGET_T (KPI_YEAR, TARGET_NAME, ROW_LEVEL, PARENT_TARGET, DIVISION, DISPLAY_ORDER, ACTIVE)
KEY (KPI_YEAR, TARGET_NAME)
VALUES (2025, 'Accounting Section', 'SECTION', 'F & A DEPT', 'PRESIDENT DIRECTOR & CEO', 50, 'Y');
MERGE INTO KPI_TARGET_T (KPI_YEAR, TARGET_NAME, ROW_LEVEL, PARENT_TARGET, DIVISION, DISPLAY_ORDER, ACTIVE)
KEY (KPI_YEAR, TARGET_NAME)
VALUES (2025, 'Legal Section', 'SECTION', 'PRESIDENT DIRECTOR & CEO', 'PRESIDENT DIRECTOR & CEO', 60, 'Y');
