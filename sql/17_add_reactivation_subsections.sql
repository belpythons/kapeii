-- ============================================================================
-- 17_add_reactivation_subsections.sql — Penambahan sub-section pada
-- Departement / Unit "Reactivation Project" di bawah "VICE PRESIDENT PRODUCTION".
-- ============================================================================
SET DEFINE OFF

BEGIN
  -- 1. Ubah level Reactivation Project dari SECTION menjadi SUB agar dapat membawahi sub-section
  UPDATE KPI_TARGET_T
     SET ROW_LEVEL = 'SUB',
         UPDATED_BY = 'SYSTEM',
         UPDATED_DATE = SYSDATE
   WHERE TARGET_NAME = 'Reactivation Project';

  -- 2. Bersihkan target lama jika sebelumnya sempat dibuat dengan prefix 'Section Head, '
  DELETE FROM KPI_ACL_TARGET_T
   WHERE TARGET_NAME IN (
     'Section Head, Engineering & Comm',
     'Section Head, Constr & Pre-Com',
     'Section Head, Project Service',
     'Section Head, Prjct Hse & Qty'
   );

  DELETE FROM KPI_TARGET_T
   WHERE TARGET_NAME IN (
     'Section Head, Engineering & Comm',
     'Section Head, Constr & Pre-Com',
     'Section Head, Project Service',
     'Section Head, Prjct Hse & Qty'
   );

  -- 3. Tambahkan 4 sub-section baru untuk setiap tahun KPI aktif
  -- a. Engineering & Comm
  INSERT INTO KPI_TARGET_T (
    KPI_YEAR, TARGET_NAME, ROW_LEVEL, PARENT_TARGET, DIVISION, DISPLAY_ORDER, ACTIVE, CREATED_BY, CREATED_DATE
  )
  SELECT DISTINCT KPI_YEAR, 'Engineering & Comm', 'SECTION', 'Reactivation Project', 'VICE PRESIDENT PRODUCTION', 162, 'Y', 'SYSTEM', SYSDATE
    FROM KPI_TARGET_T t
   WHERE NOT EXISTS (
     SELECT 1 FROM KPI_TARGET_T sub
      WHERE sub.KPI_YEAR = t.KPI_YEAR AND sub.TARGET_NAME = 'Engineering & Comm'
   );

  -- b. Constr & Pre-Com
  INSERT INTO KPI_TARGET_T (
    KPI_YEAR, TARGET_NAME, ROW_LEVEL, PARENT_TARGET, DIVISION, DISPLAY_ORDER, ACTIVE, CREATED_BY, CREATED_DATE
  )
  SELECT DISTINCT KPI_YEAR, 'Constr & Pre-Com', 'SECTION', 'Reactivation Project', 'VICE PRESIDENT PRODUCTION', 164, 'Y', 'SYSTEM', SYSDATE
    FROM KPI_TARGET_T t
   WHERE NOT EXISTS (
     SELECT 1 FROM KPI_TARGET_T sub
      WHERE sub.KPI_YEAR = t.KPI_YEAR AND sub.TARGET_NAME = 'Constr & Pre-Com'
   );

  -- c. Project Service
  INSERT INTO KPI_TARGET_T (
    KPI_YEAR, TARGET_NAME, ROW_LEVEL, PARENT_TARGET, DIVISION, DISPLAY_ORDER, ACTIVE, CREATED_BY, CREATED_DATE
  )
  SELECT DISTINCT KPI_YEAR, 'Project Service', 'SECTION', 'Reactivation Project', 'VICE PRESIDENT PRODUCTION', 166, 'Y', 'SYSTEM', SYSDATE
    FROM KPI_TARGET_T t
   WHERE NOT EXISTS (
     SELECT 1 FROM KPI_TARGET_T sub
      WHERE sub.KPI_YEAR = t.KPI_YEAR AND sub.TARGET_NAME = 'Project Service'
   );

  -- d. Prjct Hse & Qty
  INSERT INTO KPI_TARGET_T (
    KPI_YEAR, TARGET_NAME, ROW_LEVEL, PARENT_TARGET, DIVISION, DISPLAY_ORDER, ACTIVE, CREATED_BY, CREATED_DATE
  )
  SELECT DISTINCT KPI_YEAR, 'Prjct Hse & Qty', 'SECTION', 'Reactivation Project', 'VICE PRESIDENT PRODUCTION', 168, 'Y', 'SYSTEM', SYSDATE
    FROM KPI_TARGET_T t
   WHERE NOT EXISTS (
     SELECT 1 FROM KPI_TARGET_T sub
      WHERE sub.KPI_YEAR = t.KPI_YEAR AND sub.TARGET_NAME = 'Prjct Hse & Qty'
   );

  -- 4. Berikan akses default admin ke KPI_ACL_TARGET_T untuk 4 sub-section baru
  FOR target IN (
    SELECT 'Engineering & Comm' AS name FROM dual UNION ALL
    SELECT 'Constr & Pre-Com' FROM dual UNION ALL
    SELECT 'Project Service' FROM dual UNION ALL
    SELECT 'Prjct Hse & Qty' FROM dual
  ) LOOP
    INSERT INTO KPI_ACL_TARGET_T (
      USERNAME, KPI_YEAR, TARGET_NAME, CAN_UPLOAD, CAN_DELETE, ACTIVE, CREATED_BY, CREATED_DATE
    )
    SELECT 'admin', t.KPI_YEAR, t.TARGET_NAME, 'Y', 'Y', 'Y', 'SYSTEM', SYSDATE
      FROM KPI_TARGET_T t
     WHERE t.TARGET_NAME = target.name AND t.ACTIVE = 'Y'
       AND NOT EXISTS (
         SELECT 1 FROM KPI_ACL_TARGET_T a
          WHERE a.USERNAME = 'admin' AND a.KPI_YEAR = t.KPI_YEAR AND a.TARGET_NAME = t.TARGET_NAME
       );
  END LOOP;
END;
/

COMMIT;
