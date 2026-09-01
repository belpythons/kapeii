-- ── KPI Oracle backend: tables ─────────────────────────────────────────────
-- Purpose:       The seven KPI_* tables — taxonomy, current documents, document
--                history (with blob), append-only audit log, ACL accounts,
--                ACL grants, position-based view ACL. No PKs/FKs/indexes here —
--                see 03_kpi_constraints_indexes.sql, run immediately after this.
-- Prerequisites: 01_kpi_sequences.sql. BADAK_UTIL (or owning schema) needs
--                CREATE TABLE rights and quota on its default tablespace —
--                blocking question 2 in 00_README.md.
-- Rollback:      99_kpi_drop_all.sql (DROP TABLE ... CASCADE CONSTRAINTS,
--                guarded against ORA-00942 if a table never got created).
--
-- No TABLESPACE clause anywhere — unknown environment, let the schema's
-- default tablespace decide. Column widths use CHAR semantics (VARCHAR2(n
-- CHAR)) on the free-text columns that seed data may contain multibyte
-- characters in, matching carsis convention.
-- ───────────────────────────────────────────────────────────────────────────

-- ── KPI_TARGET_T — org taxonomy (44 rows for KPI_YEAR=2025; see 04) ───────
-- ROW_LEVEL MAIN/SUB/SECTION mirrors index.html's is-main/is-sub/is-section
-- CSS classes. PARENT_TARGET is NULL for MAIN rows. DIVISION is always the
-- enclosing top-level MAIN row's name, including for the MAIN row itself.
CREATE TABLE KPI_TARGET_T (
  KPI_YEAR        NUMBER(4)             NOT NULL,
  TARGET_NAME     VARCHAR2(100 CHAR)    NOT NULL,
  ROW_LEVEL       VARCHAR2(10)          NOT NULL,
  PARENT_TARGET   VARCHAR2(100 CHAR),
  DIVISION        VARCHAR2(100 CHAR),
  DISPLAY_ORDER   NUMBER(4)             NOT NULL,
  ACTIVE          VARCHAR2(1) DEFAULT 'Y' NOT NULL,
  CREATED_BY      VARCHAR2(32)          NOT NULL,
  CREATED_DATE    DATE DEFAULT SYSDATE  NOT NULL,
  UPDATED_BY      VARCHAR2(32),
  UPDATED_DATE    DATE
);

-- ── KPI_DOC_T — current document per slot, one row ────────────────────────
-- UNIQUE (KPI_YEAR, TARGET_NAME, PERIOD_INDEX) enforced in 03 — this is the
-- "one row per slot" invariant the whole design leans on. STATUS='D' is a
-- soft delete: the row and DOC_ID survive, DOC_FILE is nulled by the
-- application on delete, and history holds the last real blob.
--
-- Storage split (Stage 8, 2026-08): the actual PDF bytes live in the platform
-- APP_FILE table and KPI_DOC_T holds a reference via APP_FILE_ID.
-- DOC_FILE remains ONLY as a rollback/compat column during migration; after
-- sql/07_kpi_migrate_appfile.sql runs it is not written by the application
-- (upserts leave it NULL) and is deprecated. Read paths serve the blob from
-- APP_FILE with a DOC_FILE fallback until the migration completes.
--
-- LOB storage for DOC_FILE — pick ONE of the two clauses below the column
-- list, see 00_README.md for the licensing caveat this encodes:
--   - BASICFILE (active by default): no LOB clause at all is required —
--     BASICFILE is Oracle's implicit default and needs no license beyond
--     base Oracle. Works on every XE edition.
--   - SECUREFILE COMPRESS/DEDUPLICATE (commented out): Advanced
--     Compression-licensed features, almost certainly NOT present on a
--     bare XE install. Only uncomment after confirming licensing —
--     blocking question 1 in 00_README.md.
CREATE TABLE KPI_DOC_T (
  DOC_ID          NUMBER(12)            NOT NULL,
  KPI_YEAR        NUMBER(4)             NOT NULL,
  TARGET_NAME     VARCHAR2(100 CHAR)    NOT NULL,
  PERIOD_INDEX    NUMBER(2)             NOT NULL,
  PERIOD_LABEL    VARCHAR2(60 CHAR),
  DOC_NAME        VARCHAR2(255 CHAR)    NOT NULL,
  CONTENT_TYPE    VARCHAR2(128) DEFAULT 'application/pdf' NOT NULL,
  DOC_SIZE        NUMBER                NOT NULL,
  DOC_SHA256      VARCHAR2(64),
  APP_FILE_ID     VARCHAR2(36),       -- platform APP_FILE.FILE_ID (Stage 8; UUID)
  DOC_FILE        BLOB,               -- DEPRECATED post-migration (see header)
  SOURCE_PATH     VARCHAR2(500 CHAR),
  STATUS          VARCHAR2(1) DEFAULT 'A' NOT NULL,
  CREATED_BY      VARCHAR2(32)          NOT NULL,
  CREATED_DATE    DATE DEFAULT SYSDATE  NOT NULL,
  UPDATED_BY      VARCHAR2(32),
  UPDATED_DATE    DATE
)
-- BASICFILE default: no LOB clause needed — this parenthesised block is
-- intentionally empty of a LOB clause. Leave as-is unless licensing is
-- confirmed (see comment above).
;

-- To switch KPI_DOC_T.DOC_FILE to SECUREFILE with compression/dedup, drop
-- the table (99_kpi_drop_all.sql) and recreate with this clause appended
-- instead of the plain trailing semicolon above:
--
--   CREATE TABLE KPI_DOC_T ( ... same columns ... )
--   LOB (DOC_FILE) STORE AS SECUREFILE (
--     COMPRESS MEDIUM
--     DEDUPLICATE
--     CACHE READS
--   );

-- ── KPI_DOC_HISTORY_T — append-only, previous row INCLUDING previous blob ─
-- Written before every UPDATE/DELETE against KPI_DOC_T (see kpi_db.py's
-- upsert_doc/soft_delete_doc transaction shape in the plan). HIST_ACTION
-- 'U' = superseded by a re-upload, 'D' = superseded by a soft delete.
-- UPDATED_BY/UPDATED_DATE here record who performed *that* change (not who
-- created the original row — CREATED_BY/CREATED_DATE are carried over
-- verbatim from the KPI_DOC_T row being archived).
-- DOC_FILE uses the same BASICFILE-by-default / SECUREFILE-if-licensed
-- choice as KPI_DOC_T above — not repeated in full here to avoid the two
-- copies of the explanation drifting apart.
CREATE TABLE KPI_DOC_HISTORY_T (
  HIST_ID         NUMBER(12)            NOT NULL,
  HIST_ACTION     VARCHAR2(1)           NOT NULL,
  DOC_ID          NUMBER(12)            NOT NULL,
  KPI_YEAR        NUMBER(4)             NOT NULL,
  TARGET_NAME     VARCHAR2(100 CHAR)    NOT NULL,
  PERIOD_INDEX    NUMBER(2)             NOT NULL,
  PERIOD_LABEL    VARCHAR2(60 CHAR),
  DOC_NAME        VARCHAR2(255 CHAR),
  CONTENT_TYPE    VARCHAR2(128),
  DOC_SIZE        NUMBER,
  DOC_SHA256      VARCHAR2(64),
  DOC_FILE        BLOB,
  SOURCE_PATH     VARCHAR2(500 CHAR),
  STATUS          VARCHAR2(1),
  CREATED_BY      VARCHAR2(32),
  CREATED_DATE    DATE,
  UPDATED_BY      VARCHAR2(32)          NOT NULL,
  UPDATED_DATE    DATE DEFAULT SYSDATE  NOT NULL
);

-- ── KPI_AUDIT_LOG_T — every create/update/delete ATTEMPT, including denials
-- Deliberately has NO foreign key to KPI_DOC_T or anywhere else: the log
-- must survive regardless of what happens to the document rows it
-- describes (a denied upload has no DOC_ID at all). DOC_ID/DOC_NAME/
-- DOC_SIZE are plain unenforced columns, not references.
CREATE TABLE KPI_AUDIT_LOG_T (
  LOG_ID          NUMBER(12)            NOT NULL,
  LOG_DATE        DATE DEFAULT SYSDATE  NOT NULL,
  ACTION          VARCHAR2(16)          NOT NULL,
  RESULT          VARCHAR2(16)          NOT NULL,
  DENY_REASON     VARCHAR2(64),
  AUTH_METHOD     VARCHAR2(16),
  ACTOR_USER      VARCHAR2(32),
  ACTOR_IP        VARCHAR2(45),
  KPI_YEAR        NUMBER(4),
  TARGET_NAME     VARCHAR2(100 CHAR),
  PERIOD_INDEX    NUMBER(2),
  DOC_ID          NUMBER(12),
  DOC_NAME        VARCHAR2(255 CHAR),
  DOC_SIZE        NUMBER,
  MESSAGE         VARCHAR2(500 CHAR),
  USER_AGENT      VARCHAR2(300 CHAR)
);

-- ── KPI_ACL_USER_T — accounts (seeded in 05 from the legacy users.php) ────
-- PASSWORD_HASH is optional (see KPI_ACL_USER_CK_HASH in 03): an account
-- may be LDAP-only (PASSWORD_HASH NULL, badge number is the LDAP cn),
-- LOCAL-only, or BOTH (LDAP first, local hash only as a fallback when the
-- directory is UNREACHABLE — never when it actively rejects the
-- password). LEGACY_HASH parks the old bcrypt value for archival purposes
-- only; no application code reads it — see 05's header comment for why it
-- cannot be converted to the app's PBKDF2 scheme.
CREATE TABLE KPI_ACL_USER_T (
  USERNAME        VARCHAR2(32)          NOT NULL,
  DISPLAY_NAME    VARCHAR2(120 CHAR),
  AUTH_MODE       VARCHAR2(8)           NOT NULL,
  PASSWORD_HASH   VARCHAR2(200),
  LEGACY_HASH     VARCHAR2(72),
  LDAP_UID        VARCHAR2(64),
  IS_ADMIN        VARCHAR2(1) DEFAULT 'N' NOT NULL,
  ACTIVE          VARCHAR2(1) DEFAULT 'Y' NOT NULL,
  UPLOAD_FOLDER   VARCHAR2(64),
  NOTES           VARCHAR2(300 CHAR),
  CREATED_BY      VARCHAR2(32)          NOT NULL,
  CREATED_DATE    DATE DEFAULT SYSDATE  NOT NULL,
  UPDATED_BY      VARCHAR2(32),
  UPDATED_DATE    DATE
);

-- ── KPI_ACL_TARGET_T — grants, one row per (username, year, target) ───────
-- A child table, not a delimited column: 'DEPUTY DIR, SUSTAINABILITY'
-- contains a comma and 20 of 44 target names contain '&'. A substring/CSV
-- match in an authorization check is a privilege-escalation bug waiting to
-- happen — this table makes the check an exact-match row lookup instead.
-- CAN_DELETE defaults 'Y' per the business rule that whoever can upload to
-- a section can also delete there (see 05's header comment); the column
-- exists so that can be tightened later without a schema change.
CREATE TABLE KPI_ACL_TARGET_T (
  USERNAME        VARCHAR2(32)          NOT NULL,
  KPI_YEAR        NUMBER(4)             NOT NULL,
  TARGET_NAME     VARCHAR2(100 CHAR)    NOT NULL,
  CAN_UPLOAD      VARCHAR2(1) DEFAULT 'Y' NOT NULL,
  CAN_DELETE      VARCHAR2(1) DEFAULT 'Y' NOT NULL,
  ACTIVE          VARCHAR2(1) DEFAULT 'Y' NOT NULL,
  CREATED_BY      VARCHAR2(32)          NOT NULL,
  CREATED_DATE    DATE DEFAULT SYSDATE  NOT NULL,
  UPDATED_BY      VARCHAR2(32),
  UPDATED_DATE    DATE
);

-- ── KPI_POSITION_ACL_T — position-based VIEW access (Stage 9) ──────────────
-- Decides who may VIEW a target's documents by org POSITION (not person): an
-- ACTIVE row (POSITION_ID, KPI_YEAR, TARGET_NAME) means "everyone whose LDAP
-- position attribute equals POSITION_ID may view this target". Deliberately
-- SEPARATE from KPI_ACL_TARGET_T — Decision: position gates VIEW, the existing
-- per-user ACL gates upload/delete. ACTIVE='N' is a soft deactivation (the PK
-- row survives, matching the KPI_ACL_TARGET_T soft-delete pattern). Admin
-- accounts (IS_ADMIN='Y') bypass view gating entirely. Seeded empty — the PIC
-- page manages the rows (see 9.3).
CREATE TABLE KPI_POSITION_ACL_T (
  POSITION_ID     VARCHAR2(64 CHAR)     NOT NULL,
  KPI_YEAR        NUMBER(4)             NOT NULL,
  TARGET_NAME     VARCHAR2(100 CHAR)    NOT NULL,
  ACTIVE          VARCHAR2(1) DEFAULT 'Y' NOT NULL,
  CREATED_BY      VARCHAR2(32)          NOT NULL,
  CREATED_DATE    DATE DEFAULT SYSDATE  NOT NULL,
  UPDATED_BY      VARCHAR2(32),
  UPDATED_DATE    DATE
);
