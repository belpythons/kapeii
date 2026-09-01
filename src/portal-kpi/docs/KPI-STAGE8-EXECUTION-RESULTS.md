# KPI Portal — Stage 8 Execution Results: All KPI Documents Into APP_FILE (DB Canonical)

> Status: **DONE (code, schema, build, local verification)**. The Oracle-side
> migration (applying `sql/02/03/07` + running `tools/kpi_migrate_appfile.py` /
> `sql/07` against prod BADAK_UTIL) and the public smoke remain **prod-host-only**
> — WebLogic + Oracle are not reachable from the dev box (see
> `KPI-PRODUCTION-CUTOVER.md` §0). H2 demo profile fully verifies the new
> `APP_FILE` read/write/delete path.
>
> Plan: `KPI-STAGE8-PLAN.md`. Branch: `main` (portal-kpi).

## 8.0 Environment facts verified

- `app_file` schema confirmed by decompiling `platform-1.2.1.jar` →
  `AppFile` entity: `file_id` VARCHAR2(36) UUID PK, `ref_id` VARCHAR2(100),
  `file_name` VARCHAR2(255) NOT NULL, `file_type` VARCHAR2(100) NOT NULL,
  `file_data` BLOB NOT NULL, `file_size` NUMBER NOT NULL; `@PrePersist`
  `generateId()` = `java.util.UUID.randomUUID().toString()`.
- KPI and platform share one DataSource (WebLogic JNDI `jdbc/kpi` in prod;
  the same H2 in the `h2` profile), so `KpiDocService` writes `APP_FILE` and
  `KPI_DOC_T` inside one `TransactionTemplate` → atomic per slot.
- `KpiApplication` already scans/EntityScans `com.badaklng.platform`, so H2
  (`ddl-auto=create`) creates `app_file` automatically.

## 8.1 Schema (Oracle + H2 parity)

| File | Change |
|---|---|
| `sql/02_kpi_tables.sql` | `KPI_DOC_T.APP_FILE_ID VARCHAR2(36)` (nullable, UUID) added after `DOC_SHA256`; `DOC_FILE` marked **deprecated** post-migration |
| `sql/03_kpi_constraints_indexes.sql` | FK `KPI_DOC_FK_APPFILE` → `APP_FILE(FILE_ID)` + index `KPI_DOC_IX_APPFILE` |
| `src/main/resources/db/kpi-h2-schema.sql` | Column + FK `FK_KPI_DOC_APPFILE → app_file(file_id)` mirrored for dev |
| `sql/07_kpi_migrate_appfile.sql` | **New** idempotent PL/SQL: for every row with `APP_FILE_ID IS NULL AND DOC_FILE IS NOT NULL`, INSERT `APP_FILE` (UUID from single `SYS_GUID()`, `ref_id='KPI_DOC:<DOC_ID>'`) then UPDATE `APP_FILE_ID` (guarded `AND APP_FILE_ID IS NULL`) |

## 8.2 Migration tool

`tools/kpi_migrate_appfile.py` — **new**, dry-run by default, `--commit` to write.

- Scope is single-purpose: moves bytes **already in `KPI_DOC_T.DOC_FILE`** into
  `APP_FILE` (the interactive equivalent of `sql/07`). Folder-walk remains the
  job of `tools/kpi_backfill.py` (which writes `DOC_FILE` first); the two are
  chained: `kpi_backfill.py` → this tool (or `sql/07`).
- BLOB-safe: `setinputsizes(file_data=DB_TYPE_BLOB)` before every INSERT
  (the `kpi_db.py` fix for ORA-01461 on PDFs >32 KB).
- Batched commits (`--batch-size`, default 4); a failed batch rolls back and the
  run continues; idempotent so a rerun finishes stragglers.
- Fail-loud: no `KPI_DB_PASS` → refuses (mirrors `kpi_db.py`); missing
  `python-oracledb` → clear FATAL.
- `--target`, `--limit`, `--max-total-mb` / `--force-size` guards.
- End-of-run prints the 8.4 invariant counts for on-the-spot comparison.

Verified: `python3 -m py_compile` OK; no-DB local run fails loudly with the
intended message (oracledb is only installed on the prod host).

## 8.3 App changes

- `KpiDao`:
  - `getDocBlob` → `LEFT JOIN APP_FILE ON FILE_ID = APP_FILE_ID`; serves from
    `APP_FILE`, **falls back to `DOC_FILE` while `APP_FILE_ID` is NULL**
    (graceful during migration), removed after cutover.
  - New `insertAppFile` / `deleteAppFile` / `getAppFileBytes`.
  - `slotForUpdate` / `docForDelete` now carry `APP_FILE_ID`.
  - `updateDoc` / `insertDoc` set `APP_FILE_ID` and leave `DOC_FILE` NULL;
    `softDeleteRow` also NULLs `APP_FILE_ID` (so the FK allows the APP_FILE row
    to be removed).
- `KpiDocService`:
  - `upsertDoc`: coins a UUID, `INSERT APP_FILE` + metadata in the same tx;
    on REPLACE the superseded `APP_FILE` row is deleted after the metadata
    UPDATE (FK safe) — old bytes already archived to history first.
  - `softDeleteDoc`: archives current bytes (read back from `APP_FILE` when the
    slot is migrated), soft-deletes, then removes the `APP_FILE` row.
  - History rows keep the old blob in either storage regime.

## 8.4 Verification

- `mvn -Ph2 clean test` → **19/19 green** (`KpiPortalSmokeTest` 9,
  `KpiAuthServiceTest` 10; 0 failures, 0 errors). The smoke test's
  upload → docs → file → delete → empty roundtrip now exercises the real
  `APP_FILE` insert / LEFT-JOIN read / soft-delete path.
- First build attempt hit stale-`target/` flakiness (locked `kpi.war`, leftover
  test JVMs) that produced unrelated `@SpringBootConfiguration`/Mockito errors;
  after killing the JVMs and cleaning, the suite is green. Not a code issue.
- **Prod pending (prod-host operator):**
  1. Apply `sql/02` (column), `sql/03` (FK+index) to BADAK_UTIL.
  2. Run `sql/07_kpi_migrate_appfile.sql` **or** `tools/kpi_migrate_appfile.py`
     (`--commit`); verify the 8.4 counts:
     `SELECT COUNT(*) FROM kpi_doc_t WHERE status='A'` == `COUNT(*) FROM app_file`,
     and `active AND app_file_id IS NULL` == 0.
  3. Redeploy WAR; public smoke: `GET /api/kpi/file?id=<docId>&dl=0` →
     `application/pdf` non-empty from DB; preview iframe renders from DB.
  4. After confirming, post-migration writes leave `DOC_FILE` NULL.

## Deploy note (prod operator)

- This code change is a WAR redeploy; **no frontend change** (serving path is
  unchanged from the browser's perspective).
- Oracle DDL + migration MUST happen before or with the redeploy so the app's
  fallback (`DOC_FILE`) covers the gap — the app keeps working during migration.

## Definition of done

- [x] Schema updated on Oracle SQL + H2 in parity.
- [x] `07_kpi_migrate_appfile.sql` idempotent backfill written.
- [x] `kpi_migrate_appfile.py` dry-run/commit written; py_compile clean.
- [x] Upload + download + delete smoke green locally (H2, through `APP_FILE`).
- [ ] Migration executed + counts match + public smoke on prod (prod operator).
- [ ] CHANGELOG updated with released set (see below).

## Related

- `docs/KPI-STAGE8-PLAN.md` (plan), `docs/KPI-STAGES-7-9-OVERVIEW.md` (status).
- `tools/kpi_migrate_appfile.py`, `sql/07_kpi_migrate_appfile.sql` (this stage).
