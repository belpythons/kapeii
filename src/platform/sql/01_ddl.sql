-- ============================================================
-- Platform DDL — Oracle 11g / 12c+
-- Run as schema owner (e.g. susport_user, myapps_dev).
-- This script is RE-RUNNABLE: it drops existing platform objects
-- first, then recreates them.
-- ============================================================

-- ---- Reset: drop existing platform tables & sequences ----
-- Wrapped in PL/SQL so re-running on a fresh schema (where the
-- objects don't yet exist) does not error out.
BEGIN
    FOR t IN (
        SELECT table_name FROM user_tables WHERE table_name IN (
            'APP_USER_ROLE', 'APP_ROLE_PAGE', 'APP_ROLE_MENU',
            'APP_LOG', 'APP_MAIL', 'APP_ERROR', 'APP_JOB',
            'APP_CAT', 'APP_PARAMETER', 'APP_FILE',
            'APP_MENU', 'APP_USER', 'APP_PAGE', 'APP_ROLE'
        )
    ) LOOP
        EXECUTE IMMEDIATE 'DROP TABLE ' || t.table_name || ' CASCADE CONSTRAINTS PURGE';
    END LOOP;
END;
/
BEGIN
    FOR s IN (
        SELECT sequence_name FROM user_sequences WHERE sequence_name IN (
            'SEQ_APP_ROLE', 'SEQ_APP_PAGE', 'SEQ_APP_MENU', 'SEQ_APP_JOB'
        )
    ) LOOP
        EXECUTE IMMEDIATE 'DROP SEQUENCE ' || s.sequence_name;
    END LOOP;
END;
/

-- ---- Sequences ----
CREATE SEQUENCE SEQ_APP_ROLE START WITH 1 INCREMENT BY 1 NOCACHE NOCYCLE;
CREATE SEQUENCE SEQ_APP_PAGE START WITH 1 INCREMENT BY 1 NOCACHE NOCYCLE;
CREATE SEQUENCE SEQ_APP_MENU START WITH 1 INCREMENT BY 1 NOCACHE NOCYCLE;
CREATE SEQUENCE SEQ_APP_JOB  START WITH 1 INCREMENT BY 1 NOCACHE NOCYCLE;

-- ---- app_page ----
CREATE TABLE app_page (
    page_id NUMBER NOT NULL,
    page_name VARCHAR2(100) NOT NULL,
    page_url VARCHAR2(200) NOT NULL,
    page_desc VARCHAR2(300),
    active_flag CHAR(1) DEFAULT 'Y' NOT NULL,
    created_by VARCHAR2(50),
    created_date DATE,
    updated_by VARCHAR2(50),
    updated_date DATE,
    CONSTRAINT pk_app_page PRIMARY KEY (page_id),
    CONSTRAINT uq_app_page_url UNIQUE (page_url)
);

-- ---- app_role ----
CREATE TABLE app_role (
    role_id NUMBER NOT NULL,
    role_name VARCHAR2(50) NOT NULL,
    role_desc VARCHAR2(200),
    active_flag CHAR(1) DEFAULT 'Y' NOT NULL,
    created_by VARCHAR2(50),
    created_date DATE,
    updated_by VARCHAR2(50),
    updated_date DATE,
    CONSTRAINT pk_app_role PRIMARY KEY (role_id),
    CONSTRAINT uq_app_role_name UNIQUE (role_name)
);

-- ---- app_menu ----
-- menu_url replaced by page_id FK; AppMenu.getMenuUrl() now derives the URL
-- from the linked AppPage so URL changes there propagate automatically.
CREATE TABLE app_menu (
    menu_id NUMBER NOT NULL,
    menu_name VARCHAR2(100) NOT NULL,
    page_id NUMBER,
    menu_icon VARCHAR2(50),
    menu_order NUMBER DEFAULT 0,
    active_flag CHAR(1) DEFAULT 'Y' NOT NULL,
    parent_menu_id NUMBER,
    created_by VARCHAR2(50),
    created_date DATE,
    updated_by VARCHAR2(50),
    updated_date DATE,
    CONSTRAINT pk_app_menu PRIMARY KEY (menu_id),
    CONSTRAINT fk_menu_parent FOREIGN KEY (parent_menu_id) REFERENCES app_menu(menu_id),
    CONSTRAINT fk_menu_page   FOREIGN KEY (page_id)        REFERENCES app_page(page_id)
);

-- ---- app_user ----
CREATE TABLE app_user (
    user_id VARCHAR2(36) NOT NULL,
    username VARCHAR2(50) NOT NULL,
    password VARCHAR2(100),
    full_name VARCHAR2(100),
    email VARCHAR2(100),
    auth_type VARCHAR2(10) DEFAULT 'LOCAL' NOT NULL,
    active_flag CHAR(1) DEFAULT 'Y' NOT NULL,
    created_by VARCHAR2(50),
    created_date DATE,
    updated_by VARCHAR2(50),
    updated_date DATE,
    CONSTRAINT pk_app_user PRIMARY KEY (user_id),
    CONSTRAINT uq_app_user_username UNIQUE (username),
    CONSTRAINT ck_app_user_auth CHECK (auth_type IN ('LOCAL', 'LDAP'))
);

-- ---- Join tables ----
CREATE TABLE app_user_role (
    user_id VARCHAR2(36) NOT NULL,
    role_id NUMBER NOT NULL,
    added_by VARCHAR2(50),
    added_date DATE,
    CONSTRAINT pk_app_user_role PRIMARY KEY (user_id, role_id),
    CONSTRAINT fk_ur_user FOREIGN KEY (user_id) REFERENCES app_user(user_id),
    CONSTRAINT fk_ur_role FOREIGN KEY (role_id) REFERENCES app_role(role_id)
);

CREATE TABLE app_role_page (
    role_id NUMBER NOT NULL,
    page_id NUMBER NOT NULL,
    action_code VARCHAR2(500) NOT NULL,
    added_by VARCHAR2(50),
    added_date DATE,
    CONSTRAINT pk_app_role_page PRIMARY KEY (role_id, page_id),
    CONSTRAINT fk_rp_role FOREIGN KEY (role_id) REFERENCES app_role(role_id),
    CONSTRAINT fk_rp_page FOREIGN KEY (page_id) REFERENCES app_page(page_id)
);

CREATE TABLE app_role_menu (
    role_id NUMBER NOT NULL,
    menu_id NUMBER NOT NULL,
    added_by VARCHAR2(50),
    added_date DATE,
    CONSTRAINT pk_app_role_menu PRIMARY KEY (role_id, menu_id),
    CONSTRAINT fk_rm_role FOREIGN KEY (role_id) REFERENCES app_role(role_id),
    CONSTRAINT fk_rm_menu FOREIGN KEY (menu_id) REFERENCES app_menu(menu_id)
);

-- ---- app_parameter ----
CREATE TABLE app_parameter (
    param_id VARCHAR2(50) NOT NULL,
    param_value VARCHAR2(500),
    param_desc VARCHAR2(200),
    updated_by VARCHAR2(50),
    updated_date DATE,
    CONSTRAINT pk_app_parameter PRIMARY KEY (param_id)
);

-- ---- app_cat ----
CREATE TABLE app_cat (
    cat_type VARCHAR2(50) NOT NULL,
    cat_value VARCHAR2(50) NOT NULL,
    cat_label VARCHAR2(200) NOT NULL,
    cat_other1 VARCHAR2(200),
    cat_other2 VARCHAR2(200),
    cat_other3 VARCHAR2(200),
    cat_other4 VARCHAR2(200),
    cat_other5 VARCHAR2(200),
    order_by NUMBER DEFAULT 0,
    is_active CHAR(1) DEFAULT 'Y' NOT NULL,
    CONSTRAINT pk_app_cat PRIMARY KEY (cat_type, cat_value)
);
CREATE INDEX idx_app_cat_type ON app_cat(cat_type);

-- ---- app_log ----
CREATE TABLE app_log (
    log_id VARCHAR2(36) NOT NULL,
    log_action VARCHAR2(50) NOT NULL,
    log_module VARCHAR2(100),
    log_detail VARCHAR2(4000),
    log_ip VARCHAR2(50),
    ref_id NUMBER,
    ref_type VARCHAR2(50),
    added_by VARCHAR2(50),
    added_date DATE,
    CONSTRAINT pk_app_log PRIMARY KEY (log_id)
);

-- ---- app_error ----
-- error_id is timestamp-based (yyyyMMddHHmmssSSS + 4-digit random), generated in @PrePersist.
CREATE TABLE app_error (
    error_id VARCHAR2(25) NOT NULL,
    error_type VARCHAR2(100),
    error_log VARCHAR2(4000),
    error_url VARCHAR2(500),
    error_ip VARCHAR2(50),
    added_by VARCHAR2(50),
    error_time TIMESTAMP NOT NULL,
    is_solved CHAR(1) DEFAULT 'N' NOT NULL,
    solved_by VARCHAR2(50),
    solved_note VARCHAR2(1000),
    solved_time TIMESTAMP,
    CONSTRAINT pk_app_error PRIMARY KEY (error_id)
);

-- ---- app_job ----
-- job_schedule references app_cat where cat_type='JOB_SCHEDULE'; no FK
-- (app_cat PK is composite and only cat_value is stored here).
CREATE TABLE app_job (
    job_id NUMBER NOT NULL,
    job_desc VARCHAR2(128) NOT NULL,
    job_syntax VARCHAR2(128) NOT NULL,
    job_schedule VARCHAR2(8) NOT NULL,
    created_by VARCHAR2(50),
    created_date DATE,
    updated_by VARCHAR2(50),
    updated_date DATE,
    CONSTRAINT pk_app_job PRIMARY KEY (job_id)
);

-- ---- app_file ----
CREATE TABLE app_file (
    file_id   VARCHAR2(36)   NOT NULL,
    ref_id    VARCHAR2(100),
    file_name VARCHAR2(255)  NOT NULL,
    file_type VARCHAR2(100)  NOT NULL,
    file_data BLOB           NOT NULL,
    file_size BINARY_DOUBLE  NOT NULL,
    CONSTRAINT pk_app_file PRIMARY KEY (file_id)
);

-- ---- app_mail ----
CREATE TABLE app_mail (
    mail_id VARCHAR2(25) NOT NULL,
    mail_to VARCHAR2(2000),
    mail_cc VARCHAR2(2000),
    mail_bcc VARCHAR2(2000),
    mail_subject VARCHAR2(500) NOT NULL,
    mail_body VARCHAR2(4000) NOT NULL,
    mail_retry NUMBER DEFAULT 0 NOT NULL,
    mail_sent TIMESTAMP,
    mail_error VARCHAR2(4000),
    mail_key VARCHAR2(100),
    created_date TIMESTAMP NOT NULL,
    CONSTRAINT pk_app_mail PRIMARY KEY (mail_id)
);

-- ---- Indexes ----
CREATE INDEX idx_app_log_created ON app_log(added_date);
CREATE INDEX idx_app_log_module  ON app_log(log_module);
CREATE INDEX idx_app_user_active ON app_user(active_flag);
CREATE INDEX idx_app_role_active ON app_role(active_flag);
CREATE INDEX idx_app_menu_parent ON app_menu(parent_menu_id);
CREATE INDEX idx_app_menu_page   ON app_menu(page_id);
CREATE INDEX idx_app_error_time  ON app_error(error_time);
CREATE INDEX idx_app_error_solv  ON app_error(is_solved);
CREATE INDEX idx_app_mail_sent   ON app_mail(mail_sent);
CREATE INDEX idx_app_file_ref    ON app_file(ref_id);

COMMIT;
