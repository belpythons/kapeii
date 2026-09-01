-- ============================================================
-- Platform Seed Data — Oracle
-- Run AFTER 01_ddl.sql.  01_ddl.sql now drops and recreates the
-- schema on every run, so this seed assumes empty tables and
-- inserts with fixed IDs (matching the H2 dev seed) so re-runs
-- across environments produce the same key space.
--
-- Passwords are BCrypt hashes of: admin123
-- ============================================================
-- ------------------------------------------------------------
-- APP_PARAMETER
-- ------------------------------------------------------------
INSERT INTO app_parameter (param_id, param_value, param_desc)
VALUES (
        'APP_NAME',
        'Appl Name Here (Camel-case)',
        'Application display name shown in the header and browser title'
    );
INSERT INTO app_parameter (param_id, param_value, param_desc)
VALUES (
        'APP_OWNER',
        'PT Badak NGL',
        'Owning organization shown under the brand on the login page (login.html)'
    );
INSERT INTO app_parameter (param_id, param_value, param_desc)
VALUES (
        'APP_PHOTO_URL',
        'http://10.10.1.63/employee/',
        'Base URL for user profile photos; navbar appends "<username>.jpg". Empty = always show anonymous.svg fallback'
    );
INSERT INTO app_parameter (param_id, param_value, param_desc)
VALUES (
        'MAIL_FROM',
        'noreply@badaklng.com',
        'Default From: address used by MailJob when sending queued mail'
    );
INSERT INTO app_parameter (param_id, param_value, param_desc)
VALUES (
        'ADMIN_MAIL',
        '',
        'Recipient(s) for unhandled-exception notifications. Comma-separated. Leave empty to disable.'
    );
INSERT INTO app_parameter (param_id, param_value, param_desc)
VALUES (
        'MAIL_SERVER',
        'host=smtp.example.com,port=587,user=,password=,starttls=true',
        'SMTP relay used by MailJob. Comma-separated key=value: host, port, user, password, starttls'
    );
-- ------------------------------------------------------------
-- APP_CAT — BOOL (used by Y/N select fields in all forms)
-- ------------------------------------------------------------
INSERT INTO app_cat (
        cat_type,
        cat_value,
        cat_label,
        is_active,
        order_by
    )
VALUES ('BOOL', 'Y', 'Yes', 'Y', 1);
INSERT INTO app_cat (
        cat_type,
        cat_value,
        cat_label,
        is_active,
        order_by
    )
VALUES ('BOOL', 'N', 'No', 'Y', 2);
-- ------------------------------------------------------------
-- APP_CAT — JOB_SCHEDULE (used by AppJob.jobSchedule)
-- cat_other1 holds the Quartz cron expression; edit in the catalog UI to retune.
-- ------------------------------------------------------------
INSERT INTO app_cat (
        cat_type,
        cat_value,
        cat_label,
        cat_other1,
        is_active,
        order_by
    )
VALUES (
        'JOB_SCHEDULE',
        'MIN',
        'Every Minute',
        '0 * * * * ?',
        'Y',
        1
    );
INSERT INTO app_cat (
        cat_type,
        cat_value,
        cat_label,
        cat_other1,
        is_active,
        order_by
    )
VALUES (
        'JOB_SCHEDULE',
        'HOUR',
        'Hourly',
        '0 0 * * * ?',
        'Y',
        2
    );
INSERT INTO app_cat (
        cat_type,
        cat_value,
        cat_label,
        cat_other1,
        is_active,
        order_by
    )
VALUES (
        'JOB_SCHEDULE',
        'DAILY',
        'Daily',
        '0 0 0 * * ?',
        'Y',
        3
    );
INSERT INTO app_cat (
        cat_type,
        cat_value,
        cat_label,
        cat_other1,
        is_active,
        order_by
    )
VALUES (
        'JOB_SCHEDULE',
        'WEEKLY',
        'Weekly',
        '0 0 0 ? * MON',
        'Y',
        4
    );
INSERT INTO app_cat (
        cat_type,
        cat_value,
        cat_label,
        cat_other1,
        is_active,
        order_by
    )
VALUES (
        'JOB_SCHEDULE',
        'MONTHLY',
        'Monthly',
        '0 0 0 1 * ?',
        'Y',
        5
    );
INSERT INTO app_cat (
        cat_type,
        cat_value,
        cat_label,
        cat_other1,
        is_active,
        order_by
    )
VALUES (
        'JOB_SCHEDULE',
        'YEARLY',
        'Yearly',
        '0 0 0 1 1 ?',
        'Y',
        6
    );
-- Special schedule for MailJob — drains the AppMail queue every minute.
INSERT INTO app_cat (
        cat_type,
        cat_value,
        cat_label,
        cat_other1,
        is_active,
        order_by
    )
VALUES (
        'JOB_SCHEDULE',
        'MAIL',
        'Mail Sender',
        '0 * * * * ?',
        'Y',
        7
    );
-- ------------------------------------------------------------
-- APP_CAT — PAGE_ACTION (drives per-page action grants in app_role_page.action_code)
-- ------------------------------------------------------------
INSERT INTO app_cat (
        cat_type,
        cat_value,
        cat_label,
        is_active,
        order_by
    )
VALUES ('PAGE_ACTION', 'READ', 'Read', 'Y', 10);
INSERT INTO app_cat (
        cat_type,
        cat_value,
        cat_label,
        is_active,
        order_by
    )
VALUES ('PAGE_ACTION', 'CREATE', 'Create', 'Y', 20);
INSERT INTO app_cat (
        cat_type,
        cat_value,
        cat_label,
        is_active,
        order_by
    )
VALUES ('PAGE_ACTION', 'UPDATE', 'Update', 'Y', 30);
INSERT INTO app_cat (
        cat_type,
        cat_value,
        cat_label,
        is_active,
        order_by
    )
VALUES ('PAGE_ACTION', 'DELETE', 'Delete', 'Y', 40);
INSERT INTO app_cat (
        cat_type,
        cat_value,
        cat_label,
        is_active,
        order_by
    )
VALUES ('PAGE_ACTION', 'ADD', 'Add', 'Y', 50);
INSERT INTO app_cat (
        cat_type,
        cat_value,
        cat_label,
        is_active,
        order_by
    )
VALUES ('PAGE_ACTION', 'REMOVE', 'Remove', 'Y', 60);
INSERT INTO app_cat (
        cat_type,
        cat_value,
        cat_label,
        is_active,
        order_by
    )
VALUES ('PAGE_ACTION', 'SUBMIT', 'Submit', 'Y', 70);
-- ------------------------------------------------------------
-- APP_ROLE
-- ------------------------------------------------------------
INSERT INTO app_role (
        role_id,
        role_name,
        role_desc,
        active_flag,
        created_by,
        created_date
    )
VALUES (
        1,
        'ADMIN',
        'Full system administrator',
        'Y',
        'SYSTEM',
        SYSDATE
    );
INSERT INTO app_role (
        role_id,
        role_name,
        role_desc,
        active_flag,
        created_by,
        created_date
    )
VALUES (
        2,
        'SYSADM',
        'System administration',
        'Y',
        'SYSTEM',
        SYSDATE
    );
INSERT INTO app_role (
        role_id,
        role_name,
        role_desc,
        active_flag,
        created_by,
        created_date
    )
VALUES (
        3,
        'VIEWER',
        'Read-only access',
        'Y',
        'SYSTEM',
        SYSDATE
    );
-- ------------------------------------------------------------
-- APP_PAGE
-- ------------------------------------------------------------
INSERT INTO app_page (
        page_id,
        page_name,
        page_url,
        page_desc,
        active_flag,
        created_by,
        created_date
    )
VALUES (
        1,
        'User Management',
        '/admin/user',
        'View user list',
        'Y',
        'SYSTEM',
        SYSDATE
    );
INSERT INTO app_page (
        page_id,
        page_name,
        page_url,
        page_desc,
        active_flag,
        created_by,
        created_date
    )
VALUES (
        2,
        'User Form',
        '/admin/user/form',
        'Create / edit / delete users',
        'Y',
        'SYSTEM',
        SYSDATE
    );
INSERT INTO app_page (
        page_id,
        page_name,
        page_url,
        page_desc,
        active_flag,
        created_by,
        created_date
    )
VALUES (
        3,
        'Role Management',
        '/admin/role',
        'View role list',
        'Y',
        'SYSTEM',
        SYSDATE
    );
INSERT INTO app_page (
        page_id,
        page_name,
        page_url,
        page_desc,
        active_flag,
        created_by,
        created_date
    )
VALUES (
        4,
        'Role Form',
        '/admin/role/form',
        'Create / edit / delete roles',
        'Y',
        'SYSTEM',
        SYSDATE
    );
INSERT INTO app_page (
        page_id,
        page_name,
        page_url,
        page_desc,
        active_flag,
        created_by,
        created_date
    )
VALUES (
        5,
        'Page Management',
        '/admin/page',
        'View page list',
        'Y',
        'SYSTEM',
        SYSDATE
    );
INSERT INTO app_page (
        page_id,
        page_name,
        page_url,
        page_desc,
        active_flag,
        created_by,
        created_date
    )
VALUES (
        6,
        'Page Form',
        '/admin/page/form',
        'Create / edit / delete pages',
        'Y',
        'SYSTEM',
        SYSDATE
    );
INSERT INTO app_page (
        page_id,
        page_name,
        page_url,
        page_desc,
        active_flag,
        created_by,
        created_date
    )
VALUES (
        7,
        'Menu Management',
        '/admin/menu',
        'View menu list',
        'Y',
        'SYSTEM',
        SYSDATE
    );
INSERT INTO app_page (
        page_id,
        page_name,
        page_url,
        page_desc,
        active_flag,
        created_by,
        created_date
    )
VALUES (
        8,
        'Menu Form',
        '/admin/menu/form',
        'Create / edit / delete menus',
        'Y',
        'SYSTEM',
        SYSDATE
    );
INSERT INTO app_page (
        page_id,
        page_name,
        page_url,
        page_desc,
        active_flag,
        created_by,
        created_date
    )
VALUES (
        9,
        'Activity Log',
        '/admin/log',
        'View activity log',
        'Y',
        'SYSTEM',
        SYSDATE
    );
INSERT INTO app_page (
        page_id,
        page_name,
        page_url,
        page_desc,
        active_flag,
        created_by,
        created_date
    )
VALUES (
        10,
        'Parameters',
        '/admin/parameter',
        'View parameter list',
        'Y',
        'SYSTEM',
        SYSDATE
    );
INSERT INTO app_page (
        page_id,
        page_name,
        page_url,
        page_desc,
        active_flag,
        created_by,
        created_date
    )
VALUES (
        11,
        'Parameter Form',
        '/admin/parameter/form',
        'Edit parameters',
        'Y',
        'SYSTEM',
        SYSDATE
    );
INSERT INTO app_page (
        page_id,
        page_name,
        page_url,
        page_desc,
        active_flag,
        created_by,
        created_date
    )
VALUES (
        12,
        'Catalog Management',
        '/admin/cat',
        'View catalog list',
        'Y',
        'SYSTEM',
        SYSDATE
    );
INSERT INTO app_page (
        page_id,
        page_name,
        page_url,
        page_desc,
        active_flag,
        created_by,
        created_date
    )
VALUES (
        13,
        'Catalog Form',
        '/admin/cat/form',
        'Create / edit / delete catalog entries',
        'Y',
        'SYSTEM',
        SYSDATE
    );
INSERT INTO app_page (
        page_id,
        page_name,
        page_url,
        page_desc,
        active_flag,
        created_by,
        created_date
    )
VALUES (
        14,
        'Error Log',
        '/admin/error',
        'View captured application errors',
        'Y',
        'SYSTEM',
        SYSDATE
    );
INSERT INTO app_page (
        page_id,
        page_name,
        page_url,
        page_desc,
        active_flag,
        created_by,
        created_date
    )
VALUES (
        15,
        'Job Management',
        '/admin/job',
        'View scheduled job list',
        'Y',
        'SYSTEM',
        SYSDATE
    );
INSERT INTO app_page (
        page_id,
        page_name,
        page_url,
        page_desc,
        active_flag,
        created_by,
        created_date
    )
VALUES (
        16,
        'Job Form',
        '/admin/job/form',
        'Create / edit / delete scheduled jobs',
        'Y',
        'SYSTEM',
        SYSDATE
    );
INSERT INTO app_page (
        page_id,
        page_name,
        page_url,
        page_desc,
        active_flag,
        created_by,
        created_date
    )
VALUES (
        17,
        'Scheduler Monitor',
        '/admin/scheduler',
        'Monitor and start/stop Quartz schedulers',
        'Y',
        'SYSTEM',
        SYSDATE
    );
INSERT INTO app_page (
        page_id,
        page_name,
        page_url,
        page_desc,
        active_flag,
        created_by,
        created_date
    )
VALUES (
        18,
        'Mail Log',
        '/admin/mail',
        'View outbound email queue and delivery status',
        'Y',
        'SYSTEM',
        SYSDATE
    );
-- ------------------------------------------------------------
-- APP_MENU  (3-level tree: Administration > System Adm. > items)
-- page_id is the FK that drives the menu's link target (AppMenu.getMenuUrl
-- derives the URL from the linked AppPage); NULL = group/section menu.
-- ------------------------------------------------------------
INSERT INTO app_menu (
        menu_id,
        menu_name,
        page_id,
        menu_icon,
        menu_order,
        active_flag,
        parent_menu_id,
        created_by,
        created_date
    )
VALUES (
        1,
        'Administration',
        NULL,
        'bi-gear-wide-connected',
        10,
        'Y',
        NULL,
        'SYSTEM',
        SYSDATE
    );
INSERT INTO app_menu (
        menu_id,
        menu_name,
        page_id,
        menu_icon,
        menu_order,
        active_flag,
        parent_menu_id,
        created_by,
        created_date
    )
VALUES (
        2,
        'System Adm.',
        NULL,
        'bi-sliders',
        10,
        'Y',
        1,
        'SYSTEM',
        SYSDATE
    );
INSERT INTO app_menu (
        menu_id,
        menu_name,
        page_id,
        menu_icon,
        menu_order,
        active_flag,
        parent_menu_id,
        created_by,
        created_date
    )
VALUES (
        3,
        'User Management',
        1,
        'bi-people-fill',
        10,
        'Y',
        2,
        'SYSTEM',
        SYSDATE
    );
INSERT INTO app_menu (
        menu_id,
        menu_name,
        page_id,
        menu_icon,
        menu_order,
        active_flag,
        parent_menu_id,
        created_by,
        created_date
    )
VALUES (
        4,
        'Role Management',
        3,
        'bi-shield-check',
        20,
        'Y',
        2,
        'SYSTEM',
        SYSDATE
    );
INSERT INTO app_menu (
        menu_id,
        menu_name,
        page_id,
        menu_icon,
        menu_order,
        active_flag,
        parent_menu_id,
        created_by,
        created_date
    )
VALUES (
        5,
        'Page Management',
        5,
        'bi-file-earmark',
        30,
        'Y',
        2,
        'SYSTEM',
        SYSDATE
    );
INSERT INTO app_menu (
        menu_id,
        menu_name,
        page_id,
        menu_icon,
        menu_order,
        active_flag,
        parent_menu_id,
        created_by,
        created_date
    )
VALUES (
        6,
        'Menu Management',
        7,
        'bi-layout-sidebar',
        40,
        'Y',
        2,
        'SYSTEM',
        SYSDATE
    );
INSERT INTO app_menu (
        menu_id,
        menu_name,
        page_id,
        menu_icon,
        menu_order,
        active_flag,
        parent_menu_id,
        created_by,
        created_date
    )
VALUES (
        7,
        'Activity Log',
        9,
        'bi-journal-text',
        50,
        'Y',
        2,
        'SYSTEM',
        SYSDATE
    );
INSERT INTO app_menu (
        menu_id,
        menu_name,
        page_id,
        menu_icon,
        menu_order,
        active_flag,
        parent_menu_id,
        created_by,
        created_date
    )
VALUES (
        8,
        'Parameters',
        10,
        'bi-sliders2',
        60,
        'Y',
        2,
        'SYSTEM',
        SYSDATE
    );
INSERT INTO app_menu (
        menu_id,
        menu_name,
        page_id,
        menu_icon,
        menu_order,
        active_flag,
        parent_menu_id,
        created_by,
        created_date
    )
VALUES (
        9,
        'Catalog',
        12,
        'bi-tags-fill',
        70,
        'Y',
        2,
        'SYSTEM',
        SYSDATE
    );
INSERT INTO app_menu (
        menu_id,
        menu_name,
        page_id,
        menu_icon,
        menu_order,
        active_flag,
        parent_menu_id,
        created_by,
        created_date
    )
VALUES (
        10,
        'Error Log',
        14,
        'bi-bug-fill',
        80,
        'Y',
        2,
        'SYSTEM',
        SYSDATE
    );
INSERT INTO app_menu (
        menu_id,
        menu_name,
        page_id,
        menu_icon,
        menu_order,
        active_flag,
        parent_menu_id,
        created_by,
        created_date
    )
VALUES (
        11,
        'Job Management',
        15,
        'bi-clock-history',
        90,
        'Y',
        2,
        'SYSTEM',
        SYSDATE
    );
INSERT INTO app_menu (
        menu_id,
        menu_name,
        page_id,
        menu_icon,
        menu_order,
        active_flag,
        parent_menu_id,
        created_by,
        created_date
    )
VALUES (
        12,
        'Scheduler Monitor',
        17,
        'bi-stopwatch',
        100,
        'Y',
        2,
        'SYSTEM',
        SYSDATE
    );
INSERT INTO app_menu (
        menu_id,
        menu_name,
        page_id,
        menu_icon,
        menu_order,
        active_flag,
        parent_menu_id,
        created_by,
        created_date
    )
VALUES (
        13,
        'Mail Log',
        18,
        'bi-envelope-paper',
        110,
        'Y',
        2,
        'SYSTEM',
        SYSDATE
    );
-- ------------------------------------------------------------
-- APP_ROLE_PAGE — ADMIN (role_id=1) and SYSADM (role_id=2) get all pages
-- with every action enabled.
-- ------------------------------------------------------------
INSERT INTO app_role_page (
        role_id,
        page_id,
        action_code,
        added_by,
        added_date
    )
SELECT r.role_id,
    p.page_id,
    'READ,CREATE,UPDATE,DELETE,ADD,REMOVE,SUBMIT',
    'SYSTEM',
    SYSDATE
FROM app_role r,
    app_page p
WHERE r.role_name IN ('ADMIN', 'SYSADM');
-- ------------------------------------------------------------
-- APP_ROLE_MENU — ADMIN and SYSADM see all menus
-- ------------------------------------------------------------
INSERT INTO app_role_menu (role_id, menu_id, added_by, added_date)
SELECT r.role_id,
    m.menu_id,
    'SYSTEM',
    SYSDATE
FROM app_role r,
    app_menu m
WHERE r.role_name IN ('ADMIN', 'SYSADM');
-- ------------------------------------------------------------
-- APP_USER
-- Fixed UUIDs so re-runs don't create duplicates.
-- Password: admin123  (BCrypt $2a$10$...)
-- ------------------------------------------------------------
INSERT INTO app_user (
        user_id,
        username,
        password,
        full_name,
        email,
        auth_type,
        active_flag,
        created_by,
        created_date
    )
VALUES (
        '00000000-0000-0000-0000-000000000001',
        'admin',
        '$2a$10$ub/VgpQZ3L5Pme.NO7zHru42lm5IFJ/rjxiogDHjjXKK/mPnxZAnS',
        'Administrator',
        'admin@example.com',
        'LOCAL',
        'Y',
        'SYSTEM',
        SYSDATE
    );
INSERT INTO app_user (
        user_id,
        username,
        password,
        full_name,
        email,
        auth_type,
        active_flag,
        created_by,
        created_date
    )
VALUES (
        '00000000-0000-0000-0000-000000000002',
        'sysadm',
        '$2a$10$ub/VgpQZ3L5Pme.NO7zHru42lm5IFJ/rjxiogDHjjXKK/mPnxZAnS',
        'System Admin',
        'sysadm@example.com',
        'LOCAL',
        'Y',
        'SYSTEM',
        SYSDATE
    );
-- ------------------------------------------------------------
-- APP_USER_ROLE
-- ------------------------------------------------------------
INSERT INTO app_user_role (user_id, role_id, added_by, added_date)
SELECT u.user_id,
    r.role_id,
    'SYSTEM',
    SYSDATE
FROM app_user u,
    app_role r
WHERE u.username = 'admin'
    AND r.role_name = 'ADMIN';
INSERT INTO app_user_role (user_id, role_id, added_by, added_date)
SELECT u.user_id,
    r.role_id,
    'SYSTEM',
    SYSDATE
FROM app_user u,
    app_role r
WHERE u.username = 'sysadm'
    AND r.role_name = 'SYSADM';
COMMIT;
-- ------------------------------------------------------------
-- Advance sequences past the highest seeded ID so new rows from
-- the UI don't collide with the fixed seed IDs above.  Oracle has
-- no portable "RESTART WITH (SELECT ...)" — drop & recreate is
-- the safest pre-12c approach.
-- ------------------------------------------------------------
DECLARE v_max NUMBER;
BEGIN
SELECT NVL(MAX(role_id), 0) + 1 INTO v_max
FROM app_role;
EXECUTE IMMEDIATE 'DROP SEQUENCE SEQ_APP_ROLE';
EXECUTE IMMEDIATE 'CREATE SEQUENCE SEQ_APP_ROLE START WITH ' || v_max || ' INCREMENT BY 1 NOCACHE NOCYCLE';
SELECT NVL(MAX(page_id), 0) + 1 INTO v_max
FROM app_page;
EXECUTE IMMEDIATE 'DROP SEQUENCE SEQ_APP_PAGE';
EXECUTE IMMEDIATE 'CREATE SEQUENCE SEQ_APP_PAGE START WITH ' || v_max || ' INCREMENT BY 1 NOCACHE NOCYCLE';
SELECT NVL(MAX(menu_id), 0) + 1 INTO v_max
FROM app_menu;
EXECUTE IMMEDIATE 'DROP SEQUENCE SEQ_APP_MENU';
EXECUTE IMMEDIATE 'CREATE SEQUENCE SEQ_APP_MENU START WITH ' || v_max || ' INCREMENT BY 1 NOCACHE NOCYCLE';
SELECT NVL(MAX(job_id), 0) + 1 INTO v_max
FROM app_job;
EXECUTE IMMEDIATE 'DROP SEQUENCE SEQ_APP_JOB';
EXECUTE IMMEDIATE 'CREATE SEQUENCE SEQ_APP_JOB  START WITH ' || v_max || ' INCREMENT BY 1 NOCACHE NOCYCLE';
END;
-- / >> >> >> > 2afdda1 (
--     Fix login,
--     LDAP template,
--     and missing sidebar menu issues
-- )