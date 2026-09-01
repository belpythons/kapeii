# KPI Portal — Stage 8 Plan: Migrate All KPI Documents to APP_FILE (DB Canonical)

> Goal: **no KPI PDF is served/read from the filesystem anymore.** Every document
> lives in the platform `APP_FILE` BLOB table; `KPI_DOC_T` holds metadata +
> `APP_FILE_ID`. `KPI_DOC_T.DOC_FILE` is deprecated after migration.
>
> Decision (confirmed): *Everything into APP_FILE* — uploads, backfill, and legacy
> folder PDFs all resolve from `APP_FILE`. `KPI_DOC_T.DOC_FILE` is no longer written.
>
> Environment facts (verified):
> - `APP_FILE` exists in `platform` (`app_file`): `file_id/ref_id/file_name/file_type/
>   file_data/file_size`; entity `AppFile`, repo `AppFileRepository`.
> - KPI `pom.xml` depends on `com.badaklng:platform`; KPI and platform share one
>   DataSource (`jdbc/kpi` via WebLogic JNDI), so KPI can write `APP_FILE` through
>   `JdbcTemplate` inside its existing `TransactionTemplate` (atomic per-slot).

---

## 8.1 Schema (Oracle + H2 parity)

1. `sql/02_kpi_tables.sql` — add to `KPI_DOC_T`:
   `APP_FILE_ID VARCHAR2(36)` (nullable, FK → `APP_FILE.FILE_ID` added in `03_`).
   Keep `DOC_FILE` for rollout back-compat; document as deprecated post-migration.
2. `sql/03_kpi_constraints_indexes.sql` — add FK + index on `APP_FILE_ID`.
3. `src/main/resources/db/kpi-h2-schema.sql` — mirror the column + FK for dev parity.
4. New idempotent `sql/07_kpi_migrate_appfile.sql` — backfill `APP_FILE` rows and set
   `KPI_DOC_T.APP_FILE_ID` for rows whose BLOB is already in `DOC_FILE`.

---

## 8.2 Migration tool

New `tools/kpi_migrate_appfile.py` (reuses parsing logic from `kpi_backfill.py`).
Safe-by-default: **dry-run unless `--commit`**.

1. **Phase A — dry run**: walk legacy `${kpi.root}` recursively
   (`/home/it-project/kpi-portal/kpi/2025`, incl. `_uploads/`); ignore non-PDF,
   `index.html`, `*.js`, `*.css`; map each file to `(year, target, period_index,
   doc_name)` using the existing filename→slot logic from `kpi_backfill.py`.
   Print candidates individually (existing slot by `DOC_ID` vs new slot).
2. **Phase B — commit**: per slot inside `TransactionTemplate`:
   - resolve/insert `KPI_DOC_T` metadata row;
   - `INSERT APP_FILE (file_id=UUID, ref_id='KPI_DOC:<DOC_ID>', file_name,
     file_type='application/pdf', file_data, file_size)`;
   - `UPDATE KPI_DOC_T SET APP_FILE_ID=...` (record `SOURCE_PATH` for audit);
   - history row still carries the old pre-migration BLOB for archival.
3. Options: `--force` re-migrates; `--max-total-mb` guard; `--target` filter;
   verify list identical between dry-run and commit (no drift).
4. Rollback: `UPDATE KPI_DOC_T SET APP_FILE_ID=NULL` + delete seeded `APP_FILE` rows.

Legacy static mirror (`WebConfig.java:30`, `/2025/** → file:${kpi.root}`) stays active
for HTML/JS/CSS assets only; it must no longer be the source of any PDF.

---

## 8.3 App changes

- `KpiDao.getDocBlob` — JOIN `KPI_DOC_T.APP_FILE_ID → APP_FILE` and return bytes from
  `APP_FILE`; while `APP_FILE_ID` is NULL, fall back to `DOC_FILE` (graceful during
  migration, then removed).
- `KpiDocService.upsertDoc` — write `APP_FILE` + `KPI_DOC_T` metadata in the same
  transaction (both via `JdbcTemplate`, same DataSource → atomic); `DOC_FILE` left NULL.
- `KpiController.file` (lines 105–150) — unchanged contract; resolves the blob through
  the new path, still honours `dl`, `kpi.require-view-auth`, audit rules.
- Soft-delete path unchanged (history keeps the BLOB).

---

## 8.4 Verification

- SQL:
  - `SELECT count(*) FROM kpi_doc_t WHERE status='A'` == `SELECT count(*) FROM app_file`;
  - `SELECT count(*) FROM kpi_doc_t WHERE status='A' AND app_file_id IS NULL` == 0;
  - `DOC_FILE` NULL on all active rows after cutover.
- Smoke: `GET /kpi/api/kpi/file?id=<docId>&dl=0` returns `application/pdf` with non-empty
  body sourced from DB; preview iframe renders from DB.
- Records in `KPI-STAGE8-EXECUTION-RESULTS.md`.

---

## Definition of done

- [ ] Schema updated on Oracle + H2 in parity.
- [ ] `kpi_migrate_appfile.py` dry-run and commit both verified; counts match.
- [ ] No active `KPI_DOC_T` row serves from `DOC_FILE` or the filesystem.
- [ ] Upload + download + preview smoke green on public URL.
- [ ] Migration documented in `CHANGELOG-KPI.md` and results doc.