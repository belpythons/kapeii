# KPI Portal — Execution Plan (Stages 7–9)

Planning for the OpenCode session against `D:\KOD ING\KPI` (KPI portal,
Spring Boot standalone product under `portal/portal-kpi`, WebLogic + Oracle).

## Range

| Stage | File | Theme |
|---|---|---|
| 7 | `KPI-STAGE7-PLAN.md` | Reconcile repo vs prod; deliver uncommitted delete/preview/PIC/badge work; PDF preview fallback |
| 8 | `KPI-STAGE8-PLAN.md` | Move every KPI document into `APP_FILE`; make the DB canonical |
| 9 | `KPI-STAGE9-PLAN.md` | Position-based view access; `position_id` from LDAP, PIC-managed |

## Key decisions (confirmed with owner)

1. Folder-stored docs → **everything into `APP_FILE`**; `KPI_DOC_T.DOC_FILE`
   deprecated after migration.
2. `position_id` source = **LDAP attribute** of the user.
3. Access model: **position gates VIEW; existing ACL gates upload/delete**.

## Execution order

1. Stage 7 (smallest risk — ships already-built work).
2. Stage 8 (storage migration — independent of auth).
3. Stage 9 (view gating — depends on Stage 7 LDAP verify + Stage 8 serving path).

## Open items

- Stage 9 blocker: confirm the LDAP attribute holding `position_id` and that the
  directory allows an attribute read after simple bind.

## Status

- [x] Stage 7 planned
- [x] Stage 8 planned
- [x] Stage 9 planned
- [x] Stage 7 executed (code + local verification; prod redeploy pending operator)
- [x] Stage 8 executed (code + schema + H2 verification; Oracle migration & public smoke pending operator)
- [x] Stage 9 executed (code + schema + H2 verification, 27/27; LDAP attribute confirmation + Oracle DDL & public smoke pending)