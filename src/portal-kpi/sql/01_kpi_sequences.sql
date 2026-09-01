-- ── KPI Oracle backend: sequences ─────────────────────────────────────────
-- Purpose:       Primary-key generators for the three KPI_* tables that need
--                one (KPI_DOC_T, KPI_DOC_HISTORY_T, KPI_AUDIT_LOG_T).
-- Prerequisites: Run against BADAK_UTIL (or whichever schema owns KPI_*)
--                after blocking questions 1-2 in 00_README.md are answered.
--                Nothing here depends on 02-06; this can run standalone.
-- Rollback:      99_kpi_drop_all.sql drops all three, guarded so a missing
--                sequence does not abort the script (ORA-02289).
--
-- Explicit CREATE SEQUENCE, not GENERATED ... AS IDENTITY: the Oracle
-- version behind SID XE is unconfirmed (IDENTITY needs 12c+) and this
-- matches the carsis convention of SEQ_* + trigger-free application-side
-- NEXTVAL calls. No TABLESPACE clause — unknown environment.
-- ───────────────────────────────────────────────────────────────────────────

-- KPI_DOC_T.DOC_ID — one NEXTVAL per upload (new slot) or per soft-delete
-- re-open. Low, bursty traffic (human uploads, not a hot loop) so NOCACHE
-- is fine and avoids losing a block of values on instance restart.
CREATE SEQUENCE SEQ_KPI_DOC
  START WITH 1
  INCREMENT BY 1
  MINVALUE 1
  NOCACHE
  NOCYCLE;

-- KPI_DOC_HISTORY_T.HIST_ID — one NEXTVAL per update/delete of a slot.
-- Same traffic profile as SEQ_KPI_DOC.
CREATE SEQUENCE SEQ_KPI_DOC_HISTORY
  START WITH 1
  INCREMENT BY 1
  MINVALUE 1
  NOCACHE
  NOCYCLE;

-- KPI_AUDIT_LOG_T.LOG_ID — one NEXTVAL per auth attempt, including every
-- DENIED and every anonymous view/download. This is the highest-volume
-- sequence by a wide margin, so CACHE 50 trades a small gap on instance
-- restart for far fewer SGA round-trips under load.
CREATE SEQUENCE SEQ_KPI_AUDIT_LOG
  START WITH 1
  INCREMENT BY 1
  MINVALUE 1
  CACHE 50
  NOCYCLE;
