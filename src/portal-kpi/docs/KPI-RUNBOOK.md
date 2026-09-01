# KPI 2025 — Operations Runbook

Operational reference for the LDAP + Oracle BLOB + audit-trail feature on
`/kpi/2025`. Design rationale lives in `KPI-ORACLE-AUDIT.md`; SQL script
order and prerequisites live in `sql/00_README.md` (not duplicated here —
follow that file for anything schema-related).

## 1. Environment variables

Every `KPI_*`/`BI_*` variable read by `kpi_db.py`, `kpi_ldap.py`, and
`serve.py`'s KPI section, with the exact default each falls back to when
unset.

### `kpi_db.py` (Oracle connection, pool, upload semaphore)

| Variable | Default | Notes |
|---|---|---|
| `KPI_DB_HOST` | `$BI_DB_HOST`, else `10.10.1.187` | Falls back to the existing Business Indicator DB var so ops doesn't have to duplicate host/port/SID config if KPI shares the same DB. |
| `KPI_DB_PORT` | `$BI_DB_PORT`, else `1521` | |
| `KPI_DB_SID` | `$BI_DB_SID`, else `XE` | |
| `KPI_DB_USER` | `BADAK_UTIL` | |
| `KPI_DB_PASS` | **none** | Deliberately no default. First call that needs a connection raises `RuntimeError` with an explicit message if unset — fails loud at first use, not at import. |
| `KPI_ORACLE_IC_LIB` | `$BI_ORACLE_IC_LIB`, else `/home/it-project/oracle/instantclient_23_8` | Oracle Instant Client dir. |
| `KPI_DB_POOL_MIN` | `1` | `oracledb.create_pool()` min connections. |
| `KPI_DB_POOL_MAX` | `4` | `oracledb.create_pool()` max connections. |
| `KPI_MAX_CONCURRENT_UPLOAD` | `4` | `BoundedSemaphore` size guarding `upsert_doc` — a RAM guard (bounds how many ~30 MB request bodies can be in flight at once), not a correctness mechanism (that's `SELECT ... FOR UPDATE`). |
| `KPI_UPLOAD_SEM_TIMEOUT` | `30` (seconds) | How long `upsert_doc` waits for a semaphore slot before raising `KpiBusyError` (→ HTTP 503 in `serve.py`). |

### `kpi_ldap.py` (LDAP simple-bind client)

| Variable | Default | Notes |
|---|---|---|
| `KPI_LDAP_ENABLED` | `1` | Set to `0` to kill-switch LDAP entirely — `authenticate()` returns `DISABLED` without opening a socket. |
| `KPI_LDAP_SERVERS` | `ldap://rldapbtg.badaklng.com:389\|o=users;ldap://rldapbtg.badaklng.com:389\|o=jkt` | `;`-separated `url\|base` pairs, tried in order. |
| `KPI_LDAP_BIND_DN_TPL` | `cn={uid},{base}` | DN template; `{uid}` is already RFC 4514-escaped before substitution. |
| `KPI_LDAP_CONNECT_TIMEOUT` | `1.0` (seconds) | TCP connect timeout per server. |
| `KPI_LDAP_READ_TIMEOUT` | `5.0` (seconds) | Read timeout waiting for the `BindResponse`. |

### `serve.py` — KPI section (`:661-680`)

| Variable | Default | Notes |
|---|---|---|
| `KPI_ROOT` | `/home/it-project/kpi-portal/kpi/2025` | Still used by `translate_path` (static mirror) and as the backfill's default root. |
| `KPI_MAX_PDF_BYTES` | `31457280` (30 MB) | Upload size cap, checked before the body is fully read. |
| `KPI_YEAR` | `2025` | Which year's slots this deployment serves. |
| `KPI_REQUIRE_VIEW_AUTH` | `0` | `1` requires a session for `GET /api/kpi/file` (see rationale in `KPI-ORACLE-AUDIT.md` §6 — off by default, matches today's anonymous exposure). |
| `KPI_LOG_VIEWS` | `0` | `1` logs inline `VIEW` actions too (downloads are always logged regardless of this flag). |
| `KPI_DOCS_CACHE_TTL` | `30` (seconds) | In-process cache TTL for `GET /api/kpi/docs`. |

### Not KPI-specific but relevant if sharing the same Oracle instance

| Variable | Default | Notes |
|---|---|---|
| `BI_DB_HOST` / `BI_DB_PORT` / `BI_DB_SID` / `BI_DB_USER` | `10.10.1.187` / `1521` / `XE` / `BADAK_UTIL` | Business Indicator (read-only) connection — `KPI_DB_*` falls back to these if unset, see above. |
| `BI_DB_PASS` | **none** | Same "no default, fail loud" pattern as `KPI_DB_PASS`. |
| `BI_ORACLE_IC_LIB` | `/home/it-project/oracle/instantclient_23_8` | Instant Client dir shared with `KPI_ORACLE_IC_LIB`'s fallback. |

## 2. Running the SQL scripts

Full prerequisites, execution order, the SecureFile/Advanced Compression
licensing caveat, `SET DEFINE OFF` requirement, and the five blocking
questions are all in **`sql/00_README.md`** — follow that file directly
rather than a copy here (so the two can't drift apart). Short version:
`01 → 02 → 03 → 04 → 05` in order, `06` optional (separate app DB user
only), `99` is full rollback and safe to re-run any time.

## 3. Generate a PBKDF2 password hash (LOCAL/BOTH accounts)

Uses `serve.py`'s actual hash function, `_hash_password()` (`serve.py:85-88`).
Importing `serve.py` does **not** start the HTTP server (that only happens
under `if __name__ == '__main__':`), so this is safe to run directly on
the production host, from the directory containing `serve.py`:

```bash
cd /home/it-project/portal-hybrid-v3   # or wherever serve.py is deployed
python3 -c "from serve import _hash_password; print(_hash_password('PasswordBaruAnda'))"
```

This prints a string in the `iters$salt_hex$hash_hex` format
`KPI_ACL_USER_T.PASSWORD_HASH` expects (200,000 PBKDF2-HMAC-SHA256
iterations). Apply it with:

```sql
UPDATE KPI_ACL_USER_T
SET PASSWORD_HASH = '<paste the printed string>',
    UPDATED_BY = '<your username>',
    UPDATED_DATE = SYSDATE
WHERE USERNAME = 'admin';   -- or 'presdir', or any AUTH_MODE IN ('LOCAL','BOTH') account
COMMIT;
```

This is exactly the step `sql/00_README.md`'s blocking question 5 requires
before `admin`/`presdir` can log in with a **production** password. The seed
script currently ships the PBKDF2 hash of `admin123` for both accounts (local
dev only), so they already authenticate locally — replace that weak password
before go-live.

## 4. Add a new ACL grant

One row per `(username, year, target_name)`. `TARGET_NAME` must already
exist in `KPI_TARGET_T` for that year (FK `KPI_ACL_TGT_FK_TARGET`) and
`USERNAME` must already exist in `KPI_ACL_USER_T` (FK
`KPI_ACL_TGT_FK_USER`) — create the account first if it's new.

```sql
INSERT INTO KPI_ACL_TARGET_T
  (USERNAME, KPI_YEAR, TARGET_NAME, CAN_UPLOAD, CAN_DELETE, ACTIVE, CREATED_BY)
VALUES
  ('132083', 2025, 'IT Section', 'Y', 'Y', 'Y', '<your username>');
COMMIT;
```

If a grant for that exact `(username, year, target_name)` already exists
(PK collision), this fails with `ORA-00001` — that's a sign to `UPDATE`
the existing row instead (e.g. to reactivate one that was revoked; see
below).

## 5. Revoke an ACL grant

Never `DELETE` — flip `ACTIVE` to `'N'` instead, so the grant's history
stays queryable and re-granting later is a one-column `UPDATE`:

```sql
UPDATE KPI_ACL_TARGET_T
SET ACTIVE = 'N', UPDATED_BY = '<your username>', UPDATED_DATE = SYSDATE
WHERE USERNAME = '132083' AND KPI_YEAR = 2025 AND TARGET_NAME = 'IT Section';
COMMIT;
```

`kpi_db.acl_can()` filters on `ACTIVE = 'Y'`, so this takes effect
immediately on the next check — no cache to bust, no restart needed.

## 6. Restore a deleted document from history

Deletion is soft: `KPI_DOC_T.STATUS` becomes `'D'` and `DOC_FILE` is
nulled, but the row (and its `DOC_ID`) is never removed — one `DOC_ID`
lives for the whole life of a slot by design (see `KPI-ORACLE-AUDIT.md`
§6). The full pre-delete state, blob included, is in
`KPI_DOC_HISTORY_T` as the most recent `HIST_ACTION='D'` row for that
`DOC_ID`. Restoring is therefore an `UPDATE` back onto the existing
`KPI_DOC_T` row, **not** a fresh `INSERT` (a fresh `INSERT` would collide
with the still-existing `DOC_ID` primary key):

```sql
-- 1. Find the doc + the most recent delete-history row for it.
SELECT DOC_ID, TARGET_NAME, PERIOD_INDEX, STATUS
FROM KPI_DOC_T
WHERE DOC_ID = :doc_id;                          -- STATUS should be 'D'

SELECT HIST_ID, UPDATED_BY, UPDATED_DATE
FROM KPI_DOC_HISTORY_T
WHERE DOC_ID = :doc_id AND HIST_ACTION = 'D'
ORDER BY UPDATED_DATE DESC
FETCH FIRST 1 ROWS ONLY;                         -- note the HIST_ID

-- 2. Copy that history row's content back onto the live KPI_DOC_T row and
--    flip it back to active.
UPDATE KPI_DOC_T d
SET (DOC_NAME, CONTENT_TYPE, DOC_SIZE, DOC_SHA256, DOC_FILE, SOURCE_PATH,
     STATUS, UPDATED_BY, UPDATED_DATE) =
    (SELECT DOC_NAME, CONTENT_TYPE, DOC_SIZE, DOC_SHA256, DOC_FILE, SOURCE_PATH,
            'A', '<your username>', SYSDATE
     FROM KPI_DOC_HISTORY_T
     WHERE HIST_ID = :hist_id)
WHERE d.DOC_ID = :doc_id;

-- 3. Record the restore itself in the audit log (kpi_db.py has no
--    "restore" function — this is a manual DBA action, so log it
--    manually for the same reason every other write is logged).
INSERT INTO KPI_AUDIT_LOG_T
  (LOG_ID, LOG_DATE, ACTION, RESULT, ACTOR_USER, KPI_YEAR, TARGET_NAME,
   PERIOD_INDEX, DOC_ID, MESSAGE)
VALUES
  (SEQ_KPI_AUDIT_LOG.NEXTVAL, SYSTIMESTAMP, 'RESTORE', 'OK', '<your username>',
   2025, :target_name, :period_index, :doc_id,
   'Restored manually from KPI_DOC_HISTORY_T.HIST_ID=' || :hist_id);

COMMIT;
```

Note this restore updates `UPDATED_DATE` to *now*, not the original
timestamp — same limitation as the backfill tool (Oracle's `SYSDATE`/
`SYSTIMESTAMP` are the only supported values, there's no "insert as of the
past" path in this schema).

## 7. Reading the audit log

```sql
-- Everything a given user has attempted, newest first (uses KPI_AUDIT_IX_ACTOR).
SELECT LOG_DATE, ACTION, RESULT, DENY_REASON, AUTH_METHOD, TARGET_NAME,
       PERIOD_INDEX, DOC_ID, DOC_NAME, MESSAGE
FROM KPI_AUDIT_LOG_T
WHERE ACTOR_USER = '132083'
ORDER BY LOG_DATE DESC
FETCH FIRST 50 ROWS ONLY;

-- Everything that happened to a given target/slot (uses KPI_AUDIT_IX_SLOT).
SELECT LOG_DATE, ACTION, RESULT, DENY_REASON, ACTOR_USER, DOC_ID, DOC_NAME
FROM KPI_AUDIT_LOG_T
WHERE KPI_YEAR = 2025 AND TARGET_NAME = 'IT Section' AND PERIOD_INDEX = 2
ORDER BY LOG_DATE DESC;

-- Just denials, most recent first (uses the partial index KPI_AUDIT_IX_DENIED).
SELECT LOG_DATE, ACTION, DENY_REASON, ACTOR_USER, ACTOR_IP, TARGET_NAME
FROM KPI_AUDIT_LOG_T
WHERE RESULT = 'DENIED'
ORDER BY LOG_DATE DESC
FETCH FIRST 100 ROWS ONLY;
```

The admin-only HTTP equivalent is `GET /api/kpi/audit?user=...&target=...
&result=...&from=YYYY-MM-DD&to=YYYY-MM-DD&limit=N` (`serve.py`'s
`_kpi_audit`, requires an admin session), backed by `kpi_db.list_audit()`
which hard-caps `limit` at 500 (`kpi_db.AUDIT_LIST_MAX`) regardless of what's
requested.

## 8. `GET /api/kpi/health` fields

```json
{"db": {"ok": true, "msg": "OK"},
 "ldap": {"ok": true, "msg": "TCP connect ke rldapbtg.badaklng.com:389 berhasil"},
 "docs": 141}
```

| Field | Meaning |
|---|---|
| `db.ok` / `db.msg` | `kpi_db.healthcheck()` — `SELECT 1 FROM DUAL` through the pool. `ok=false` covers: `KPI_DB_PASS` unset, Oracle unreachable, pool exhausted, `oracledb` not installed — `msg` has the actual exception text. |
| `ldap.ok` / `ldap.msg` | `kpi_ldap.probe()` — plain TCP connect-and-close to the *first* configured server (deliberately not a bind, see rationale in `kpi_ldap.py`'s `probe()` docstring). `ok=false` means that host:port is not reachable from the portal host right now. |
| `docs` | `len(kpi_db.list_docs(KPI_YEAR))` — count of currently active (`STATUS='A'`) documents. Falls back to `0` (with a logged error) rather than failing the whole health response if this one sub-check throws. |

This is the first thing to check during an incident: `db.ok=false` means
"nobody can upload/delete/browse-with-history right now, but static pages
still render"; `ldap.ok=false` means "logins are running on the
break-glass local-fallback path for `BOTH` accounts, and are fully locked
out for `LDAP`-only accounts" (see the auth decision table in
`KPI-ORACLE-AUDIT.md` §5).

## 9. Offline `ldap3` vendoring fallback

**Not currently wired in.** `kpi_ldap.py` as shipped has **zero
third-party dependencies** — it hand-rolls the minimal BER/DER needed for
LDAPv3 simple-bind directly on `socket`, specifically because
`LDAPUserGroupEnable=No` on the directory side means no LDAP *search*
operation is ever needed, only bind. There is no `KPI_LDAP_GROUP_ENABLE`
flag or `KPI_LDAP_BACKEND` switch implemented in the current code — this
section documents the procedure the original plan reserved for *if and
when* group-based authorization is added later (i.e. this is prospective,
not something to look for in the code today).

If that day comes, implementing LDAP `SEARCH` (`SearchRequest`/
`SearchResultEntry`/`SearchResultDone` BER encoding/decoding) by hand is
real, non-trivial work. The planned escape hatch is to vendor `ldap3`
(pure Python, no C extension — unlike `python-ldap`, which needs
compilation and is rejected for that reason) instead of hand-rolling
SEARCH:

1. On a machine **with** internet access: `pip download --no-deps ldap3`
   (and its pure-Python dependency, `pyasn1`, also with `--no-deps`).
2. Unzip/extract both into `vendor/` inside this project (create the
   directory if it doesn't exist).
3. Copy `vendor/` to the production host over the same channel used for
   code deploys (the host itself has no outbound internet access — that's
   the reason for this whole procedure).
4. Add `sys.path.insert(0, str(Path(__file__).resolve().parent /
   'vendor'))` before `import ldap3` in whichever module ends up doing the
   SEARCH.
5. Select the vendored backend via a new env var at that time (the plan's
   working name was `KPI_LDAP_BACKEND=ldap3`) so the hand-rolled bind-only
   path remains the default and this stays purely additive.

`escape_filter_chars()` (RFC 4515 filter escaping) already exists in
`kpi_ldap.py` as a ready-to-use hook for this — it's unused today because
there is no SEARCH operation to escape a filter for, but it means the
escaping half of this future work is already done.

## 10. Rollback procedure

Two independent layers — use one or both depending on what needs undoing:

**Code rollback** (revert `serve.py`/`index.html`/`kpi-upload.js` to their
state immediately before this work):

```bash
# portal-hybrid-v3
cp serve.py.bak-20260813090753-prekpidb serve.py

# portal-kpi
cp kpi/2025/index.html.bak-20260813090753-prekpidb kpi/2025/index.html
cp kpi/2025/kpi-upload.js.bak-20260813090753-prekpidb kpi/2025/kpi-upload.js
```

Restart `serve.py` after restoring it. The new-but-unreferenced files
(`kpi_db.py`, `kpi_ldap.py`, `kpi-portal.js`, `kpi-preview.js`,
`kpi-preview.css`, `sql/`, `tools/`, `docs/`) can be left in place —
nothing in the restored `serve.py`/`index.html` imports or links to them,
so they're inert, not just harmless.

**Database rollback** (drop every `KPI_*` object):

```sql
@sql/99_kpi_drop_all.sql
```

Idempotent and safe to run against a fresh, partial, or fully-built
schema (each statement is wrapped in its own exception handler that
swallows "object does not exist" and re-raises anything else — see the
script's own header comment). This does **not** touch any PDF on disk —
the backfill tool and every write path in `kpi_db.py` never delete or
modify files, only database rows, so a DB rollback followed by re-running
`01`-`05` and the backfill is fully repeatable.

Doing both together returns the system to exactly its pre-project state:
static files, one shared password, `uploads.json`, no database
involvement at all.
