-- ── KPI Oracle backend: constraints and indexes ────────────────────────────
-- Purpose:       PKs, CHECK constraints, the one load-bearing UNIQUE
--                constraint, FKs, and the query-pattern indexes for all six
--                KPI_* tables.
-- Prerequisites: 02_kpi_tables.sql (tables must already exist).
-- Rollback:      99_kpi_drop_all.sql drops the owning tables with CASCADE
--                CONSTRAINTS, which takes everything in this script with
--                them — there is nothing here to drop individually.
--
-- Ordering inside this file matters: PKs first (FKs reference them),
-- CHECKs next, then the UNIQUE slot constraint, then FKs, then indexes.
-- ───────────────────────────────────────────────────────────────────────────

-- ── Primary keys ────────────────────────────────────────────────────────

ALTER TABLE KPI_TARGET_T
  ADD CONSTRAINT KPI_TARGET_PK PRIMARY KEY (KPI_YEAR, TARGET_NAME);

ALTER TABLE KPI_DOC_T
  ADD CONSTRAINT KPI_DOC_PK PRIMARY KEY (DOC_ID);

ALTER TABLE KPI_DOC_HISTORY_T
  ADD CONSTRAINT KPI_DOC_HIST_PK PRIMARY KEY (HIST_ID);

ALTER TABLE KPI_AUDIT_LOG_T
  ADD CONSTRAINT KPI_AUDIT_LOG_PK PRIMARY KEY (LOG_ID);

ALTER TABLE KPI_ACL_USER_T
  ADD CONSTRAINT KPI_ACL_USER_PK PRIMARY KEY (USERNAME);

ALTER TABLE KPI_ACL_TARGET_T
  ADD CONSTRAINT KPI_ACL_TARGET_PK PRIMARY KEY (USERNAME, KPI_YEAR, TARGET_NAME);

ALTER TABLE KPI_POSITION_ACL_T
  ADD CONSTRAINT KPI_POSITION_ACL_PK PRIMARY KEY (POSITION_ID, KPI_YEAR, TARGET_NAME);

-- ── CHECK constraints ───────────────────────────────────────────────────

-- KPI_TARGET_T
ALTER TABLE KPI_TARGET_T
  ADD CONSTRAINT KPI_TARGET_CK_LEVEL CHECK (ROW_LEVEL IN ('MAIN', 'SUB', 'SECTION'));
ALTER TABLE KPI_TARGET_T
  ADD CONSTRAINT KPI_TARGET_CK_ACTIVE CHECK (ACTIVE IN ('Y', 'N'));

-- KPI_DOC_T
ALTER TABLE KPI_DOC_T
  ADD CONSTRAINT KPI_DOC_CK_STATUS CHECK (STATUS IN ('A', 'D'));
ALTER TABLE KPI_DOC_T
  ADD CONSTRAINT KPI_DOC_CK_PERIOD CHECK (PERIOD_INDEX BETWEEN 0 AND 5);
ALTER TABLE KPI_DOC_T
  ADD CONSTRAINT KPI_DOC_CK_SIZE CHECK (DOC_SIZE BETWEEN 0 AND 31457280); -- 30 MB cap, matches serve.py upload limit

-- KPI_DOC_HISTORY_T — same domains as KPI_DOC_T; NULL passes every CHECK
-- below, which matters here because several of these columns are nullable
-- on the history row (e.g. a DENIED-adjacent partial write never happens,
-- but STATUS/PERIOD_INDEX/DOC_SIZE are copied verbatim and could in
-- principle be NULL if the source row was malformed pre-migration).
ALTER TABLE KPI_DOC_HISTORY_T
  ADD CONSTRAINT KPI_DOC_HIST_CK_ACTION CHECK (HIST_ACTION IN ('U', 'D'));
ALTER TABLE KPI_DOC_HISTORY_T
  ADD CONSTRAINT KPI_DOC_HIST_CK_STATUS CHECK (STATUS IN ('A', 'D'));
ALTER TABLE KPI_DOC_HISTORY_T
  ADD CONSTRAINT KPI_DOC_HIST_CK_PERIOD CHECK (PERIOD_INDEX BETWEEN 0 AND 5);
ALTER TABLE KPI_DOC_HISTORY_T
  ADD CONSTRAINT KPI_DOC_HIST_CK_SIZE CHECK (DOC_SIZE BETWEEN 0 AND 31457280);

-- KPI_AUDIT_LOG_T
ALTER TABLE KPI_AUDIT_LOG_T
  ADD CONSTRAINT KPI_AUDIT_CK_RESULT CHECK (RESULT IN ('OK', 'DENIED', 'ERROR'));
ALTER TABLE KPI_AUDIT_LOG_T
  ADD CONSTRAINT KPI_AUDIT_CK_PERIOD CHECK (PERIOD_INDEX BETWEEN 0 AND 5);
ALTER TABLE KPI_AUDIT_LOG_T
  ADD CONSTRAINT KPI_AUDIT_CK_SIZE CHECK (DOC_SIZE BETWEEN 0 AND 31457280);

-- KPI_ACL_USER_T
ALTER TABLE KPI_ACL_USER_T
  ADD CONSTRAINT KPI_ACL_USER_CK_MODE CHECK (AUTH_MODE IN ('LDAP', 'LOCAL', 'BOTH'));
ALTER TABLE KPI_ACL_USER_T
  ADD CONSTRAINT KPI_ACL_USER_CK_ADMIN CHECK (IS_ADMIN IN ('Y', 'N'));
ALTER TABLE KPI_ACL_USER_T
  ADD CONSTRAINT KPI_ACL_USER_CK_ACTIVE CHECK (ACTIVE IN ('Y', 'N'));

-- Load-bearing: an account NOT in LDAP-only mode must carry a usable local
-- hash. This is the one constraint the plan singles out as directly
-- testing the optional-PASSWORD_HASH decision (see 00_README.md /
-- Verification): AUTH_MODE='LOCAL' with NULL hash must violate; AUTH_MODE
-- ='LDAP' with NULL hash must succeed.
ALTER TABLE KPI_ACL_USER_T
  ADD CONSTRAINT KPI_ACL_USER_CK_HASH CHECK (AUTH_MODE = 'LDAP' OR PASSWORD_HASH IS NOT NULL);

-- KPI_ACL_TARGET_T
ALTER TABLE KPI_ACL_TARGET_T
  ADD CONSTRAINT KPI_ACL_TGT_CK_UPLOAD CHECK (CAN_UPLOAD IN ('Y', 'N'));
ALTER TABLE KPI_ACL_TARGET_T
  ADD CONSTRAINT KPI_ACL_TGT_CK_DELETE CHECK (CAN_DELETE IN ('Y', 'N'));
ALTER TABLE KPI_ACL_TARGET_T
  ADD CONSTRAINT KPI_ACL_TGT_CK_ACTIVE CHECK (ACTIVE IN ('Y', 'N'));

-- KPI_POSITION_ACL_T
ALTER TABLE KPI_POSITION_ACL_T
  ADD CONSTRAINT KPI_POS_ACL_CK_ACTIVE CHECK (ACTIVE IN ('Y', 'N'));

-- ── Unique constraint ──────────────────────────────────────────────────

-- The single most important constraint in the schema: one row per slot, no
-- silent duplication. A concurrent double-upload to the same slot must hit
-- ORA-00001, not create two rows — this is what lets kpi_db.py rely on
-- SELECT ... FOR UPDATE plus a plain INSERT/UPDATE instead of an
-- application-level lock.
ALTER TABLE KPI_DOC_T
  ADD CONSTRAINT KPI_DOC_UK_SLOT UNIQUE (KPI_YEAR, TARGET_NAME, PERIOD_INDEX);

-- ── Foreign keys ───────────────────────────────────────────────────────

-- KPI_DOC_T -> KPI_TARGET_T: a document can only be filed against a target
-- that exists in the taxonomy for that year.
ALTER TABLE KPI_DOC_T
  ADD CONSTRAINT KPI_DOC_FK_TARGET FOREIGN KEY (KPI_YEAR, TARGET_NAME)
  REFERENCES KPI_TARGET_T (KPI_YEAR, TARGET_NAME);

-- KPI_DOC_T -> APP_FILE (platform): the PDF bytes live in the platform file
-- store (Stage 8); KPI_DOC_T holds the UUID reference. NULL = not yet migrated
-- (rollback: DOC_FILE still carries the blob). The DELETEd-row case is managed
-- by the application: soft delete clears APP_FILE_ID (=NULL) before removing
-- the APP_FILE row, so this FK never points at a deleted file. APP_FILE lives
-- in the OWNING platform schema (BADAK_UTIL) that also owns the KPI_* DDL, so
-- the reference is a plain same-schema FK.
ALTER TABLE KPI_DOC_T
  ADD CONSTRAINT KPI_DOC_FK_APPFILE FOREIGN KEY (APP_FILE_ID)
  REFERENCES APP_FILE (FILE_ID);

-- KPI_ACL_TARGET_T -> KPI_ACL_USER_T: deleting an account (rare — ACTIVE=N
-- is the normal deactivation path) cleans up its grants automatically.
ALTER TABLE KPI_ACL_TARGET_T
  ADD CONSTRAINT KPI_ACL_TGT_FK_USER FOREIGN KEY (USERNAME)
  REFERENCES KPI_ACL_USER_T (USERNAME) ON DELETE CASCADE;

-- KPI_ACL_TARGET_T -> KPI_TARGET_T: a grant can only reference a real
-- (year, target) pair — same integrity reasoning as KPI_DOC_FK_TARGET.
ALTER TABLE KPI_ACL_TARGET_T
  ADD CONSTRAINT KPI_ACL_TGT_FK_TARGET FOREIGN KEY (KPI_YEAR, TARGET_NAME)
  REFERENCES KPI_TARGET_T (KPI_YEAR, TARGET_NAME);

-- KPI_POSITION_ACL_T -> KPI_TARGET_T: a view-grant can only reference a real
-- (year, target) pair — a typo'd position row must not silently hide/show a
-- target that does not exist. No FK to an account table: a position is an org
-- attribute, not a KPI_ACL_USER_T row.
ALTER TABLE KPI_POSITION_ACL_T
  ADD CONSTRAINT KPI_POS_ACL_FK_TARGET FOREIGN KEY (KPI_YEAR, TARGET_NAME)
  REFERENCES KPI_TARGET_T (KPI_YEAR, TARGET_NAME);

-- No FK from KPI_DOC_HISTORY_T to KPI_DOC_T, and none at all on
-- KPI_AUDIT_LOG_T (see its header comment in 02_kpi_tables.sql) — both are
-- append-only records that must outlive whatever they describe.

-- ── Indexes ────────────────────────────────────────────────────────────

-- List active documents for a year fast (the /api/kpi/docs?year=2025 path).
CREATE INDEX KPI_DOC_IX_ACTIVE ON KPI_DOC_T (KPI_YEAR, STATUS);

-- Detect duplicate content on upload (same PDF re-submitted to a different
-- slot) via DOC_SHA256 lookup.
CREATE INDEX KPI_DOC_IX_SHA ON KPI_DOC_T (DOC_SHA256);

-- Serve the current blob via the platform APP_FILE reference (Stage 8):
-- JOIN KPI_DOC_T -> APP_FILE on APP_FILE_ID, and the reverse lookup for the
-- migration/cutover checks.
CREATE INDEX KPI_DOC_IX_APPFILE ON KPI_DOC_T (APP_FILE_ID);

-- Fetch the history of one slot (year, target, period) in one range scan.
CREATE INDEX KPI_DOC_HIST_IX_SLOT ON KPI_DOC_HISTORY_T (KPI_YEAR, TARGET_NAME, PERIOD_INDEX);

-- Fetch the full history chain for one DOC_ID (audit viewer "show history").
CREATE INDEX KPI_DOC_HIST_IX_DOC ON KPI_DOC_HISTORY_T (DOC_ID);

-- Time-range scans for the audit viewer (default sort, date filters).
CREATE INDEX KPI_AUDIT_IX_DATE ON KPI_AUDIT_LOG_T (LOG_DATE);

-- "What has this user done" lookups, newest first.
CREATE INDEX KPI_AUDIT_IX_ACTOR ON KPI_AUDIT_LOG_T (ACTOR_USER, LOG_DATE);

-- "What happened to this slot" lookups.
CREATE INDEX KPI_AUDIT_IX_SLOT ON KPI_AUDIT_LOG_T (KPI_YEAR, TARGET_NAME, PERIOD_INDEX);

-- Denied-attempts dashboard. Function-based index that evaluates to NULL
-- for every non-DENIED row; Oracle B-tree indexes omit entries whose
-- indexed expression is entirely NULL, so this behaves as a lightweight
-- partial index over just the DENIED rows without needing a materialized
-- view or a separate table.
CREATE INDEX KPI_AUDIT_IX_DENIED ON KPI_AUDIT_LOG_T (
  CASE WHEN RESULT = 'DENIED' THEN LOG_DATE ELSE NULL END
);

-- Reverse lookup: "who can touch this target" (the PK is USERNAME-first,
-- this covers the KPI_YEAR/TARGET_NAME-first access path — e.g. an admin
-- screen listing every grantee for a section).
CREATE INDEX KPI_ACL_TGT_IX_TARGET ON KPI_ACL_TARGET_T (KPI_YEAR, TARGET_NAME);

-- Reverse lookup for position view gating: list every position that can view a
-- given target (GET /api/kpi/positions?target=... and the PIC maintenance page).
CREATE INDEX KPI_POS_ACL_IX_TARGET ON KPI_POSITION_ACL_T (KPI_YEAR, TARGET_NAME);
