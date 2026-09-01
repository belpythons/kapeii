# KPI Portal — Stage 9 Plan: Position-based View Access (position_id from LDAP)

> Goal: PICs define, per target/department, which `position_id`(s) may **view**
> documents. At request time the viewer's position is resolved from an **LDAP
> attribute**. Upload/delete remain governed by the existing per-user ACL
> (`KPI_ACL_TARGET_T`, `CAN_UPLOAD`/`CAN_DELETE`).
>
> Decision (confirmed): **Position gates VIEW; ACL gates upload/delete.**
> `position_id` source = **LDAP attribute of the user**.
>
> Blocking question to confirm before go-live: which LDAP attribute carries
> `position_id` (e.g. `title`), and whether the directory permits an attribute
> read after simple bind.

---

## 9.1 Schema

1. New `KPI_POSITION_ACL_T`:
   - `POSITION_ID VARCHAR2(64) NOT NULL`
   - `KPI_YEAR NUMBER(4) NOT NULL`
   - `TARGET_NAME VARCHAR2(100 CHAR) NOT NULL`
   - `ACTIVE CHAR(1) DEFAULT 'Y' NOT NULL`
   - audit cols (`CREATED_BY`, `CREATED_DATE`, `UPDATED_BY`, `UPDATED_DATE`)
   - PK `(POSITION_ID, KPI_YEAR, TARGET_NAME)`; index on `TARGET_NAME`.
2. Add to `sql/02_kpi_tables.sql` + `03_kpi_constraints_indexes.sql` and mirror in
   `src/main/resources/db/kpi-h2-schema.sql`. Seed empty.
3. `KpiProps` additions (env-driven like the rest):
   - `kpi.view-access.enabled` (default `false`) — kill-switch;
   - `kpi.ldap.position-attribute` (default e.g. `title`) — **confirm real attribute
     with IT**.

---

## 9.2 LDAP attribute read

- `KpiLdapService`: after a successful bind, perform an entry read for the binder
  (`base`, `cn=<user>` or `badgeNumber` search) and return the configurable
  `position-attribute` value. Add `positionOf(username)` using an authenticated
  `DirContext`/`LdapTemplate`.
- Non-LDAP / local-only users: position undefined → view granted only via
  `IS_ADMIN='Y'`, or ignored when `kpi.view-access.enabled=false`.
- Keep all existing hardening (allowlist, throttle, never-throw aggregation).

---

## 9.3 PIC management of position → target

1. `KpiDao`: `listPositionAcls`, `upsertPositionAcl`, soft `deactivatePositionAcl`
   (same pattern as the existing PIC grant DAO methods at `KpiDao.java:339-452`).
2. `KpiController` endpoints (restricted to `IS_ADMIN='Y'` or existing PIC grants —
   confirm admin-only initially):
   - `GET  /api/kpi/positions` — list active mappings,
   - `POST /api/kpi/positions` — upsert one mapping,
   - `DELETE /api/kpi/positions` — soft deactivate.
3. Extend `pic.html` + `kpi-pic.js` with an "Akses Posisi" section: pick
   `position_id` + target, add/remove rows. Reuse existing PIC UX patterns.

---

## 9.4 View gating

At request time, when `kpi.view-access.enabled`:

1. Resolve the viewer:
   - session badge (view-auth on), or `username` param (badge-only flow);
2. Resolve the viewer's position via LDAP attribute read (§9.2);
3. Allow view access to a document's target when:
   - position ∈ `KPI_POSITION_ACL_T` for `(KPI_YEAR, TARGET_NAME)`, **or**
   - actor `IS_ADMIN='Y'`;
4. Apply where:
   - `GET /api/kpi/docs` — list filtered to permitted targets;
   - `GET /api/kpi/file` — return 403 when the target is not permitted;
5. Honour existing `kpi.require-view-auth` semantics unchanged.

Upload/delete continue to use `KPI_ACL_TARGET_T` only — untouched.

---

## 9.5 Verification

- H2 seed: user `132083` + one position grant; tests:
  - allowed view → 200;
  - disallowed view → 403;
  - admin bypass → 200;
  - upload/delete ACL unchanged after enabling view gating.
- Update `scripts/prod/smoke_test.*` if 403 is a plausible outcome on the public URL.
- Records in `KPI-STAGE9-EXECUTION-RESULTS.md`.

---

## Definition of done

- [ ] `KPI_POSITION_ACL_T` created on Oracle + H2 and seeded/marked.
- [ ] LDAP attribute read implemented and confirmed reachable on prod LDAP.
- [ ] PIC page manages position→target mappings.
- [ ] Docs list + file endpoint honour view gating with admin bypass.
- [ ] H2/smoke covering allow, deny, admin-bypass, ACL-unchanged.
- [ ] Results + `CHANGELOG-KPI.md` updated; blocking LDAP-attribute question closed.