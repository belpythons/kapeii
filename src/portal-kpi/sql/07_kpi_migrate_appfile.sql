-- ── KPI Oracle backend: migrate DOC_FILE BLOB → platform APP_FILE (Stage 8)
-- Purpose:       For every KPI_DOC_T row whose PDF bytes still sit in the
--                legacy DOC_FILE column, copy them into the platform APP_FILE
--                table and point KPI_DOC_T.APP_FILE_ID at the new row. This is
--                the DB-side backfill that completes the Stage 8 cutover,
--                leaving DOC_FILE deprecated (app writes leave it NULL from
--                now on).
-- Prerequisites: 02/03 (KPI_DOC_T.APP_FILE_ID + FK KPI_DOC_FK_APPFILE) AND
--                the platform schema with APP_FILE (file_id VARCHAR2(36) PK)
--                in the SAME owning schema — shared BADAK_UTIL in production.
-- Idempotent:    Safe to run again — the WHERE on APP_FILE_ID IS NULL means
--                already-migrated rows are skipped. Re-run after a partial
--                failure simply finishes the remainder.
-- Rollback:      For each KPI_DOC_T row with APP_FILE_ID set: UPDATE ... SET
--                APP_FILE_ID = NULL; then DELETE the APP_FILE rows whose
--                ref_id starts with 'KPI_DOC:' and are no longer referenced.
--
-- Notes:
--   - DOC_INFO: the new APP_FILE row's file_type defaults to the doc's
--     CONTENT_TYPE (COALESCE'd to application/pdf), file_name = DOC_NAME,
--     ref_id = 'KPI_DOC:' || DOC_ID (a stable, human-readable back-reference;
--     an audit viewer/MQJOIN can find "which KPI slot owns this file").
--   - file_id is a formatted SYS_GUID so it matches the 36-char lowercase-UUID
--     form the application generates (java.util.UUID for new uploads). The
--     JPA entity never sees these rows, so the format only has to be a valid
--     unique VARCHAR2(36) — it is.
--   - Only HISTORICAL rows (DOC_FILE <> NULL). Yesterday's soft-deleted rows
--     already have DOC_FILE = NULL and their history rows hold the old bytes,
--     so nothing to do for them here.
-- ───────────────────────────────────────────────────────────────────────────
DECLARE
  v_count  NUMBER := 0;
  V_FILEID VARCHAR2(36);
  v_refid  VARCHAR2(100);
  v_hex    VARCHAR2(32);
BEGIN
  FOR rec IN (
    SELECT DOC_ID, DOC_NAME, CONTENT_TYPE, DOC_SIZE, DOC_FILE
      FROM KPI_DOC_T
     WHERE APP_FILE_ID IS NULL
       AND DOC_FILE IS NOT NULL
     ORDER BY DOC_ID
  ) LOOP
    -- 8-4-4-4-12 lowercase UUID, the same shape JAVA UUID.randomUUID() yields.
    -- SYS_GUID() evaluated ONCE so all four slices come from the same value.
    v_hex    := LOWER(RAWTOHEX(SYS_GUID()));
    V_FILEID := SUBSTR(v_hex, 1, 8) || '-' || SUBSTR(v_hex, 9, 4) || '-' ||
                SUBSTR(v_hex, 13, 4) || '-' || SUBSTR(v_hex, 17, 4) || '-' ||
                SUBSTR(v_hex, 21, 12);
    v_refid := 'KPI_DOC:' || rec.DOC_ID;

    INSERT INTO APP_FILE (FILE_ID, REF_ID, FILE_NAME, FILE_TYPE, FILE_DATA, FILE_SIZE)
    VALUES (V_FILEID, v_refid, rec.DOC_NAME,
            COALESCE(rec.CONTENT_TYPE, 'application/pdf'),
            rec.DOC_FILE, rec.DOC_SIZE);

    UPDATE KPI_DOC_T
       SET APP_FILE_ID = V_FILEID,
           UPDATED_BY  = 'MIGRATE_APPFILE',
           UPDATED_DATE = SYSTIMESTAMP
     WHERE DOC_ID = rec.DOC_ID
       AND APP_FILE_ID IS NULL;   -- guarded: skip if a concurrent run won the slot

    v_count := v_count + 1;
  END LOOP;

  DBMS_OUTPUT.PUT_LINE(v_count || ' KPI_DOC_T row(s) migrated DOC_FILE -> APP_FILE.');
END;
/

-- Optional second pass: verify the cutover invariant. Select 1 row (or run the
-- two counts in 8.4 of KPI-STAGE8-PLAN.md) — this must return ZERO active rows
-- still served from DOC_FILE once the post-migration app has also cleared it.
-- (Active rows migrated here keep DOC_FILE until the app nulls it on its next
--  write; see KpiDao for the read fallback that makes that harmless.)
SELECT COUNT(*) AS ACTIVE_STILL_ON_DOCFILE
  FROM KPI_DOC_T
 WHERE STATUS = 'A' AND DOC_FILE IS NOT NULL AND APP_FILE_ID IS NOT NULL;
