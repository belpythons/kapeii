-- ============================================================================
-- 01_platform_missing.sql — buat 4 tabel platform yang belum ada di BADAK_UTIL.
-- Diambil dari platform 1.2.2 sql/01_ddl.sql, TANPA blok DROP di kepala file.
-- Idempoten: ORA-00955 (name already used) diabaikan.
-- ============================================================================
SET DEFINE OFF

DECLARE
  PROCEDURE ddl(p VARCHAR2) IS
  BEGIN
    EXECUTE IMMEDIATE p;
  EXCEPTION
    WHEN OTHERS THEN
      IF SQLCODE IN (-955, -1408) THEN NULL;  -- sudah ada
      ELSE RAISE;
      END IF;
  END;
BEGIN
  ddl('CREATE TABLE app_log (
         log_id     VARCHAR2(36)  NOT NULL,
         log_action VARCHAR2(50)  NOT NULL,
         log_module VARCHAR2(100),
         log_detail VARCHAR2(4000),
         log_ip     VARCHAR2(50),
         ref_id     NUMBER,
         ref_type   VARCHAR2(50),
         added_by   VARCHAR2(50),
         added_date DATE,
         CONSTRAINT pk_app_log PRIMARY KEY (log_id))');

  ddl('CREATE TABLE app_error (
         error_id    VARCHAR2(25) NOT NULL,
         error_type  VARCHAR2(100),
         error_log   VARCHAR2(4000),
         error_url   VARCHAR2(500),
         error_ip    VARCHAR2(50),
         added_by    VARCHAR2(50),
         error_time  TIMESTAMP    NOT NULL,
         is_solved   CHAR(1) DEFAULT ''N'' NOT NULL,
         solved_by   VARCHAR2(50),
         solved_note VARCHAR2(1000),
         solved_time TIMESTAMP,
         CONSTRAINT pk_app_error PRIMARY KEY (error_id))');

  ddl('CREATE TABLE app_job (
         job_id       NUMBER        NOT NULL,
         job_desc     VARCHAR2(128) NOT NULL,
         job_syntax   VARCHAR2(128) NOT NULL,
         job_schedule VARCHAR2(8)   NOT NULL,
         created_by   VARCHAR2(50),
         created_date DATE,
         updated_by   VARCHAR2(50),
         updated_date DATE,
         CONSTRAINT pk_app_job PRIMARY KEY (job_id))');

  ddl('CREATE TABLE app_mail (
         mail_id      VARCHAR2(25)   NOT NULL,
         mail_to      VARCHAR2(2000),
         mail_cc      VARCHAR2(2000),
         mail_bcc     VARCHAR2(2000),
         mail_subject VARCHAR2(500)  NOT NULL,
         mail_body    VARCHAR2(4000) NOT NULL,
         mail_retry   NUMBER DEFAULT 0 NOT NULL,
         mail_sent    TIMESTAMP,
         mail_error   VARCHAR2(4000),
         mail_key     VARCHAR2(100),
         created_date TIMESTAMP      NOT NULL,
         CONSTRAINT pk_app_mail PRIMARY KEY (mail_id))');

  ddl('CREATE SEQUENCE SEQ_APP_JOB START WITH 1 INCREMENT BY 1 NOCACHE NOCYCLE');

  ddl('CREATE INDEX idx_app_log_created ON app_log(added_date)');
  ddl('CREATE INDEX idx_app_log_module  ON app_log(log_module)');
  ddl('CREATE INDEX idx_app_error_time  ON app_error(error_time)');
  ddl('CREATE INDEX idx_app_error_solv  ON app_error(is_solved)');
  ddl('CREATE INDEX idx_app_mail_sent   ON app_mail(mail_sent)');
END;
/

COMMIT;
