# KPI Oracle backend — SQL scripts

Delivers the schema for LDAP auth + Oracle BLOB storage + audit trail on the
KPI 2025 document portal. **These scripts have never been run against a
database.** No connection was made or attempted while writing them — the
target instance (`10.10.1.187:1521/XE`, user `BADAK_UTIL`) is not reachable
from where this was authored. Review every script before running any of
them, and run 01-06 on a scratch schema first (see Verification, below).

## Prerequisites

- An Oracle account with `CREATE TABLE` and `CREATE SEQUENCE` privileges and
  quota on its default tablespace. Whether `BADAK_UTIL` actually has this is
  **blocking question 2** below — it is used read-only elsewhere today and
  may turn out to be a reporting account with no DDL rights.
- A SQL client that runs multi-statement scripts against Oracle: SQL\*Plus,
  SQLcl, or an equivalent (Toad, SQL Developer's script runner, etc.). Files
  `99_kpi_drop_all.sql` and any script containing `CREATE SEQUENCE`/DDL use
  anonymous PL/SQL blocks terminated with a bare `/` — a tool that only
  executes single statements (a plain JDBC one-statement-at-a-time runner,
  for instance) will not work unround-trip for that file.
- No prior KPI_* objects in the target schema, or run `99_kpi_drop_all.sql`
  first (it is idempotent — see its own header).

## Execution order

```
01_kpi_sequences.sql             SEQ_KPI_DOC, SEQ_KPI_DOC_HISTORY, SEQ_KPI_AUDIT_LOG
02_kpi_tables.sql                the 7 KPI_* tables, no constraints yet
03_kpi_constraints_indexes.sql   PKs, CHECKs, the UNIQUE slot constraint, FKs, indexes
04_kpi_seed_target.sql           44 KPI_TARGET_T rows for KPI_YEAR=2025
05_kpi_seed_acl.sql              22 KPI_ACL_USER_T rows + 95 KPI_ACL_TARGET_T grants
06_kpi_grants.sql                OPTIONAL — only if the app uses a separate DB user
99_kpi_drop_all.sql              full rollback, run any time, safe to re-run
```

Run 01 → 02 → 03 → 04 → 05 in that order and stop — do not skip 03 before 04
(04/05 both insert into tables that 03 puts FKs on; running 04/05 first
still works since Oracle checks FKs at insert time not at some later point,
but if 03 is skipped entirely you get a schema with no PKs and no
`KPI_DOC_UK_SLOT` unique constraint, which defeats the entire "one row per
slot" design). 06 is optional and can run any time after 03. 99 is a full
teardown, not part of the forward path.

## SecureFile / Advanced Compression licensing caveat

`KPI_DOC_T.DOC_FILE` and `KPI_DOC_HISTORY_T.DOC_FILE` are `BLOB` columns.
Oracle offers two ways to store LOB data:

- **BASICFILE** — the implicit default when no `LOB ... STORE AS` clause is
  given at all. No license beyond base Oracle. Works on every XE edition.
  **This is what `02_kpi_tables.sql` uses today, unmodified.**
- **SECUREFILE**, with `COMPRESS` / `DEDUPLICATE` — meaningfully better for
  a table that will accumulate re-uploaded near-duplicate PDFs, but
  `COMPRESS` and `DEDUPLICATE` are **Advanced Compression** licensed
  features. A bare Oracle XE install almost certainly does **not** have
  Advanced Compression, and enabling the clause without the license is a
  compliance problem, not just a performance one.

`02_kpi_tables.sql` documents the SECUREFILE variant as a commented-out
block directly under `KPI_DOC_T`'s definition, with the exact
`LOB (DOC_FILE) STORE AS SECUREFILE (COMPRESS MEDIUM DEDUPLICATE CACHE
READS)` clause to swap in. **Do not uncomment it** until blocking question 1
below is answered and confirms Advanced Compression is licensed on the
target instance — check with:

```sql
SELECT * FROM v$option WHERE parameter = 'Advanced Compression';
```

If you switch, you cannot `ALTER TABLE ... MOVE LOB` a BASICFILE column to
SECUREFILE in one step on an older Oracle release — the safe path is drop
(`99_kpi_drop_all.sql`) and recreate with the SECUREFILE clause before any
real data has landed. Do this decision *before* phase 7 (the PDF backfill)
in the parent plan, not after.

## `SET DEFINE OFF`

Every script that contains string literals with a literal `&` — which is
most of them, since 20 of the 44 KPI target names and many seed values
contain `&` — opens with `SET DEFINE OFF`. Without it, SQL\*Plus/SQLcl treat
`&` as a substitution-variable prefix and will stop mid-script to prompt for
a value, silently corrupting or hanging the load. `04_kpi_seed_target.sql`
and `05_kpi_seed_acl.sql` both have it as their first executable line —
verified present before every `INSERT` containing an ampersand in this
delivery. If you ever add more seed data by hand, keep it that way.

## Blocking questions

The parent plan (`/home/predator/.claude/plans/fancy-hopping-hippo.md`,
section "Blocking questions") lists five items that must be resolved before
running 01-06 against the real target instance. Treat this as a checklist —
do not run against production with any box unchecked:

- [ ] **1. Oracle version behind SID `XE`.** Run `SELECT banner FROM
      v$version;` once connected. Confirms (a) whether the SecureFile
      variant above is even worth revisiting on licensing grounds vs. simply
      being unavailable by version, and (b) that `CREATE SEQUENCE` (not
      `GENERATED ... AS IDENTITY`, which needs 12c+) was the right call —
      it was chosen defensively in `01_kpi_sequences.sql` precisely because
      this was unconfirmed.
- [ ] **2. Does `BADAK_UTIL` have `CREATE TABLE` / `CREATE SEQUENCE` rights
      and quota?** It is used purely read-only elsewhere today and may be a
      reporting account with no DDL privileges or a 0 MB quota on its
      default tablespace. If not, either grant the rights, raise the quota,
      or point these scripts at a different schema.
- [ ] **3. Total size of the 141 existing PDFs on prod** (`du -sh` the
      `<dept>/` directories under the KPI web root). If the total is north
      of roughly 1 GB, have the "store a path + hash instead of a BLOB"
      conversation **before** running 01-06, not after the backfill —
      changing DOC_FILE from BLOB to a path column is a schema change, and
      is much cheaper before any row exists in KPI_DOC_T.
- [ ] **4. Do the 20 badge-number accounts seeded in `05_kpi_seed_acl.sql`
      actually exist under `o=users` / `o=jkt` in the LDAP directory?** The
      legacy `users.php` files this seed was extracted from came from a
      different application than the one that will bind against LDAP. One
      real bind against `rldapbtg.badaklng.com` settles it. If the accounts
      do not exist, every one of those 20 rows needs `AUTH_MODE` changed
      from `'LDAP'` to `'LOCAL'` (or `'BOTH'`) and 20 new local passwords
      chosen — a materially different, larger project than what 05 assumes.
- [ ] **5. Replace the dev passwords for `admin` and `presdir`.** Neither
      account's old bcrypt hash can be converted (see the header comment in
      `05_kpi_seed_acl.sql` for why). Both rows in `KPI_ACL_USER_T` are
      currently seeded with the PBKDF2 hash of `admin123` (generated by
      `_hash_password()`, `serve.py:85`, PBKDF2-HMAC 200k iterations) so the
      schema has working LOCAL credentials **for local development only** —
      `admin`/`admin123` and `presdir`/`admin123`. Someone with the authority
      to do so must choose a strong password for each account before go-live,
      run it through `_hash_password()`, and
      `UPDATE KPI_ACL_USER_T SET PASSWORD_HASH = '<hash>', UPDATED_BY =
      '<you>', UPDATED_DATE = SYSDATE WHERE USERNAME = 'admin'` (and again
      for `presdir`). Until this is done, both accounts authenticate locally
      with the weak dev password above — `admin` also works over LDAP if it
      ever resolves to a real directory entry (unlikely, since `admin` is not
      a badge number), but the seeded `admin123` is the working break-glass
      path, which is acceptable only for a scratch/dev schema.

## Verification

Before touching production, run 01-06 (skip 06 unless a separate app DB
user applies) against a scratch schema and confirm:

- Duplicate slot insert → `ORA-00001` (tests `KPI_DOC_UK_SLOT`).
- `PERIOD_INDEX = 6` → check constraint violation.
- `AUTH_MODE = 'LOCAL'` with `PASSWORD_HASH IS NULL` → violation;
  `AUTH_MODE = 'LDAP'` with `PASSWORD_HASH IS NULL` → succeeds. This pair
  directly exercises `KPI_ACL_USER_CK_HASH`, the optional-hash decision the
  whole dual-auth design depends on.
- `99_kpi_drop_all.sql` runs clean, then 01-05 re-run clean — proves the
  rollback path actually works before anyone depends on it against prod.

## See also

- Parent plan: `/home/predator/.claude/plans/fancy-hopping-hippo.md`
  (this delivery covers section A only — SQL scripts. Sections B-G, the
  Python data-access layer, LDAP module, `serve.py` changes, frontend, and
  backfill tool, are separate work not included here.)
- `carsis/database-scripts/original-DDL-extract.sql` — the org's existing
  DDL conventions these scripts follow (`SEQ_*` sequences, `DOC_FILE BLOB /
  CONTENT_TYPE / DOC_SIZE / DOC_NAME`, history tables mirroring the main
  table plus `UPDATED_BY`/`UPDATED_DATE`).
