-- ============================================================================
-- 16_kpi_capaian_tw4.sql — KPI_CAPAIAN_T: penambahan kolom TW-IV dan
-- penyesuaian batasan nilai capaian (> 100% dan 2 desimal).
-- ============================================================================
SET DEFINE OFF

DECLARE
  PROCEDURE ddl(p VARCHAR2) IS
  BEGIN
    EXECUTE IMMEDIATE p;
  EXCEPTION WHEN OTHERS THEN
    -- Abaikan ORA-01430: column being added already exists in table
    -- Abaikan ORA-02443: Cannot drop constraint - nonexistent constraint
    -- Abaikan ORA-02264: name already used by an existing constraint
    IF SQLCODE IN (-1430, -2443, -2264, -955, -1408) THEN NULL; ELSE RAISE; END IF;
  END;
BEGIN
  -- 1. Tambah kolom TW4 jika belum ada
  ddl('ALTER TABLE KPI_CAPAIAN_T ADD (CAPAIAN_TW4 NUMBER(5,2), DIALOG_TW4_DATE DATE)');

  -- 2. Drop constraint lama (yang membatasi BETWEEN 0 AND 100)
  ddl('ALTER TABLE KPI_CAPAIAN_T DROP CONSTRAINT KPI_CAPAIAN_CK_TW1');
  ddl('ALTER TABLE KPI_CAPAIAN_T DROP CONSTRAINT KPI_CAPAIAN_CK_TW2');
  ddl('ALTER TABLE KPI_CAPAIAN_T DROP CONSTRAINT KPI_CAPAIAN_CK_TW3');

  -- 3. Pasang constraint baru: nilai capaian harus >= 0 (boleh > 100%)
  ddl('ALTER TABLE KPI_CAPAIAN_T ADD CONSTRAINT KPI_CAPAIAN_CK_TW1 CHECK (CAPAIAN_TW1 >= 0)');
  ddl('ALTER TABLE KPI_CAPAIAN_T ADD CONSTRAINT KPI_CAPAIAN_CK_TW2 CHECK (CAPAIAN_TW2 >= 0)');
  ddl('ALTER TABLE KPI_CAPAIAN_T ADD CONSTRAINT KPI_CAPAIAN_CK_TW3 CHECK (CAPAIAN_TW3 >= 0)');
  ddl('ALTER TABLE KPI_CAPAIAN_T ADD CONSTRAINT KPI_CAPAIAN_CK_TW4 CHECK (CAPAIAN_TW4 >= 0)');
END;
/

COMMIT;
