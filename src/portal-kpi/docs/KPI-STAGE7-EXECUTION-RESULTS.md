# KPI Portal — Stage 7 Execution Results: Reconcile Repo vs Prod & Close Observed Gaps

> Status: **DONE (code, build, local verification)**. Live prod HTTP probes and
> WAR/mirror redeploy remain **prod-host-only** — WebLogic + Oracle are not
> reachable from the dev box (see `KPI-PRODUCTION-CUTOVER.md` §0).
>
> Plan: `KPI-STAGE7-PLAN.md`. Branch: `main` (portal-kpi).

## 7.0 Reconcile findings (hypothesis confirmed)

- **Working-tree hypothesis confirmed.** `git status` at start showed all
  delete/preview/PIC/badge work uncommitted: `M` on `kpi/2025/*.js/css`,
  `KpiController.java`, `KpiDao.java`, `KpiAuthService.java`, `KpiDocService.java`,
  `SecurityConfig.java`, `KpiProps.java`, `pom.xml`, plus untracked `pic.html`,
  `kpi-pic.js`, `KpiPic.java`, `scripts/`, `src/test/`, `README.md`, docs. This is
  the likely reason the observed UI/auth features were absent from prod.
- Cache-bust was `?v=5` on the three app JS bundles (`kpi-upload.js`/`kpi-preview.js`
  /`kpi-portal.js`), `?v=3` on `kpi-preview.css`, `?v=2` on `pic.html`'s
  `kpi-modern.css`.
- **Live prod HTTP probes were NOT run** — `10.10.1.187` (Oracle) and the WebLogic
  host are unreachable from this dev machine. Blocked; handed to the prod operator.

## 7.1 Deliver uncommitted work + rebuild

Commits on `main`:

| Commit | Content |
|---|---|
| `5cecf48` | Deliver delete/preview/PIC/badge work; preview HEAD preflight; `?v=6` cache-bust (`index.html`, `pic.html`) |
| `82cf84f` | Fix missing `java.util.LinkedHashMap` import in `KpiDao.java` (a clean prod build failed; prior incremental compile masked it) |
| `80456d3` | Allow same-origin iframe: `headers().frameOptions().sameOrigin()` |

- Cache-bust bumped `?v=6` on the three JS bundles + `kpi-preview.css` + `pic.html`'s
  `kpi-modern.css`.
- Build: `mvn -Pprod clean package -DskipTests` → **BUILD SUCCESS**,
  `target/kpi.war` = **64,306,539 B**.
- WAR verified to contain `KpiPic.class`, `SecurityConfig.class`, `KpiDao.class`.
  (Static `kpi/2025/**` is served from `${kpi.root}` filesystem, not the WAR — the
  mirror must be synced to prod separately; see Deploy note below.)

## 7.2 Badge-only delete — verified locally (H2)

Live roundtrip against a local H2 instance of the rebuilt WAR:

1. `POST /api/kpi/upload` (badge-only, `username=admin`, no password) →
   `{"ok":true,"doc_id":1000,"action":"UPLOAD"}`.
2. `GET /api/kpi/file?id=1000&dl=0` → `200`, `application/pdf`, 81 B.
3. `POST /api/kpi/delete` `{"username":"admin","doc_id":1000}` →
   `{"ok":true}`.

## 7.3 PDF preview robustness

Two changes, both verified against the running WAR:

1. **HEAD preflight** (`kpi-preview.js` `renderFrame`): before mounting the iframe,
   `fetch(src, {method:'HEAD'})` checks HTTP status and `content-type`. A blocked
   inline view (401, HTML error page) that still fires the iframe `load` event now
   degrades to the "Buka di tab baru" link instead of a blank modal. Catch/fallback
   keeps iframe path when HEAD is unsupported.
2. **`X-Frame-Options: SAMEORIGIN`** (`SecurityConfig.java`): Spring Security's
   default `X-Frame-Options: DENY` blocks **all** framing, including same-origin —
   the actual cause of a blank PDF preview. `SAMEORIGIN` still prevents cross-site
   clickjacking while letting the same-origin modal render PDFs. Confirmed on the
   running instance: `HTTP ... X-Frame-Options: SAMEORIGIN`.

## 7.4 Verification gate

- Maven test suite **19/19 green** (`KpiPortalSmokeTest` 9, `KpiAuthServiceTest` 10;
  0 failures, 0 errors) — `mvn test` = BUILD SUCCESS.
- Live H2 checks against the rebuilt WAR:
  - `/api/kpi/health` → `db.ok=true`, `docs=0`.
  - `/api/kpi/users` → `ok=true`, 4 users (was a **500 "Unresolved compilation
    problem: LinkedHashMap"** before the `82cf84f` import fix).
  - `/api/kpi/pics?year=2025` → `ok=true`, 1 item.
  - `/2025/pic.html` → `200` (5,203 B).
  - upload → download → delete roundtrip: all `ok`.

## Deploy note (prod operator — NOT run from dev)

- Sync `portal-kpi/kpi/2025/**` (incl. `pic.html`, `kpi-pic.js`, `?v=6` `index.html`)
  to prod `${kpi.root}` mirror.
- Redeploy `target/kpi.war` per `KPI-PRODUCTION-CUTOVER.md` §1.1 (WLST/console),
  context-root `/kpi`.
- Run `scripts/prod/smoke_test.sh` (11 cases) against the public URL; verify delete
  button, PDF preview modal, `pic.html` CRUD, and badge-only delete/flip-to-`STATUS='D'`.
- Record outcomes here before closing.

## Definition of done

- [x] All Stage-7 working-tree changes committed; `git status` shows no Stage-7 files.
- [x] Rebuilt prod WAR contains delete/preview/PIC/badge code.
- [x] 19/19 tests green; live H2 roundtrip + endpoints verified.
- [x] Preview robustness added (HEAD preflight + SAMEORIGIN) and verified.
- [ ] CHANGELOG updated with released set (see below).
- [ ] Prod redeploy + public smoke test (prod-host operator).
