# CHANGELOG — KPI 2025 LDAP Auth + Oracle BLOB Storage + Audit Trail

## 2026-08-14 — Stage 9: position-based view access (position_id from LDAP)

See `docs/KPI-STAGE9-EXECUTION-RESULTS.md`.

- **Access model (confirmed)**: position gates VIEW; the existing ACL
  (`KPI_ACL_TARGET_T`) still gates upload/delete. `position_id` comes from an
  LDAP attribute (`kpi.ldap.position-attribute`, default `title` — pending IT
  confirmation).
- Schema: new `KPI_POSITION_ACL_T` (PK `(POSITION_ID, KPI_YEAR, TARGET_NAME)`,
  `ACTIVE` + audit cols; FK→`KPI_TARGET_T`, index on `TARGET_NAME`) in
  `sql/02`/`03` + H2 mirror with demo seed; dropped in `99_kpi_drop_all.sql`.
- `KpiProps`: `kpi.view-access.enabled` (default `false`, kill-switch),
  `kpi.view-access.positions` (static override map), `kpi.ldap.position-attribute`.
- `KpiLdapService.positionOf()` — static override first, then an anonymous
  attribute read of the user's entry; never throws, fails closed.
- `KpiDao`: `listPositionAcls` / `upsertPositionAcl` / `deactivatePositionAcl` /
  `positionCanView` / `positionTargets`.
- `KpiController`: `/docs` + `/file` take `username` and gate on position
  (admin bypass; `/file` → 403 + `POSITION_GATE` audit); new admin endpoints
  `GET/POST /api/kpi/positions` and `POST /api/kpi/positions/delete`.
- `pic.html` + `kpi-pic.js`: "Akses Posisi (View)" card (list / save / delete).
- Builds `mvn -Ph2 clean test` → **27/27 green** (new `KpiViewGateSmokeTest`,
  8 tests: allow, deny, list-filter, anonymous, admin-bypass, ACL-unchanged,
  position CRUD). Fixed an H2 test-context collision (each context now gets its
  own in-memory DB name) that had caused a ~13-min hang.
- **Prod pending**: confirm LDAP `position_id` attribute, apply `sql/02/03`,
  set `KPI_VIEW_ACCESS_ENABLED`, redeploy WAR, public smoke (prod-host only).

## 2026-08-14 — Stage 8: all KPI documents into APP_FILE (DB canonical)

See `docs/KPI-STAGE8-EXECUTION-RESULTS.md`.

- **Storage split**: PDF bytes now live in the platform `APP_FILE` table;
  `KPI_DOC_T` holds the `APP_FILE_ID` UUID reference. `DOC_FILE` is deprecated
  post-migration (app writes leave it NULL).
- Schema: `KPI_DOC_T.APP_FILE_ID` + FK/index (`sql/02`, `sql/03`), mirrored in
  the H2 demo schema; idempotent backfill `sql/07_kpi_migrate_appfile.sql`.
- `KpiDao`: `getDocBlob` serves from `APP_FILE` (LEFT JOIN) with `DOC_FILE`
  fallback while migrating; new `insertAppFile`/`deleteAppFile`/`getAppFileBytes`;
  write paths set `APP_FILE_ID`.
- `KpiDocService`: `APP_FILE` + metadata written atomically per slot (same
  DataSource); replaced/soft-deleted files' bytes archived to history first,
  then the orphan `APP_FILE` row is removed.
- New `tools/kpi_migrate_appfile.py` (dry-run default, `--commit` to write).
- Builds `mvn -Ph2 clean test` → 19/19 green.
- **Prod pending**: apply `sql/02/03`, run `sql/07` or the tool, redeploy WAR,
  public smoke (prod-host only).

## 2026-08-14 — Stage 7: deliver delete/preview/PIC/badge work + PDF preview fix

See `docs/KPI-STAGE7-EXECUTION-RESULTS.md`.

- Committed the previously-uncommitted work: per-document **delete button**
  (`kpi-portal.js` trash-can wrapper), **PIC CRUD** (`pic.html` + `kpi-pic.js` +
  `KpiController` `/api/kpi/pics`/`/users` + `KpiDao.listPics/upsertPic/deletePic` +
  `KpiPic` model), **badge-only auth** for upload/delete (`KpiProps` + `KpiAuthService`
  `authenticateBadge`), and the **preview modal** (`kpi-preview.js`/`.css`).
- Cache-bust bumped to `?v=6`.
- **PDF preview fix**: Spring Security's default `X-Frame-Options: DENY` blocked the
  same-origin preview iframe. Now `SAMEORIGIN` (`SecurityConfig.java`) + a HEAD
  preflight fallback in `kpi-preview.js`.
- Fixed missing `LinkedHashMap` import in `KpiDao.java` (clean prod build had failed;
  incremental compile had masked it).
- Builds `mvn -Pprod clean package` → `target/kpi.war` (≈64 MB); tests 19/19 green.
- **Prod pending**: mirror sync of `kpi/2025/**` + WAR redeploy + `smoke_test.sh`
  (prod-host only).

## 2026-08-13 — LDAP auth, Oracle BLOB storage, and audit trail for `/kpi/2025`

Replaces the single shared upload password and `uploads.json`/`_uploads/`
file storage on the KPI 2025 document portal with LDAP-backed per-section
authentication, Oracle BLOB storage with full document history, and an
append-only attempt log (including denied attempts). See
`docs/KPI-ORACLE-AUDIT.md` for the design and `docs/KPI-RUNBOOK.md` for
operations. Full plan: `/home/predator/.claude/plans/fancy-hopping-hippo.md`.

Both `portal-hybrid-v3/` and `portal-kpi/` were **not previously version
controlled** (the house convention was `.bak-<timestamp>` copies — 90+ of
them accumulated in `portal-hybrid-v3/` alone). Both were initialized as
git repositories with a baseline commit immediately before this work
started, specifically so this change has a real diff instead of only a
`.bak` copy to compare against:

- `portal-hybrid-v3` baseline commit: `ae9e6a1` — "chore: baseline snapshot
  before KPI LDAP/Oracle audit-trail work"
- `portal-kpi` baseline commit: `5e730c9` — "chore: baseline snapshot
  before KPI LDAP/Oracle audit-trail work"

### `.bak-20260813090753-prekpidb` backups

Taken immediately before editing each file, per house convention (no git
existed yet at that moment for `portal-hybrid-v3`; the git baseline commit
above was made from these same pre-edit contents). Restoring all three
reverts the code to exactly its state before this project — see
`docs/KPI-RUNBOOK.md` §10 for the full rollback procedure (code + DB).

- `portal-hybrid-v3/serve.py.bak-20260813090753-prekpidb`
- `portal-kpi/kpi/2025/index.html.bak-20260813090753-prekpidb`
- `portal-kpi/kpi/2025/kpi-upload.js.bak-20260813090753-prekpidb`

### `portal-hybrid-v3/` — files created

- `kpi_db.py` — Oracle data-access layer: connection pool
  (`oracledb.create_pool`), `list_docs`/`get_doc_meta`/`get_doc_blob`/
  `list_targets`/`acl_get_user`/`acl_can`/`acl_targets`/`log_attempt`/
  `list_audit`/`upsert_doc`/`soft_delete_doc`/`healthcheck`. No top-level
  `oracledb` import (lazy, per-function) so the module stays importable in
  processes/tests without the package installed.
- `kpi_ldap.py` — dependency-free LDAPv3 simple-bind client (hand-rolled
  BER/DER over `socket`), status taxonomy (`OK`/`INVALID_CREDENTIALS`/
  `NO_SUCH_USER`/`MISCONFIGURED`/`UNREACHABLE`/`THROTTLED`/`DISABLED`),
  empty-credential and RFC 4514 DN-escaping guards, in-process throttle.
- `sql/00_README.md`, `01_kpi_sequences.sql`, `02_kpi_tables.sql`,
  `03_kpi_constraints_indexes.sql`, `04_kpi_seed_target.sql`,
  `05_kpi_seed_acl.sql`, `06_kpi_grants.sql`, `99_kpi_drop_all.sql` — full
  schema for the six `KPI_*` tables, seed data (44 targets, 22 accounts,
  95 grants), and rollback. Never run against a live database during
  authoring (see `sql/00_README.md`'s header).
- `tools/kpi_backfill.py` — migrates the 141 pre-existing static PDFs
  (plus any `uploads.json` leftovers) into `KPI_DOC_T`. `--dry-run` by
  default; `--check-paths` mode needs no DB and was verified locally
  against the real `portal-kpi/kpi/2025/index.html` (141 anchors parsed,
  matching the plan's verified count exactly).
- `docs/KPI-ORACLE-AUDIT.md` — architecture, ER diagram, column
  dictionary, deny-reason taxonomy, auth decision table, design rationale.
- `docs/KPI-RUNBOOK.md` — env vars, ACL grant/revoke, document restore
  from history, audit log queries, health-check field reference, rollback.
- `CHANGELOG-KPI.md` — this file.

### `portal-hybrid-v3/serve.py` — modified

New `_kpi_authenticate`/`_kpi_authorize`/`_kpi_deny_message` methods;
`_kpi_upload`/`_kpi_delete` rewritten against `kpi_db`/`kpi_ldap` instead
of `uploads.json`/`_uploads/`; new read endpoints `GET /api/kpi/docs`,
`GET /api/kpi/file`, `GET /api/kpi/targets`, `GET /api/kpi/audit`,
`GET /api/kpi/health`; `KPI_*` config constants (`:661-680`).

### `portal-kpi/kpi/2025/` — files created

- `kpi-portal.js` — DOM-enhancement pass: stamps `target_name`/
  `period_index` onto every pill, overlays `/api/kpi/docs` results onto
  the server-rendered static markup, adds the delete-button wrapper.
  Untouched pills keep their original new-tab behavior, by design.
- `kpi-preview.js`, `kpi-preview.css` — same-origin `<iframe>` preview
  modal (download/delete/close), replacing the old new-tab-only behavior.

### `portal-kpi/kpi/2025/` — files modified

- `index.html` — inline `uploads.json` overlay script (formerly
  `:260-288`) replaced with `<script>`/`<link>` tags for the three files
  above. The remaining ~260 lines of server-rendered markup are untouched.
- `kpi-upload.js` — fixed the `period_label` bug (`periodLabel` was
  received but never written to `form.dataset`, so the field always
  arrived empty at the server); POST target changed to the absolute
  `/api/kpi/upload`; `window.location.reload()` replaced with an in-place
  pill swap so a successful upload no longer collapses the accordion
  section the user was working in.
