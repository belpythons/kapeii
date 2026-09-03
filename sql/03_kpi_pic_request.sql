-- ============================================================================
-- 03_kpi_pic_request.sql — SATU-SATUNYA DDL yang benar-benar baru.
--
-- Alur: user yang belum punya penanggungan mengajukan daftar department /
-- section; admin menyetujui atau menolak. Saat disetujui, service menulis
-- baris ke KPI_ACL_TARGET_T yang SUDAH ADA (PIC di sistem ini memang = baris
-- ACL aktif) untuk SETIAP KPI_YEAR — sesuai aturan "berlaku semua tahun".
-- Tabel ini hanya menyimpan pengajuannya, bukan hak aksesnya.
--
-- Idempoten: ORA-00955 / ORA-01408 diabaikan.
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
  ddl('CREATE SEQUENCE SEQ_KPI_PIC_REQ START WITH 1 INCREMENT BY 1 NOCACHE NOCYCLE');

  -- Header: satu baris per pengajuan.
  ddl('CREATE TABLE KPI_PIC_REQUEST_T (
         REQ_ID        NUMBER(12)                     NOT NULL,
         USERNAME      VARCHAR2(64)                   NOT NULL,
         STATUS        VARCHAR2(10) DEFAULT ''PENDING'' NOT NULL,
         REJECT_REASON VARCHAR2(500 CHAR),
         NOTIFIED      VARCHAR2(1)  DEFAULT ''N''      NOT NULL,
         CREATED_BY    VARCHAR2(50)                   NOT NULL,
         CREATED_DATE  DATE DEFAULT SYSDATE           NOT NULL,
         UPDATED_BY    VARCHAR2(50),
         UPDATED_DATE  DATE,
         CONSTRAINT KPI_PIC_REQ_PK        PRIMARY KEY (REQ_ID),
         CONSTRAINT KPI_PIC_REQ_CK_STATUS CHECK (STATUS IN (''PENDING'',''APPROVED'',''REJECTED'')),
         CONSTRAINT KPI_PIC_REQ_CK_NOTIF  CHECK (NOTIFIED IN (''Y'',''N'')))');

  -- Detail: department/section yang dicentang user. Admin boleh meng-uncheck
  -- (SELECTED=''N'') sebelum approve, jadi baris tetap disimpan sebagai jejak
  -- apa yang diminta user versus apa yang akhirnya diberikan.
  ddl('CREATE TABLE KPI_PIC_REQUEST_D_T (
         REQ_ID      NUMBER(12)              NOT NULL,
         TARGET_NAME VARCHAR2(100 CHAR)      NOT NULL,
         SELECTED    VARCHAR2(1) DEFAULT ''Y'' NOT NULL,
         CONSTRAINT KPI_PIC_REQ_D_PK PRIMARY KEY (REQ_ID, TARGET_NAME),
         CONSTRAINT KPI_PIC_REQ_D_FK FOREIGN KEY (REQ_ID)
                    REFERENCES KPI_PIC_REQUEST_T (REQ_ID),
         CONSTRAINT KPI_PIC_REQ_D_CK CHECK (SELECTED IN (''Y'',''N'')))');

  -- Sengaja TANPA FK ke KPI_TARGET_T: PK tabel itu (KPI_YEAR, TARGET_NAME)
  -- sedangkan pengajuan berlaku lintas tahun. Validasi di service.

  ddl('CREATE INDEX IDX_KPI_PIC_REQ_USER   ON KPI_PIC_REQUEST_T (USERNAME, STATUS)');
  ddl('CREATE INDEX IDX_KPI_PIC_REQ_STATUS ON KPI_PIC_REQUEST_T (STATUS, CREATED_DATE)');
END;
/

COMMIT;
