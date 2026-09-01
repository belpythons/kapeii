# KPI 2025 — LDAP Auth + Oracle BLOB Storage + Audit Trail

Architecture reference for the KPI document portal (`/kpi/2025`, served by
`serve.py`). Every claim below is cross-checked against the actual code in
this repo (`kpi_db.py`, `kpi_ldap.py`, `serve.py`'s `_kpi_*` methods,
`sql/02_kpi_tables.sql`) as it exists today, not the planning draft's
estimated figures.

## 1. Architecture: before / after

**Before** (legacy, `serve.py:1111-1194` prior to this work, and the PHP
`kpi-portallama/2025/upload_process.php`):

- One hardcoded global `admin` password protected all 264 upload slots
  (44 org rows × 6 periods). Any holder of that one password could
  overwrite any section's documents — the per-section gating that
  `upload_process.php:30-48` implemented in the legacy PHP app was never
  ported when the page moved to Python.
- PDFs were files on disk under `KPI_ROOT/_uploads/`; metadata lived in a
  single `uploads.json` file rewritten whole on every upload/delete.
- Re-upload to a slot dropped the old `uploads.json` entry but never
  deleted the old PDF file — an orphan-file bug (`serve.py:1146-1148` in
  the old code).
- Delete was a hard `unlink()` (`serve.py:1185-1191` in the old code) with
  nothing recorded: no history, no "who deleted what", and denied attempts
  were not recorded anywhere at all.
- Preview opened the PDF in a new browser tab; there was no delete UI.

**After** (this work):

- Identity is proven by LDAP simple-bind (`kpi_ldap.py`) against
  `rldapbtg.badaklng.com:389`, falling back to a locally stored PBKDF2
  password only when the directory is confirmed *unreachable* — never when
  it actively rejects a password.
- Permission is the legacy per-section ACL, moved verbatim into Oracle
  (`KPI_ACL_TARGET_T`), checked by exact-match row lookup
  (`kpi_db.acl_can`) — the direct successor to
  `upload_process.php`'s `in_array(..., true)`.
- Every document is a BLOB in `KPI_DOC_T` (Oracle `10.10.1.187:1521/XE`,
  schema `BADAK_UTIL`) — no more files on disk for anything uploaded
  through the new path. Every overwrite is preserved in
  `KPI_DOC_HISTORY_T` (full previous blob included) before being
  overwritten. Every create/update/delete *attempt*, including every
  denial, is appended to `KPI_AUDIT_LOG_T`.
- Delete is soft (`KPI_DOC_T.STATUS='D'`, blob nulled, full pre-delete
  state preserved in history) — nothing is ever hard-deleted from the
  database, matching the "never delete/modify on disk" rule applied to the
  original 141 static PDFs during backfill.
- The frontend (`kpi-portal.js` + `kpi-preview.js` + `kpi-preview.css`)
  adds a same-origin `<iframe>` preview modal with download/delete, laid
  over the existing static-rendered `index.html` as a non-destructive
  DOM-enhancement pass.

| | Before | After |
|---|---|---|
| Identity | One shared password (`serve.py:1111-1115`, old) | LDAP simple-bind per user, PBKDF2 local fallback only when LDAP is unreachable |
| Authorization | None (any authenticated caller could write any slot) | Per-`(username, year, target_name)` grant, exact-match, `KPI_ACL_TARGET_T` |
| Storage | Files under `_uploads/`, one JSON index | Oracle BLOB, `KPI_DOC_T`, one row per slot |
| History | None (overwrite/delete destroyed the prior state) | `KPI_DOC_HISTORY_T`, full previous blob kept on every UPDATE/DELETE |
| Audit | None; denials invisible | `KPI_AUDIT_LOG_T`, append-only, includes every `DENIED`/`ERROR` |
| Delete | Hard `unlink()`, no trace | Soft delete (`STATUS='D'`), fully recoverable from history |
| Preview | New tab, no delete UI | Same-origin iframe modal, download + delete in place |

## 2. ER diagram (text)

```
KPI_TARGET_T (KPI_YEAR, TARGET_NAME)  [PK: KPI_YEAR, TARGET_NAME]
   │  org taxonomy — 44 rows for KPI_YEAR=2025, tree via PARENT_TARGET
   │
   ├──< KPI_DOC_T (KPI_YEAR, TARGET_NAME) ─── FK KPI_DOC_FK_TARGET
   │        [PK: DOC_ID]  [UNIQUE: KPI_YEAR, TARGET_NAME, PERIOD_INDEX]
   │        one row per (year, target, period) slot, current BLOB
   │        │
   │        └──(no FK, DOC_ID copied verbatim)──> KPI_DOC_HISTORY_T
   │                 [PK: HIST_ID]
   │                 append-only: one row per UPDATE ('U') or DELETE ('D')
   │                 against a KPI_DOC_T row, full previous blob included
   │
   └──< KPI_ACL_TARGET_T (KPI_YEAR, TARGET_NAME) ─── FK KPI_ACL_TGT_FK_TARGET
            [PK: USERNAME, KPI_YEAR, TARGET_NAME]
            grant row: can this user upload/delete to this slot's target?
            │
            │ FK KPI_ACL_TGT_FK_USER (ON DELETE CASCADE)
            ▼
       KPI_ACL_USER_T (USERNAME)  [PK: USERNAME]
            accounts — AUTH_MODE LDAP/LOCAL/BOTH, optional PASSWORD_HASH

KPI_AUDIT_LOG_T  [PK: LOG_ID]  — standalone, NO foreign key to anything.
   Records every create/update/delete ATTEMPT (including denials) with
   plain unenforced ACTOR_USER/TARGET_NAME/DOC_ID columns, so the log
   survives regardless of what happens to the rows/accounts it describes.
```

Six tables total. `KPI_DOC_HISTORY_T` and `KPI_AUDIT_LOG_T` are
deliberately *not* foreign-keyed to the tables they describe — both must
outlive whatever they're recording (a denied upload has no `DOC_ID` at
all; an account can be dropped without losing its audit trail).

## 3. Column dictionary

Source of truth: `sql/02_kpi_tables.sql`.

### `KPI_TARGET_T` — org taxonomy (44 rows, KPI_YEAR=2025)

| Column | Type | Purpose |
|---|---|---|
| KPI_YEAR | NUMBER(4) | Part of PK. Grants/docs are scoped per year. |
| TARGET_NAME | VARCHAR2(100 CHAR) | Part of PK. Exact org-row name as it appears in `index.html`'s `.kpi-row-name` (e.g. `'F & A DEPT'`). |
| ROW_LEVEL | VARCHAR2(10) | `MAIN` / `SUB` / `SECTION`, mirrors `index.html`'s `is-main`/`is-sub`/`is-section` CSS classes. |
| PARENT_TARGET | VARCHAR2(100 CHAR) | NULL for MAIN rows; otherwise the enclosing row's `TARGET_NAME`. |
| DIVISION | VARCHAR2(100 CHAR) | Always the enclosing top-level MAIN row's name, including for the MAIN row itself. |
| DISPLAY_ORDER | NUMBER(4) | Document order (10, 20, 30, …) — gaps left for manual reordering. |
| ACTIVE | VARCHAR2(1) | `Y`/`N`. |
| CREATED_BY / CREATED_DATE | VARCHAR2(32) / DATE | Seed rows carry `CREATED_BY='SEED'`. |
| UPDATED_BY / UPDATED_DATE | VARCHAR2(32) / DATE | NULL until first change. |

### `KPI_DOC_T` — current document per slot

| Column | Type | Purpose |
|---|---|---|
| DOC_ID | NUMBER(12) | PK. `SEQ_KPI_DOC.NEXTVAL`. One `DOC_ID` per slot for the slot's *entire life* — soft delete never frees it. |
| KPI_YEAR / TARGET_NAME / PERIOD_INDEX | NUMBER(4) / VARCHAR2(100 CHAR) / NUMBER(2) | Together UNIQUE (`KPI_DOC_UK_SLOT`) — the "one row per slot" invariant the whole design leans on. `PERIOD_INDEX` is CHECK'd `BETWEEN 0 AND 5`. |
| PERIOD_LABEL | VARCHAR2(60 CHAR) | Human label (`'Tri Wulan - I'`, …), always derived server-side from `KPI_PERIODS`, never trusted from the client. |
| DOC_NAME | VARCHAR2(255 CHAR) | Sanitized original filename. |
| CONTENT_TYPE | VARCHAR2(128) | Default `'application/pdf'`. |
| DOC_SIZE | NUMBER | Bytes. CHECK `BETWEEN 0 AND 31457280` (30 MB, matches `serve.py`'s upload cap). |
| DOC_SHA256 | VARCHAR2(64) | Hex digest of `DOC_FILE`, used for de-dup detection (`KPI_DOC_IX_SHA`). |
| DOC_FILE | BLOB | The document itself. NULL once `STATUS='D'` (soft delete nulls it — the real bytes live on in history). BASICFILE storage (no license needed); the SECUREFILE COMPRESS/DEDUPLICATE variant is documented commented-out pending an Advanced Compression license check. |
| SOURCE_PATH | VARCHAR2(500 CHAR) | Reserved/unused by current code paths (NULL on every INSERT/UPDATE in `kpi_db.py`). |
| STATUS | VARCHAR2(1) | `A` (active) / `D` (soft-deleted). |
| CREATED_BY / CREATED_DATE | VARCHAR2(32) / DATE | Stamped once, at first INSERT. `CREATED_DATE` is always `SYSTIMESTAMP` at write time — there is no parameter path to backdate it (relevant to the backfill's known limitation, see `tools/kpi_backfill.py`'s docstring). |
| UPDATED_BY / UPDATED_DATE | VARCHAR2(32) / DATE | Who/when last touched the row (upload, replace, or soft delete). |

### `KPI_DOC_HISTORY_T` — append-only, previous row *including* previous blob

| Column | Type | Purpose |
|---|---|---|
| HIST_ID | NUMBER(12) | PK. `SEQ_KPI_DOC_HISTORY.NEXTVAL`. |
| HIST_ACTION | VARCHAR2(1) | `U` (superseded by a re-upload) / `D` (superseded by a soft delete). |
| DOC_ID | NUMBER(12) | Which slot this snapshot belonged to. No FK (deliberately — see §2). |
| KPI_YEAR / TARGET_NAME / PERIOD_INDEX / PERIOD_LABEL | — | Copied verbatim from the row being archived. |
| DOC_NAME / CONTENT_TYPE / DOC_SIZE / DOC_SHA256 / DOC_FILE / SOURCE_PATH / STATUS | — | Copied verbatim — this is the *previous* state, byte-for-byte, including the previous BLOB. |
| CREATED_BY / CREATED_DATE | — | Carried over from the original row (who/when the slot was first created), not who made *this* change. |
| UPDATED_BY / UPDATED_DATE | VARCHAR2(32) NOT NULL / DATE NOT NULL DEFAULT SYSDATE | Who/when performed *this* supersession (the upload or delete that pushed the row into history). |

### `KPI_AUDIT_LOG_T` — every attempt, including denials

| Column | Type | Purpose |
|---|---|---|
| LOG_ID | NUMBER(12) | PK. `SEQ_KPI_AUDIT_LOG.NEXTVAL`, `CACHE 50` (highest-volume sequence by far). |
| LOG_DATE | DATE DEFAULT SYSDATE | When. |
| ACTION | VARCHAR2(16) | `UPLOAD` / `REPLACE` / `DELETE` / `DOWNLOAD` / `VIEW` / `MIGRATE`. |
| RESULT | VARCHAR2(16) | `OK` / `DENIED` / `ERROR` (CHECK-constrained). |
| DENY_REASON | VARCHAR2(64) | See §5 taxonomy. NULL when `RESULT='OK'`. |
| AUTH_METHOD | VARCHAR2(16) | `LDAP` / `LOCAL` / `LOCAL_FALLBACK` / NULL (anonymous paths: docs list, file view/download without a session). |
| ACTOR_USER | VARCHAR2(32) | Username, or `'anonymous'` for unauthenticated views/downloads, or `'MIGRASI'` for the backfill tool. |
| ACTOR_IP | VARCHAR2(45) | Client IP (IPv6-sized column). |
| KPI_YEAR / TARGET_NAME / PERIOD_INDEX / DOC_ID / DOC_NAME / DOC_SIZE | — | What the attempt concerned, when known (a denied login before a target is even chosen has these NULL). |
| MESSAGE | VARCHAR2(500 CHAR) | Free-text detail — exception text on `ERROR` rows, or (from the backfill tool) original `uploads.json` metadata that has no other column to live in. |
| USER_AGENT | VARCHAR2(300 CHAR) | Request `User-Agent` header. |

### `KPI_ACL_USER_T` — accounts

| Column | Type | Purpose |
|---|---|---|
| USERNAME | VARCHAR2(32) | PK. Badge number (6 digits) for 20 of 22 seeded accounts, else `'admin'`/`'presdir'`. |
| DISPLAY_NAME | VARCHAR2(120 CHAR) | Human name, nullable. |
| AUTH_MODE | VARCHAR2(8) | `LDAP` / `LOCAL` / `BOTH` (CHECK-constrained). |
| PASSWORD_HASH | VARCHAR2(200) | PBKDF2-HMAC-SHA256 in `serve.py`'s `iters$salt_hex$hash_hex` format (`_hash_password()`/`_verify_password_hash()`, `serve.py:85-98`). NULL allowed only when `AUTH_MODE='LDAP'` (`KPI_ACL_USER_CK_HASH`). |
| LEGACY_HASH | VARCHAR2(72) | Old bcrypt (`$2y$10$...`) value, archival only — no application code reads this column. |
| LDAP_UID | VARCHAR2(64) | The `cn` value to bind as, if it differs from `USERNAME` (currently always equal — badge number is the LDAP `cn`). |
| IS_ADMIN | VARCHAR2(1) | `Y`/`N`. `Y` bypasses per-target ACL checks entirely (`_kpi_authorize`). |
| ACTIVE | VARCHAR2(1) | `Y`/`N` — inactive accounts are denied `UNKNOWN_USER` (indistinguishable from truly unknown, deliberately — see §5). |
| UPLOAD_FOLDER | VARCHAR2(64) | Carried over from the legacy PHP `users.php` records; not read by any Oracle-era code path. |
| NOTES | VARCHAR2(300 CHAR) | Free text, e.g. the break-glass warning on `admin`. |
| CREATED_BY / CREATED_DATE / UPDATED_BY / UPDATED_DATE | — | Standard audit columns. |

### `KPI_ACL_TARGET_T` — grants (one row per username × year × target)

| Column | Type | Purpose |
|---|---|---|
| USERNAME | VARCHAR2(32) | PK part. FK to `KPI_ACL_USER_T`, `ON DELETE CASCADE`. |
| KPI_YEAR | NUMBER(4) | PK part. |
| TARGET_NAME | VARCHAR2(100 CHAR) | PK part. FK to `KPI_TARGET_T (KPI_YEAR, TARGET_NAME)`. |
| CAN_UPLOAD | VARCHAR2(1) | `Y`/`N`, default `Y`. |
| CAN_DELETE | VARCHAR2(1) | `Y`/`N`, default `Y` (seeded `Y` for every grant — "whoever can upload can also delete", the pre-existing business rule; the column exists so this can be tightened later without a schema change). |
| ACTIVE | VARCHAR2(1) | `Y`/`N` — the revoke mechanism (see `KPI-RUNBOOK.md`) sets this to `N` rather than deleting the row. |
| CREATED_BY / CREATED_DATE / UPDATED_BY / UPDATED_DATE | — | Standard audit columns. |

## 4. Deny-reason taxonomy

Pulled verbatim from `serve.py`'s `_kpi_authenticate` (`:1152-1199`) and
`_kpi_authorize`/`_kpi_upload`/`_kpi_delete` (`:1208-1347`). Client-facing
message comes from `_kpi_deny_message()` / `_KPI_DENY_MESSAGES`
(`:1139-1150`) — deliberately generic for most reasons, to avoid user
enumeration.

| DENY_REASON | Where raised | HTTP status | Client message |
|---|---|---|---|
| `EMPTY_CREDENTIALS` | `_kpi_authenticate` — username or password missing/blank | 403 | "Username atau password salah" (generic) |
| `BAD_USERNAME_FORMAT` | `_kpi_authenticate` — fails `^[A-Za-z0-9._-]{1,32}$` | 403 | generic |
| `UNKNOWN_USER` | `_kpi_authenticate` — no `KPI_ACL_USER_T` row, or `ACTIVE != 'Y'` | 403 | generic (indistinguishable from a real-but-wrong password, by design) |
| `BAD_PASSWORD` | `_kpi_authenticate` — LDAP `INVALID_CREDENTIALS`/`NO_SUCH_USER`, or local/`LOCAL_FALLBACK` hash mismatch | 403 | generic |
| `THROTTLED` | `_kpi_authenticate` — LDAP layer reports `THROTTLED` (≥10 failures/5 min for that username, from `kpi_ldap.py`) | 429 | "Terlalu banyak percobaan, coba lagi nanti" |
| `LDAP_MISCONFIGURED` | `_kpi_authenticate` — LDAP resultCode 2/34/53/50/8 | 503 | "Layanan autentikasi sedang bermasalah" |
| `LDAP_UNREACHABLE` | `_kpi_authenticate` — LDAP unreachable AND (`AUTH_MODE='LDAP'`, or `BOTH` with no usable local hash) | 503 | "Layanan autentikasi sedang tidak dapat dihubungi" |
| `LDAP_GROUP_DENIED` / `LDAP_DISABLED` / `LDAP_<other>` | `_kpi_authenticate` — any `LdapStatus` outside the explicit branches, via `f'LDAP_{r.status}'` | 403 | generic |
| `BAD_AUTH_MODE` | `_kpi_authenticate` — `KPI_ACL_USER_T.AUTH_MODE` is none of `LDAP`/`BOTH`/`LOCAL` (data corruption) | 503 | generic |
| `NO_ACL` | `_kpi_upload` / `_kpi_delete` — authenticated, but `_kpi_authorize` returns False for this `(target, verb)` | 403 | "Akun ini tidak punya akses untuk bagian tersebut." (specific — this is the flagship behavior the whole project exists to add) |
| `ORPHAN_FILE` | `tools/kpi_backfill.py` — a file under `_uploads/*.pdf` not referenced by any `uploads.json` entry | n/a (not an HTTP path; audit-only) | n/a |

Note the asymmetry: every *authentication* denial (`BAD_PASSWORD`,
`UNKNOWN_USER`, etc.) maps to the same generic client message, but the
*authorization* denial (`NO_ACL`) gets a specific, informative message —
because by that point identity is already proven, so telling the user
"you don't have access to this section" leaks no exploitable information,
while telling them "wrong password" vs. "unknown user" would.

## 5. Auth decision table

Exactly what `_kpi_authenticate` (`serve.py:1152-1199`) does, cross-tabulated
against `KPI_ACL_USER_T.AUTH_MODE` and the LDAP result from
`kpi_ldap.authenticate()`. "Local hash" means `AUTH_MODE='BOTH'` *and*
`PASSWORD_HASH` is non-NULL *and* it verifies against the supplied password.

| AUTH_MODE | LDAP result | Outcome | AUTH_METHOD | HTTP |
|---|---|---|---|---|
| `LDAP` or `BOTH` | `OK` | **Allow** | `LDAP` | 200 |
| `LDAP` or `BOTH` | `INVALID_CREDENTIALS` / `NO_SUCH_USER` | **Deny**, no local fallback (deliberate — a stale local hash must never shadow a rotated directory password) | `LDAP` | 403 |
| `LDAP` or `BOTH` | `THROTTLED` | **Deny** | `LDAP` | 429 |
| `LDAP` or `BOTH` | `MISCONFIGURED` | **Deny** | `LDAP` | 503 |
| `LDAP` (only) | `UNREACHABLE` | **Deny** — no fallback possible (no local hash to fall back to) | `LDAP` | 503 |
| `BOTH`, local hash present & matches | `UNREACHABLE` | **Allow** (break-glass) | `LOCAL_FALLBACK` | 200 |
| `BOTH`, local hash present & mismatches | `UNREACHABLE` | **Deny** | `LOCAL_FALLBACK` | 403 |
| `BOTH`, no local hash | `UNREACHABLE` | **Deny** | `LDAP` | 503 |
| `LDAP` or `BOTH` | anything else (`GROUP_DENIED`/`DISABLED`/unknown) | **Deny** | `LDAP` | 403 |
| `LOCAL` | (LDAP not consulted) — hash present & matches | **Allow** | `LOCAL` | 200 |
| `LOCAL` | (LDAP not consulted) — hash absent or mismatches | **Deny** | `LOCAL` | 403 |
| anything else (corrupt data) | — | **Deny** | — | 503 |

Preconditions checked *before* this table applies (in order): empty
username/password → `EMPTY_CREDENTIALS`/403; username fails the allowlist
regex → `BAD_USERNAME_FORMAT`/403; no active `KPI_ACL_USER_T` row →
`UNKNOWN_USER`/403. All three short-circuit before any LDAP socket is
opened or ACL row read.

503-vs-403 is deliberate throughout: an LDAP *outage* must never look like
a *wrong password* to the caller, or PICs will burn the outage window
retyping a password that was never wrong.

## 6. Design rationale

**Child-table ACL, not a CSV/delimited column.** `'DEPUTY DIR,
SUSTAINABILITY'` contains a literal comma and 20 of the 44 target names
contain `&`. Any substring or CSV-split match performed inside an
*authorization* check is a privilege-escalation bug waiting to happen —
exactly the trap the original PHP app avoided with `in_array(..., true)`
(exact match) in `upload_process.php:30-48`. `KPI_ACL_TARGET_T` makes the
check a plain indexed row lookup (`kpi_db.acl_can`, bind-variable exact
match on `TARGET_NAME`) instead, so there is no parsing step in the
authorization path at all — nothing to get subtly wrong.

**Soft delete, not hard delete.** `KPI_DOC_T.STATUS='D'` plus
`KPI_DOC_HISTORY_T` (written *before* every UPDATE/DELETE, blob included)
gives every slot one linear, append-only history for its entire life,
addressing the exact gap the legacy app had (a hard `unlink()` with
nothing recorded). It also means `DOC_ID` is stable forever per slot — a
re-upload after a delete is a plain `UPDATE ... SET STATUS='A'` back onto
the same row (`kpi_db.upsert_doc`), not a fresh insert, so links/audit
history referencing that `DOC_ID` never dangle.

**The bcrypt-can't-convert decision, and its resolution.** Every legacy
account's password is bcrypt (`$2y$10$...`); `serve.py`'s existing
`_hash_password()` is PBKDF2-HMAC-SHA256 — a different KDF entirely, and
hashing is one-way by design. There is no code path that derives one from
the other, and asking 22 people for their plaintext passwords was never on
the table. Resolution (`sql/05_kpi_seed_acl.sql`'s header comment), which
turns out to be a *better* security outcome than a successful conversion
would have been: the 20 badge-number accounts move to `AUTH_MODE='LDAP'`
with `PASSWORD_HASH` NULL — their badge number already *is* their LDAP
`cn`, so the old shared static per-account passwords disappear entirely,
replaced by whatever the directory enforces (rotation, complexity, etc.).
`admin` and `presdir` (not badge numbers) get freshly *chosen* passwords
hashed by the app's own PBKDF2 function. Every old bcrypt value is kept
verbatim in `LEGACY_HASH` for archival purposes only — no application code
ever reads that column.

**View stays anonymous; deletion is gated.** Every KPI PDF is already
world-readable on the intranet today via plain static GET, with zero
authentication — most likely never a conscious decision, but a real,
long-standing fact of the deployed system. Gating `GET
/api/kpi/file` behind a session would be a *new* restriction that breaks
every bookmark and link already in circulation, for a problem the ACL work
doesn't actually need to solve: the real vulnerability was that anyone
holding the one shared password could *overwrite* any section, not that
anyone could *view* a PDF. That's closed by `_kpi_authorize`, not by
gating reads. `_kpi_file` therefore stays anonymous by default, with
`KPI_REQUIRE_VIEW_AUTH=1` shipped as an escape hatch (`serve.py:670,
1391-1392`) in case policy changes later — no code change needed, just the
flag. Downloads (`dl=1`) are always logged to `KPI_AUDIT_LOG_T`; inline
previews are logged only when `KPI_LOG_VIEWS=1`, because every modal open
fires a fresh request and would otherwise flood the audit table.
