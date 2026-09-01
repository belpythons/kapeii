# KPI Portal — Stage 7 Plan: Reconcile Repo vs Prod & Close Observed Gaps

> Goal: the uncommitted UI/auth work reaches production, and the observed production
> failures (delete button, PDF preview, PIC CRUD page) are reproduced then resolved.
> **No schema change in this stage.**
>
> Scope: `portal-kpi` (Spring Boot standalone product, WebLogic + Oracle).
> Associated doc: `KPI-PRODUCTION-CUTOVER.md`, `KPI-STAGE6-EXECUTION-RESULTS.md`.

---

## 7.0 Reproduce & reconcile against prod (READ-ONLY)

Do not change anything yet. Establish what the deployed environment actually contains.

1. Diff `git status` (working tree) against the deployed artifact:
   - Confirm whether `pic.html`, `kpi-pic.js`, `KpiPic.java`, the delete button
     (`kpi-portal.js:61`), and the preview logic (`kpi-preview.js`) are present on the
     prod mirror (`${kpi.root}`) and inside the deployed WAR.
2. HTTP probes:
   - `curl /kpi/api/kpi/health` → expect `db.ok=true`, `ldap.ok=true`.
   - `curl /kpi/2025/pic.html` → 200 or 404.
   - Compare the cache-bust version (`?v=`) in prod `index.html` vs repo (`v=5`).
3. Record every divergence in `KPI-STAGE7-EXECUTION-RESULTS.md` before touching anything.

**Hypothesis (validate first):** the delete-UI, preview, PIC, and badge work is
**uncommitted** locally (`git status` shows `M` on `kpi/2025/*.js/css`,
`KpiController.java`, `KpiDao.java`, etc.; untracked `pic.html`, `kpi-pic.js`,
`KpiPic.java`), so the prod WAR/mirror simply does not contain it.

---

## 7.1 Commit the working tree / redeploy

1. Commit all modified and untracked files:
   - `kpi/2025/{index.html,kpi-portal.js,kpi-preview.js,kpi-upload.js,...}`
   - `kpi/2025/pic.html`, `kpi/2025/kpi-pic.js`
   - `src/main/.../controller/KpiController.java`, `repository/KpiDao.java`,
     `model/KpiPic.java`, plus tests/scripts.
2. Bump the asset cache-bust version `?v=6` in `kpi/2025/*.html`.
3. Build: `mvn -Pprod package` → `target/kpi.war` (±64 MB).
4. Redeploy per `KPI-PRODUCTION-CUTOVER.md` §1.1 (WebLogic/WLST) and sync
   `kpi/2025/**` to the prod meta mirror `${kpi.root}`.
5. Update `docs/CHANGELOG-KPI.md` with the released set.

---

## 7.2 Confirm badge-only delete against prod

- Wired today at `KpiController.java:485` (`POST /api/kpi/delete`) + `SecurityConfig`
  permit lines; guarded by `props.isBadgeOnlyAuth()`.
- Prod check: `POST /kpi/api/kpi/delete` with `{ username, doc_id }` (no password).
  Pass = `200 {"ok":true}` and the row flips `STATUS='D'`.
- If it fails only because the deployed WAR is stale → resolved by §7.1, no code change.

---

## 7.3 PDF preview robustness

- Add a fallback in `kpi-preview.js` `renderFrame`:
  - if the iframe returns an error page / 401 (view-auth enabled, or WebLogic adds
    `X-Frame-Options`/CSP that blocks inline PDF), render a "buka dokumen" link to
    `/kpi/api/kpi/file?id=<docId>` instead of leaving a blank modal body.
- Only apply if §7.0 shows the preview actually broken in prod; otherwise document as
  already-working.

---

## 7.4 Verification gate

- Run `scripts/prod/smoke_test.sh` against the public URL — all 11 cases
  (health, redirect, static grid, upload, docs, download, delete, 4 deny paths).
- Manual check: delete button visible per upload row; PDF preview modal renders;
  `pic.html` reachable and CRUD works.
- Record results in `KPI-STAGE7-EXECUTION-RESULTS.md`.

---

## Definition of done

- [ ] All working-tree changes committed; `git status` clean.
- [ ] Redployed WAR + mirror contain delete/preview/PIC/badge code.
- [ ] Smoke test 11/11 green on public URL.
- [ ] Preview fallback added (or documented as unnecessary).
- [ ] `CHANGELOG-KPI.md` and `KPI-STAGE7-EXECUTION-RESULTS.md` updated.