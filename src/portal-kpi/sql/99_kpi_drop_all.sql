-- ── KPI Oracle backend: full rollback (drop everything) ───────────────────
-- Purpose:       Undo 01-06 entirely. Drops all six KPI_* tables (CASCADE
--                CONSTRAINTS takes their PKs/FKs/checks/indexes with them)
--                and all three SEQ_KPI_* sequences, in dependency-safe
--                order (children before parents).
-- Prerequisites: None — safe to run against a fresh schema, a partially
--                built one, or a fully built one. Every statement is
--                wrapped in an anonymous PL/SQL block with an exception
--                handler, so a missing object (ORA-00942 table/view does
--                not exist, ORA-02289 sequence does not exist) is silently
--                skipped instead of aborting the script. This is the
--                standard idempotent-drop-script pattern — safe to run
--                more than once, safe to run before 01-06 have ever run.
-- Rollback:      There is no rollback for this script by design — it IS
--                the rollback. Re-run 01-05 to rebuild from scratch.
--
-- Order: KPI_ACL_TARGET_T and KPI_DOC_T reference KPI_TARGET_T and
-- KPI_ACL_USER_T, so they drop first. CASCADE CONSTRAINTS makes the
-- explicit child-first ordering belt-and-braces rather than strictly
-- required, but it is what a DBA reading this top-to-bottom expects.
-- ───────────────────────────────────────────────────────────────────────────

-- ── Tables (children first) ────────────────────────────────────────────

BEGIN
  EXECUTE IMMEDIATE 'DROP TABLE KPI_ACL_TARGET_T CASCADE CONSTRAINTS';
EXCEPTION
  WHEN OTHERS THEN
    IF SQLCODE != -942 THEN RAISE; END IF; -- ORA-00942: table or view does not exist
END;
/

BEGIN
  EXECUTE IMMEDIATE 'DROP TABLE KPI_AUDIT_LOG_T CASCADE CONSTRAINTS';
EXCEPTION
  WHEN OTHERS THEN
    IF SQLCODE != -942 THEN RAISE; END IF;
END;
/

BEGIN
  EXECUTE IMMEDIATE 'DROP TABLE KPI_POSITION_ACL_T CASCADE CONSTRAINTS';
EXCEPTION
  WHEN OTHERS THEN
    IF SQLCODE != -942 THEN RAISE; END IF;
END;
/

BEGIN
  EXECUTE IMMEDIATE 'DROP TABLE KPI_DOC_HISTORY_T CASCADE CONSTRAINTS';
EXCEPTION
  WHEN OTHERS THEN
    IF SQLCODE != -942 THEN RAISE; END IF;
END;
/

BEGIN
  EXECUTE IMMEDIATE 'DROP TABLE KPI_DOC_T CASCADE CONSTRAINTS';
EXCEPTION
  WHEN OTHERS THEN
    IF SQLCODE != -942 THEN RAISE; END IF;
END;
/

BEGIN
  EXECUTE IMMEDIATE 'DROP TABLE KPI_ACL_USER_T CASCADE CONSTRAINTS';
EXCEPTION
  WHEN OTHERS THEN
    IF SQLCODE != -942 THEN RAISE; END IF;
END;
/

BEGIN
  EXECUTE IMMEDIATE 'DROP TABLE KPI_TARGET_T CASCADE CONSTRAINTS';
EXCEPTION
  WHEN OTHERS THEN
    IF SQLCODE != -942 THEN RAISE; END IF;
END;
/

-- ── Sequences ──────────────────────────────────────────────────────────

BEGIN
  EXECUTE IMMEDIATE 'DROP SEQUENCE SEQ_KPI_DOC';
EXCEPTION
  WHEN OTHERS THEN
    IF SQLCODE != -2289 THEN RAISE; END IF; -- ORA-02289: sequence does not exist
END;
/

BEGIN
  EXECUTE IMMEDIATE 'DROP SEQUENCE SEQ_KPI_DOC_HISTORY';
EXCEPTION
  WHEN OTHERS THEN
    IF SQLCODE != -2289 THEN RAISE; END IF;
END;
/

BEGIN
  EXECUTE IMMEDIATE 'DROP SEQUENCE SEQ_KPI_AUDIT_LOG';
EXCEPTION
  WHEN OTHERS THEN
    IF SQLCODE != -2289 THEN RAISE; END IF;
END;
/
