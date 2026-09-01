# KPI Portal — Stage 9 Execution Results: Position-based View Access (position_id from LDAP)

> Status: **DONE (code, schema, build, local verification)**. One go-live
> **blocker remains open**: confirm the real LDAP attribute carrying
> `position_id` (default `title`) and that the directory permits an attribute
> read after simple bind (see §9.5 / DoD). Prod Oracle DDL + redeploy + public
> smoke are **prod-host-only** — WebLogic + Oracle are not reachable from the
> dev box (see `KPI-PRODUCTION-CUTOVER.md` §0).
>
> Plan: `KPI-STAGE9-PLAN.md`. Branch: `main` (portal-kpi).

## 9.1 Schema (Oracle + H2 parity)

New `KPI_POSITION_ACL_T`:

| File | Change |
|---|---|
| `sql/02_kpi_tables.sql` | `KPI_POSITION_ACL_T` — `POSITION_ID VARCHAR2(64) NOT NULL`, `KPI_YEAR NUMBER(4) NOT NULL`, `TARGET_NAME VARCHAR2(100 CHAR) NOT NULL`, `ACTIVE CHAR(1) DEFAULT 'Y' NOT NULL`, audit cols; PK `(POSITION_ID, KPI_YEAR, TARGET_NAME)` |
| `sql/03_kpi_constraints_indexes.sql` | PK + `CHECK (ACTIVE IN ('Y','N'))` + FK `KPI_POS_ACL_FK_TARGET → KPI_TARGET_T(TARGET_NAME, KPI_YEAR)` + index on `TARGET_NAME` |
| `src/main/resources/db/kpi-h2-schema.sql` | Table + PK + FK mirrored; demo seed row `('DIRECTOR', 2025, 'IT Section', 'Y', ...)` so the H2 smoke has a grant to exercise |
| `sql/99_kpi_drop_all.sql` | Drops `KPI_POSITION_ACL_T`; `sql/00_README.md` now counts 7 `KPI_*` tables |

## 9.2 LDAP attribute read

- `KpiLdapService.positionOf(username)` — **static override map first**, then an
  anonymous `readPositionAttribute()` that does a direct attribute read on the
  user's entry (`base`, filter `cn=<uid>`, attribute = configured
  `kpi.ldap.position-attribute`). Never throws; any failure returns `null`
  (view then fails closed). Existing allowlist/throttle/aggregation hardening
  untouched.
- `KpiProps`: `Ldap.positionAttribute` (`kpi.ldap.position-attribute`, default
  `title` — **pending IT confirmation**), and `ViewAccess` block:
  `kpi.view-access.enabled` (default `false`), `kpi.view-access.positions`
  (`"user:pos;user:pos"` static override map, used by tests and as an escape
  hatch).

## 9.3 PIC management of position → target

- `KpiDao`: `listPositionAcls(year, target)`, `upsertPositionAcl` (update-then-
  insert, same pattern as PIC grants), `deactivatePositionAcl` (soft, sets
  `ACTIVE='N'`), plus `positionCanView` and `positionTargets` for the gating
  path.
- `KpiController` endpoints (gated by `positionAdmin()` — platform admin session
  **or** body `admin_user`/`admin_password` with `IS_ADMIN='Y'`):
  - `GET  /api/kpi/positions` — list active mappings,
  - `POST /api/kpi/positions` — upsert one mapping,
  - `POST /api/kpi/positions/delete` — soft deactivate.
- `pic.html` + `kpi-pic.js`: new **"Akses Posisi (View)"** card — target /
  position / admin-password form, mapping list table, load / save / delete
  wired to `/positions`. `showStatus` refactored to `(el, msg, ok)`.

## 9.4 View gating

When `kpi.view-access.enabled`:

1. `resolveViewer()` — session badge when `kpi.require-view-auth`, else the
   `username` request param; the position is **always** resolved server-side via
   `ldap.positionOf`.
2. `viewAllowed(target, year)` — `IS_ADMIN='Y'` → allow; else position must be
   in `KPI_POSITION_ACL_T` for `(KPI_YEAR, TARGET_NAME)` (via `positionCanView`).
3. Applied to:
   - `GET /api/kpi/docs` — accepts optional `username`, filters the list to
     permitted targets;
   - `GET /api/kpi/file` — accepts optional `username`, returns **403** when the
     target is not permitted, audited as `VIEW / DENIED / POSITION_GATE`.
4. `kpi.require-view-auth` semantics unchanged; upload/delete still use
   `KPI_ACL_TARGET_T` only.

## 9.5 Verification

- **`mvn -Ph2 clean test` → 27/27 green** (was 19/19). New
  `KpiViewGateSmokeTest` (8 tests): allowed view → 200; denied view → 403;
  docs list filtered; anonymous denied; admin bypass → 200; upload/delete ACL
  unchanged after enabling view gating; admin position CRUD (grant MANAGER →
  200, wrong password → 403).
- **H2 context-collision fix worth noting**: the smoke test boots its own
  Spring context while `KpiPortalSmokeTest`'s is still alive in the same JVM,
  and both shared `jdbc:h2:mem:kport` → the second context's schema init failed
  on `Sequence "seq_kpi_doc" already exists` and the failed context leaked
  non-daemon H2/Hikari threads (which made `mvn` hang ~13 min instead of
  failing fast). Fix: `KpiViewGateSmokeTest` overrides
  `spring.datasource.url=jdbc:h2:mem:kport_vg;...` so each context owns a fresh
  DB. Suite now exits cleanly.
- `mvn -Ph2 clean package -DskipTests` → `target/kpi.war` (64.7 MB).
- **Go-live blocker (open):** confirm the real LDAP attribute holding
  `position_id` (default `title`) and directory attribute-read permission.

## Prod pending (prod-host operator)

1. Apply `sql/02` + `sql/03` to BADAK_UTIL (adds `KPI_POSITION_ACL_T`).
2. Set `KPI_VIEW_ACCESS_ENABLED=true` and (if the attribute differs) the
   `KPI_LDAP_POSITION_ATTRIBUTE` env var; seed `KPI_POSITION_ACL_T` rows.
3. Redeploy WAR; public smoke: deny (403) for an unauthorized position, allow
   for a granted one, admin bypass.

## Definition of done

- [x] `KPI_POSITION_ACL_T` created on Oracle SQL + H2 and seeded/marked.
- [ ] LDAP attribute read implemented **and confirmed reachable on prod LDAP**
  (blocker — IT confirmation pending).
- [x] PIC page manages position→target mappings.
- [x] Docs list + file endpoint honour view gating with admin bypass.
- [x] H2/smoke covering allow, deny, admin-bypass, ACL-unchanged (27/27).
- [x] Results + `CHANGELOG-KPI.md` updated; blocking LDAP-attribute question
  recorded (open) in the overview.

## Related

- `docs/KPI-STAGE9-PLAN.md` (plan), `docs/KPI-STAGES-7-9-OVERVIEW.md` (status).
- `KpiLdapService.java`, `KpiPositionAcl.java`, `KpiDao.java`, `KpiController.java`,
  `pic.html`, `kpi-pic.js`, `KpiViewGateSmokeTest.java`.
