-- ── KPI Oracle backend: seed ACL accounts and grants ──────────────────────
-- Purpose:       Populate KPI_ACL_USER_T (22 accounts) and KPI_ACL_TARGET_T
--                (95 grants) from the union of the two legacy PHP ACL
--                sources:
--                  kpi-portallama/2026/includes/users.php  (21 accounts)
--                  kpi-portallama/2025/includes/users.php  (19 accounts,
--                    adds `presdir`; otherwise a subset of the 2026 file)
--                Union = 22 usernames: 20 six-digit badge numbers, plus
--                `admin` and `presdir`.
-- Prerequisites: 02_kpi_tables.sql, 03_kpi_constraints_indexes.sql,
--                04_kpi_seed_target.sql (KPI_ACL_TARGET_T has an FK to
--                KPI_TARGET_T — the 44 target names below were
--                cross-checked against 04's output and every one matches
--                exactly, including the two that are easy to get wrong:
--                'CSR & Relation' and 'Services' under CORPORATE
--                COMMUNICATION DEPT).
-- Rollback:      DELETE FROM KPI_ACL_TARGET_T WHERE CREATED_BY = 'SEED';
--                DELETE FROM KPI_ACL_USER_T WHERE CREATED_BY = 'SEED';
--                (target rows first — FK to KPI_ACL_USER_T) or
--                99_kpi_drop_all.sql for a full reset.
--
-- SET DEFINE OFF is mandatory below: target names and NOTES text contain
-- literal & and other characters SQL*Plus/SQLcl would otherwise treat as a
-- substitution-variable prefix, hanging the script on a prompt.
--
-- ── The bcrypt problem ─────────────────────────────────────────────────
-- Every legacy account's password_hash is bcrypt ($2y$10$...). The
-- application's existing _hash_password() (serve.py:86) is PBKDF2-HMAC,
-- 200k iterations, a different KDF entirely. There is no way to convert a
-- bcrypt digest into a PBKDF2 digest — hashing is one-way by design, and
-- we do not have and will never ask for the 22 plaintext passwords. Any
-- "migration" that produced a working PBKDF2 hash from only the bcrypt
-- string would itself be a vulnerability. So there is no conversion step
-- here, only a considered per-account decision, which is a better
-- security outcome than a converted hash would have been anyway:
--
--   - The 20 badge-number accounts move to AUTH_MODE='LDAP',
--     PASSWORD_HASH NULL. Their badge number already *is* their LDAP
--     `cn` (LDAP port 389 to rldapbtg.badaklng.com, verified reachable).
--     The old shared static per-account passwords disappear entirely —
--     LDAP becomes the sole source of truth, which is strictly better
--     than what the PHP app did.
--   - `admin` moves to AUTH_MODE='BOTH', IS_ADMIN='Y': LDAP first (it is
--     not a directory account, so this will practically always fall
--     through), then a **newly chosen** local password hashed by
--     _hash_password(). This is the break-glass account for when the
--     directory is unreachable. PASSWORD_HASH is seeded with
--     PBKDF2('admin123') for local dev only — see 00_README.md blocking
--     question 5 before go-live.
--   - `presdir` moves to AUTH_MODE='LOCAL' (no badge-number identity, and
--     it is not yet confirmed whether a directory account exists for it
--     — 00_README.md blocking question 4). Same local-password pattern as
--     `admin` (PBKDF2('admin123') for local dev only).
--   - Every old bcrypt hash is preserved verbatim in LEGACY_HASH as an
--     archival record only. No application code reads this column; it
--     exists purely so a future audit can see what the pre-migration
--     credential looked like.
--
-- Per the requirement that whoever can upload to a section can also
-- delete there, every grant below is seeded CAN_UPLOAD='Y' CAN_DELETE='Y'.
-- The CAN_DELETE column exists so IT can restrict it later per-grant
-- without a schema change.
-- ───────────────────────────────────────────────────────────────────────────

SET DEFINE OFF

-- ── KPI_ACL_USER_T — 22 accounts ──────────────────────────────────────────

INSERT INTO KPI_ACL_USER_T
  (USERNAME, DISPLAY_NAME, AUTH_MODE, PASSWORD_HASH, LEGACY_HASH, LDAP_UID, IS_ADMIN, ACTIVE, UPLOAD_FOLDER, NOTES, CREATED_BY)
  VALUES ('admin', NULL, 'BOTH', '200000$bed6424268a44086e27284158b06ef1b$f01648ba9420e531f40fde189c270484a4a9bba057b571108840be9f59bae955', '$2y$10$9UHZsbgP8N0djCxD/AFboupLlqk6tsNJfyX9Le6n1UyaqmBFVZYk6', NULL, 'Y', 'Y', 'admin-2026', 'Break-glass local account. PASSWORD_HASH seeded with PBKDF2 of admin123 for local dev only — replace with a strong password before go-live (00_README.md blocking question 5).', 'SEED');
INSERT INTO KPI_ACL_USER_T
  (USERNAME, DISPLAY_NAME, AUTH_MODE, PASSWORD_HASH, LEGACY_HASH, LDAP_UID, IS_ADMIN, ACTIVE, UPLOAD_FOLDER, NOTES, CREATED_BY)
  VALUES ('132083', 'Randy Aria', 'LDAP', NULL, '$2y$10$GyFPh.FGwLkRz1nZadqVXu12tGgTTjG6mHTasbvADz0ecpA5Y3bHC', '132083', 'N', 'Y', '132083-2026', NULL, 'SEED');
INSERT INTO KPI_ACL_USER_T
  (USERNAME, DISPLAY_NAME, AUTH_MODE, PASSWORD_HASH, LEGACY_HASH, LDAP_UID, IS_ADMIN, ACTIVE, UPLOAD_FOLDER, NOTES, CREATED_BY)
  VALUES ('132247', 'M Yusuf Solihini', 'LDAP', NULL, '$2y$10$hR4VttpobZ9yDXyQnyw4D.6RVskrqU8.KPWw4682eZAx1fdR4TSk6', '132247', 'N', 'Y', '132247-2026', NULL, 'SEED');
INSERT INTO KPI_ACL_USER_T
  (USERNAME, DISPLAY_NAME, AUTH_MODE, PASSWORD_HASH, LEGACY_HASH, LDAP_UID, IS_ADMIN, ACTIVE, UPLOAD_FOLDER, NOTES, CREATED_BY)
  VALUES ('132509', 'Okky William Lukman', 'LDAP', NULL, '$2y$10$JfqxcqXovHAi7p7vENGJTuko/GJVIl73Pgd6fukomGTpcZWrQJ4fW', '132509', 'N', 'Y', '132509-2026', NULL, 'SEED');
INSERT INTO KPI_ACL_USER_T
  (USERNAME, DISPLAY_NAME, AUTH_MODE, PASSWORD_HASH, LEGACY_HASH, LDAP_UID, IS_ADMIN, ACTIVE, UPLOAD_FOLDER, NOTES, CREATED_BY)
  VALUES ('134448', 'Putri Cahyaning P. P.', 'LDAP', NULL, '$2y$10$fgqPD0z6Wpgkg7dQUl2ZMuMegWah4gQRko9eQ0YKB8JWgpYldQ09y', '134448', 'N', 'Y', '134448-2026', NULL, 'SEED');
INSERT INTO KPI_ACL_USER_T
  (USERNAME, DISPLAY_NAME, AUTH_MODE, PASSWORD_HASH, LEGACY_HASH, LDAP_UID, IS_ADMIN, ACTIVE, UPLOAD_FOLDER, NOTES, CREATED_BY)
  VALUES ('133114', 'Danu Purwanugraha', 'LDAP', NULL, '$2y$10$ahf1FPBVbwc06EmG8EKXA.nc5MkuPVyyIIzJerA2p3DRbSJ6SvN9.', '133114', 'N', 'Y', '133114-2026', NULL, 'SEED');
INSERT INTO KPI_ACL_USER_T
  (USERNAME, DISPLAY_NAME, AUTH_MODE, PASSWORD_HASH, LEGACY_HASH, LDAP_UID, IS_ADMIN, ACTIVE, UPLOAD_FOLDER, NOTES, CREATED_BY)
  VALUES ('132885', 'Handayani Kesumadewi', 'LDAP', NULL, '$2y$10$1p.nBcIcmjhRhq9JJiQLoer57c.98uv.e/zAY.9/o7gGOwZURMg3O', '132885', 'N', 'Y', '132885-2026', NULL, 'SEED');
INSERT INTO KPI_ACL_USER_T
  (USERNAME, DISPLAY_NAME, AUTH_MODE, PASSWORD_HASH, LEGACY_HASH, LDAP_UID, IS_ADMIN, ACTIVE, UPLOAD_FOLDER, NOTES, CREATED_BY)
  VALUES ('132001', 'Meutia Pradipta', 'LDAP', NULL, '$2y$10$xJXPlvZqwKLcZN.vhZCi/Ox.8mBHtRW4./qaClK7zxSRFFsBXprjq', '132001', 'N', 'Y', '132001-2026', NULL, 'SEED');
INSERT INTO KPI_ACL_USER_T
  (USERNAME, DISPLAY_NAME, AUTH_MODE, PASSWORD_HASH, LEGACY_HASH, LDAP_UID, IS_ADMIN, ACTIVE, UPLOAD_FOLDER, NOTES, CREATED_BY)
  VALUES ('130938', 'M. Haris Fatchurrohman', 'LDAP', NULL, '$2y$10$4T3App6JsQf0KjScGTVmY.YHx5NSOiSTSaGo56UHjyH7ezWF5ojwW', '130938', 'N', 'Y', '130938-2026', NULL, 'SEED');
INSERT INTO KPI_ACL_USER_T
  (USERNAME, DISPLAY_NAME, AUTH_MODE, PASSWORD_HASH, LEGACY_HASH, LDAP_UID, IS_ADMIN, ACTIVE, UPLOAD_FOLDER, NOTES, CREATED_BY)
  VALUES ('132901', 'Bima Harta Purnama', 'LDAP', NULL, '$2y$10$cH2lbQblkOR.PAUlGGgG9eb54NFJXYPpVFdUK5a55utGPShl4O1Va', '132901', 'N', 'Y', '132901-2026', NULL, 'SEED');
INSERT INTO KPI_ACL_USER_T
  (USERNAME, DISPLAY_NAME, AUTH_MODE, PASSWORD_HASH, LEGACY_HASH, LDAP_UID, IS_ADMIN, ACTIVE, UPLOAD_FOLDER, NOTES, CREATED_BY)
  VALUES ('132811', 'Yalesva V. Tampubolon', 'LDAP', NULL, '$2y$10$hibknGdXgy89ATXP1WLzQeRKBJxIqxJ4QjtN9S7dr5gOEbAaMIPHC', '132811', 'N', 'Y', '132811-2026', NULL, 'SEED');
INSERT INTO KPI_ACL_USER_T
  (USERNAME, DISPLAY_NAME, AUTH_MODE, PASSWORD_HASH, LEGACY_HASH, LDAP_UID, IS_ADMIN, ACTIVE, UPLOAD_FOLDER, NOTES, CREATED_BY)
  VALUES ('134309', 'Rizqi Rahmawati', 'LDAP', NULL, '$2y$10$JKcMv4vxpKXAtPAQ5/Nd5eVYcv0h2AhRGge0sE/ZAvhM9f3tOSzCC', '134309', 'N', 'Y', '134309-2026', NULL, 'SEED');
INSERT INTO KPI_ACL_USER_T
  (USERNAME, DISPLAY_NAME, AUTH_MODE, PASSWORD_HASH, LEGACY_HASH, LDAP_UID, IS_ADMIN, ACTIVE, UPLOAD_FOLDER, NOTES, CREATED_BY)
  VALUES ('131715', 'Dadan Wildan Nurusshobah', 'LDAP', NULL, '$2y$10$1aWAHqlajbU5WyjWTBBcFOpsklz/YOwlYBOeIOQBKKWNmJsbeN3l6', '131715', 'N', 'Y', '131715-2026', NULL, 'SEED');
INSERT INTO KPI_ACL_USER_T
  (USERNAME, DISPLAY_NAME, AUTH_MODE, PASSWORD_HASH, LEGACY_HASH, LDAP_UID, IS_ADMIN, ACTIVE, UPLOAD_FOLDER, NOTES, CREATED_BY)
  VALUES ('131216', 'Zulbahri Amahoru', 'LDAP', NULL, '$2y$10$18uJ7FsKV.u1NjWTaK6Jt.e1UWA16sQCn0b4GAZQsfsqvoV9poWtK', '131216', 'N', 'Y', '131216-2026', NULL, 'SEED');
INSERT INTO KPI_ACL_USER_T
  (USERNAME, DISPLAY_NAME, AUTH_MODE, PASSWORD_HASH, LEGACY_HASH, LDAP_UID, IS_ADMIN, ACTIVE, UPLOAD_FOLDER, NOTES, CREATED_BY)
  VALUES ('132975', 'Citra Chasyiatillah', 'LDAP', NULL, '$2y$10$q4k04be/gorrmdUSW1aJWeD5Xd0ZOD417.UYskHEb5GegAnoeLgVa', '132975', 'N', 'Y', '132975-2026', NULL, 'SEED');
INSERT INTO KPI_ACL_USER_T
  (USERNAME, DISPLAY_NAME, AUTH_MODE, PASSWORD_HASH, LEGACY_HASH, LDAP_UID, IS_ADMIN, ACTIVE, UPLOAD_FOLDER, NOTES, CREATED_BY)
  VALUES ('134282', 'Nadifah', 'LDAP', NULL, '$2y$10$aiQ/pj0JnmapU1OUVjgg8.AIlKUbIPGCu5OxZMz3SbHOIQldjkfti', '134282', 'N', 'Y', '134282-2026', NULL, 'SEED');
INSERT INTO KPI_ACL_USER_T
  (USERNAME, DISPLAY_NAME, AUTH_MODE, PASSWORD_HASH, LEGACY_HASH, LDAP_UID, IS_ADMIN, ACTIVE, UPLOAD_FOLDER, NOTES, CREATED_BY)
  VALUES ('132991', 'Dzulfikar Luthfi Al M.', 'LDAP', NULL, '$2y$10$NCN7jCcdZq9btC0hgbiiyemzd./SoTB22l6kudqTuuEXPGmB20SKy', '132991', 'N', 'Y', '132991-2026', NULL, 'SEED');
INSERT INTO KPI_ACL_USER_T
  (USERNAME, DISPLAY_NAME, AUTH_MODE, PASSWORD_HASH, LEGACY_HASH, LDAP_UID, IS_ADMIN, ACTIVE, UPLOAD_FOLDER, NOTES, CREATED_BY)
  VALUES ('132484', 'Prapti Dwi Utami', 'LDAP', NULL, '$2y$10$LA/ojf40QtoIe4w9PwMuPeE5CIGgfCDJOsDlDWJ7SkcS/bw9k.H/2', '132484', 'N', 'Y', '132484-2026', NULL, 'SEED');
INSERT INTO KPI_ACL_USER_T
  (USERNAME, DISPLAY_NAME, AUTH_MODE, PASSWORD_HASH, LEGACY_HASH, LDAP_UID, IS_ADMIN, ACTIVE, UPLOAD_FOLDER, NOTES, CREATED_BY)
  VALUES ('124514', 'Abdul Azis M. S.', 'LDAP', NULL, '$2y$10$f6EvDEZXqDZmKlmzDhxIVeQUODRjTom8EJRVtzoavFV/NBX26P8O6', '124514', 'N', 'Y', '124514-2026', NULL, 'SEED');
INSERT INTO KPI_ACL_USER_T
  (USERNAME, DISPLAY_NAME, AUTH_MODE, PASSWORD_HASH, LEGACY_HASH, LDAP_UID, IS_ADMIN, ACTIVE, UPLOAD_FOLDER, NOTES, CREATED_BY)
  VALUES ('132419', 'Charles Tampubolon', 'LDAP', NULL, '$2y$10$akMVh0vuwBAG0AIgQ6nl0eKNmCXr5wtMhonD6Or5BR4dPGiM167Bi', '132419', 'N', 'Y', '132419-2026', NULL, 'SEED');
INSERT INTO KPI_ACL_USER_T
  (USERNAME, DISPLAY_NAME, AUTH_MODE, PASSWORD_HASH, LEGACY_HASH, LDAP_UID, IS_ADMIN, ACTIVE, UPLOAD_FOLDER, NOTES, CREATED_BY)
  VALUES ('134538', 'RIAN JAMALUDIN POGRAM', 'LDAP', NULL, '$2y$10$CT7a8MGy4pGXy7OciYLxWuiuw4gkEJXNmgkb6Go3e2wAxjtDOopKK', '134538', 'N', 'Y', '134538-2026', NULL, 'SEED');
INSERT INTO KPI_ACL_USER_T
  (USERNAME, DISPLAY_NAME, AUTH_MODE, PASSWORD_HASH, LEGACY_HASH, LDAP_UID, IS_ADMIN, ACTIVE, UPLOAD_FOLDER, NOTES, CREATED_BY)
  VALUES ('presdir', NULL, 'LOCAL', '200000$f308ac15c9c3983232af2187872fbae5$77061aa19817d3cb94d0f580cf07fea1c2e59ff0b736102d8ff25f326f679dc3', '$2y$10$6PuSy2gotwEgfI0BEdpH2OnxsvzutCkE0t1ZR3hNDl8oGcvFA86HG', NULL, 'N', 'Y', 'dir', 'LOCAL until IT confirms a directory account exists for presdir (blocking question 4). PASSWORD_HASH seeded with PBKDF2 of admin123 for local dev only — replace before go-live (00_README.md blocking question 5).', 'SEED');

-- ── KPI_ACL_TARGET_T — grants ─────────────────────────────────────────────
-- 51 literal grants below (one INSERT per (username, target) pair taken
-- from each account's target_name field in the PHP source — union of the
-- 2026 and 2025 files; for every badge account the two files agree, so the
-- union adds nothing beyond what 2026 already lists) plus 44 more for
-- `admin` via INSERT ... SELECT, for 95 grants total.

-- admin: granted ALL 44 target_names for KPI_YEAR=2025 via SELECT rather
-- than 44 hand-typed literals — the PHP source lists only 40 of the 44 (it
-- predates 4 targets or simply never listed them), and the intent per the
-- design notes is admin has full-catalogue access as the break-glass
-- account, not merely what the legacy PHP array happened to enumerate.
-- Confirm this is wanted (see the plan's non-blocking flags) before
-- running against production.
INSERT INTO KPI_ACL_TARGET_T (USERNAME, KPI_YEAR, TARGET_NAME, CAN_UPLOAD, CAN_DELETE, CREATED_BY)
  SELECT 'admin', 2025, TARGET_NAME, 'Y', 'Y', 'SEED'
  FROM KPI_TARGET_T
  WHERE KPI_YEAR = 2025;

INSERT INTO KPI_ACL_TARGET_T (USERNAME, KPI_YEAR, TARGET_NAME, CAN_UPLOAD, CAN_DELETE, CREATED_BY)
  VALUES ('132083', 2025, 'IT Section', 'Y', 'Y', 'SEED');
INSERT INTO KPI_ACL_TARGET_T (USERNAME, KPI_YEAR, TARGET_NAME, CAN_UPLOAD, CAN_DELETE, CREATED_BY)
  VALUES ('132247', 2025, 'Project Section', 'Y', 'Y', 'SEED');
INSERT INTO KPI_ACL_TARGET_T (USERNAME, KPI_YEAR, TARGET_NAME, CAN_UPLOAD, CAN_DELETE, CREATED_BY)
  VALUES ('132509', 2025, 'PRESIDENT DIRECTOR & CEO', 'Y', 'Y', 'SEED');
INSERT INTO KPI_ACL_TARGET_T (USERNAME, KPI_YEAR, TARGET_NAME, CAN_UPLOAD, CAN_DELETE, CREATED_BY)
  VALUES ('132509', 2025, 'DIRECTOR & COO', 'Y', 'Y', 'SEED');
INSERT INTO KPI_ACL_TARGET_T (USERNAME, KPI_YEAR, TARGET_NAME, CAN_UPLOAD, CAN_DELETE, CREATED_BY)
  VALUES ('134448', 2025, 'DEPUTY DIR, SUSTAINABILITY', 'Y', 'Y', 'SEED');
INSERT INTO KPI_ACL_TARGET_T (USERNAME, KPI_YEAR, TARGET_NAME, CAN_UPLOAD, CAN_DELETE, CREATED_BY)
  VALUES ('134448', 2025, 'Marketing', 'Y', 'Y', 'SEED');
INSERT INTO KPI_ACL_TARGET_T (USERNAME, KPI_YEAR, TARGET_NAME, CAN_UPLOAD, CAN_DELETE, CREATED_BY)
  VALUES ('133114', 2025, 'VICE PRESIDENT PRODUCTION', 'Y', 'Y', 'SEED');
INSERT INTO KPI_ACL_TARGET_T (USERNAME, KPI_YEAR, TARGET_NAME, CAN_UPLOAD, CAN_DELETE, CREATED_BY)
  VALUES ('133114', 2025, 'TECHNICAL DEPT', 'Y', 'Y', 'SEED');
INSERT INTO KPI_ACL_TARGET_T (USERNAME, KPI_YEAR, TARGET_NAME, CAN_UPLOAD, CAN_DELETE, CREATED_BY)
  VALUES ('133114', 2025, 'Process Engineering & Energy Conservation Section', 'Y', 'Y', 'SEED');
INSERT INTO KPI_ACL_TARGET_T (USERNAME, KPI_YEAR, TARGET_NAME, CAN_UPLOAD, CAN_DELETE, CREATED_BY)
  VALUES ('133114', 2025, 'Plant Support Engineering Section', 'Y', 'Y', 'SEED');
INSERT INTO KPI_ACL_TARGET_T (USERNAME, KPI_YEAR, TARGET_NAME, CAN_UPLOAD, CAN_DELETE, CREATED_BY)
  VALUES ('133114', 2025, 'Laboratory & Env. Ctrl. Section', 'Y', 'Y', 'SEED');
INSERT INTO KPI_ACL_TARGET_T (USERNAME, KPI_YEAR, TARGET_NAME, CAN_UPLOAD, CAN_DELETE, CREATED_BY)
  VALUES ('133114', 2025, 'Project Section', 'Y', 'Y', 'SEED');
INSERT INTO KPI_ACL_TARGET_T (USERNAME, KPI_YEAR, TARGET_NAME, CAN_UPLOAD, CAN_DELETE, CREATED_BY)
  VALUES ('132885', 2025, 'VICE PRESIDENT BUSINESS SUPPORT', 'Y', 'Y', 'SEED');
INSERT INTO KPI_ACL_TARGET_T (USERNAME, KPI_YEAR, TARGET_NAME, CAN_UPLOAD, CAN_DELETE, CREATED_BY)
  VALUES ('132885', 2025, 'IT Section', 'Y', 'Y', 'SEED');
INSERT INTO KPI_ACL_TARGET_T (USERNAME, KPI_YEAR, TARGET_NAME, CAN_UPLOAD, CAN_DELETE, CREATED_BY)
  VALUES ('132885', 2025, 'Procurement', 'Y', 'Y', 'SEED');
INSERT INTO KPI_ACL_TARGET_T (USERNAME, KPI_YEAR, TARGET_NAME, CAN_UPLOAD, CAN_DELETE, CREATED_BY)
  VALUES ('132885', 2025, 'Security', 'Y', 'Y', 'SEED');
INSERT INTO KPI_ACL_TARGET_T (USERNAME, KPI_YEAR, TARGET_NAME, CAN_UPLOAD, CAN_DELETE, CREATED_BY)
  VALUES ('132001', 2025, 'CORPORATE SECRETARY', 'Y', 'Y', 'SEED');
INSERT INTO KPI_ACL_TARGET_T (USERNAME, KPI_YEAR, TARGET_NAME, CAN_UPLOAD, CAN_DELETE, CREATED_BY)
  VALUES ('132001', 2025, 'Legal Section', 'Y', 'Y', 'SEED');
INSERT INTO KPI_ACL_TARGET_T (USERNAME, KPI_YEAR, TARGET_NAME, CAN_UPLOAD, CAN_DELETE, CREATED_BY)
  VALUES ('130938', 2025, 'INTERNAL AUDIT DEPT', 'Y', 'Y', 'SEED');
INSERT INTO KPI_ACL_TARGET_T (USERNAME, KPI_YEAR, TARGET_NAME, CAN_UPLOAD, CAN_DELETE, CREATED_BY)
  VALUES ('132901', 2025, 'F & A DEPT', 'Y', 'Y', 'SEED');
INSERT INTO KPI_ACL_TARGET_T (USERNAME, KPI_YEAR, TARGET_NAME, CAN_UPLOAD, CAN_DELETE, CREATED_BY)
  VALUES ('132901', 2025, 'Finance & Treasury Section', 'Y', 'Y', 'SEED');
INSERT INTO KPI_ACL_TARGET_T (USERNAME, KPI_YEAR, TARGET_NAME, CAN_UPLOAD, CAN_DELETE, CREATED_BY)
  VALUES ('132901', 2025, 'Accounting Section', 'Y', 'Y', 'SEED');
INSERT INTO KPI_ACL_TARGET_T (USERNAME, KPI_YEAR, TARGET_NAME, CAN_UPLOAD, CAN_DELETE, CREATED_BY)
  VALUES ('132811', 2025, 'SHE&Q DEPT', 'Y', 'Y', 'SEED');
INSERT INTO KPI_ACL_TARGET_T (USERNAME, KPI_YEAR, TARGET_NAME, CAN_UPLOAD, CAN_DELETE, CREATED_BY)
  VALUES ('132811', 2025, 'Fire & Safety Section', 'Y', 'Y', 'SEED');
INSERT INTO KPI_ACL_TARGET_T (USERNAME, KPI_YEAR, TARGET_NAME, CAN_UPLOAD, CAN_DELETE, CREATED_BY)
  VALUES ('132811', 2025, 'Risk Management Section', 'Y', 'Y', 'SEED');
INSERT INTO KPI_ACL_TARGET_T (USERNAME, KPI_YEAR, TARGET_NAME, CAN_UPLOAD, CAN_DELETE, CREATED_BY)
  VALUES ('134309', 2025, 'CORPORATE COMMUNICATION DEPT', 'Y', 'Y', 'SEED');
INSERT INTO KPI_ACL_TARGET_T (USERNAME, KPI_YEAR, TARGET_NAME, CAN_UPLOAD, CAN_DELETE, CREATED_BY)
  VALUES ('134309', 2025, 'CSR & Relation', 'Y', 'Y', 'SEED');
INSERT INTO KPI_ACL_TARGET_T (USERNAME, KPI_YEAR, TARGET_NAME, CAN_UPLOAD, CAN_DELETE, CREATED_BY)
  VALUES ('134309', 2025, 'Services', 'Y', 'Y', 'SEED');
INSERT INTO KPI_ACL_TARGET_T (USERNAME, KPI_YEAR, TARGET_NAME, CAN_UPLOAD, CAN_DELETE, CREATED_BY)
  VALUES ('131715', 2025, 'OPERATION DEPT', 'Y', 'Y', 'SEED');
INSERT INTO KPI_ACL_TARGET_T (USERNAME, KPI_YEAR, TARGET_NAME, CAN_UPLOAD, CAN_DELETE, CREATED_BY)
  VALUES ('131715', 2025, 'Trains Section', 'Y', 'Y', 'SEED');
INSERT INTO KPI_ACL_TARGET_T (USERNAME, KPI_YEAR, TARGET_NAME, CAN_UPLOAD, CAN_DELETE, CREATED_BY)
  VALUES ('131715', 2025, 'Storage Loading & Marine Section', 'Y', 'Y', 'SEED');
INSERT INTO KPI_ACL_TARGET_T (USERNAME, KPI_YEAR, TARGET_NAME, CAN_UPLOAD, CAN_DELETE, CREATED_BY)
  VALUES ('131715', 2025, 'Utilities Section', 'Y', 'Y', 'SEED');
INSERT INTO KPI_ACL_TARGET_T (USERNAME, KPI_YEAR, TARGET_NAME, CAN_UPLOAD, CAN_DELETE, CREATED_BY)
  VALUES ('131216', 2025, 'MAINTENANCE DEPT', 'Y', 'Y', 'SEED');
INSERT INTO KPI_ACL_TARGET_T (USERNAME, KPI_YEAR, TARGET_NAME, CAN_UPLOAD, CAN_DELETE, CREATED_BY)
  VALUES ('131216', 2025, 'Maint. Planning & Warehouse Section', 'Y', 'Y', 'SEED');
INSERT INTO KPI_ACL_TARGET_T (USERNAME, KPI_YEAR, TARGET_NAME, CAN_UPLOAD, CAN_DELETE, CREATED_BY)
  VALUES ('131216', 2025, 'Instrument & Electrical Section', 'Y', 'Y', 'SEED');
INSERT INTO KPI_ACL_TARGET_T (USERNAME, KPI_YEAR, TARGET_NAME, CAN_UPLOAD, CAN_DELETE, CREATED_BY)
  VALUES ('131216', 2025, 'Mechanical Section', 'Y', 'Y', 'SEED');
INSERT INTO KPI_ACL_TARGET_T (USERNAME, KPI_YEAR, TARGET_NAME, CAN_UPLOAD, CAN_DELETE, CREATED_BY)
  VALUES ('132975', 2025, 'HUMAN CAPITAL DEPT', 'Y', 'Y', 'SEED');
INSERT INTO KPI_ACL_TARGET_T (USERNAME, KPI_YEAR, TARGET_NAME, CAN_UPLOAD, CAN_DELETE, CREATED_BY)
  VALUES ('132975', 2025, 'Learning & Development Section', 'Y', 'Y', 'SEED');
INSERT INTO KPI_ACL_TARGET_T (USERNAME, KPI_YEAR, TARGET_NAME, CAN_UPLOAD, CAN_DELETE, CREATED_BY)
  VALUES ('132975', 2025, 'Human Capital Service Section', 'Y', 'Y', 'SEED');
INSERT INTO KPI_ACL_TARGET_T (USERNAME, KPI_YEAR, TARGET_NAME, CAN_UPLOAD, CAN_DELETE, CREATED_BY)
  VALUES ('132975', 2025, 'Professional Development Section', 'Y', 'Y', 'SEED');
INSERT INTO KPI_ACL_TARGET_T (USERNAME, KPI_YEAR, TARGET_NAME, CAN_UPLOAD, CAN_DELETE, CREATED_BY)
  VALUES ('134282', 2025, 'HUMAN CAPITAL DEPT', 'Y', 'Y', 'SEED');
INSERT INTO KPI_ACL_TARGET_T (USERNAME, KPI_YEAR, TARGET_NAME, CAN_UPLOAD, CAN_DELETE, CREATED_BY)
  VALUES ('134282', 2025, 'Learning & Development Section', 'Y', 'Y', 'SEED');
INSERT INTO KPI_ACL_TARGET_T (USERNAME, KPI_YEAR, TARGET_NAME, CAN_UPLOAD, CAN_DELETE, CREATED_BY)
  VALUES ('134282', 2025, 'Human Capital Service Section', 'Y', 'Y', 'SEED');
INSERT INTO KPI_ACL_TARGET_T (USERNAME, KPI_YEAR, TARGET_NAME, CAN_UPLOAD, CAN_DELETE, CREATED_BY)
  VALUES ('134282', 2025, 'Professional Development Section', 'Y', 'Y', 'SEED');
INSERT INTO KPI_ACL_TARGET_T (USERNAME, KPI_YEAR, TARGET_NAME, CAN_UPLOAD, CAN_DELETE, CREATED_BY)
  VALUES ('132991', 2025, 'ERP PROJECT', 'Y', 'Y', 'SEED');
INSERT INTO KPI_ACL_TARGET_T (USERNAME, KPI_YEAR, TARGET_NAME, CAN_UPLOAD, CAN_DELETE, CREATED_BY)
  VALUES ('132484', 2025, 'SUPPLY CHAIN', 'Y', 'Y', 'SEED');
INSERT INTO KPI_ACL_TARGET_T (USERNAME, KPI_YEAR, TARGET_NAME, CAN_UPLOAD, CAN_DELETE, CREATED_BY)
  VALUES ('124514', 2025, 'BUSINESS DEVELOPMENT & SP', 'Y', 'Y', 'SEED');
INSERT INTO KPI_ACL_TARGET_T (USERNAME, KPI_YEAR, TARGET_NAME, CAN_UPLOAD, CAN_DELETE, CREATED_BY)
  VALUES ('132419', 2025, 'TECHNOLOGY', 'Y', 'Y', 'SEED');
INSERT INTO KPI_ACL_TARGET_T (USERNAME, KPI_YEAR, TARGET_NAME, CAN_UPLOAD, CAN_DELETE, CREATED_BY)
  VALUES ('134538', 2025, 'SUPPLY CHAIN', 'Y', 'Y', 'SEED');
INSERT INTO KPI_ACL_TARGET_T (USERNAME, KPI_YEAR, TARGET_NAME, CAN_UPLOAD, CAN_DELETE, CREATED_BY)
  VALUES ('134538', 2025, 'Procurement', 'Y', 'Y', 'SEED');
INSERT INTO KPI_ACL_TARGET_T (USERNAME, KPI_YEAR, TARGET_NAME, CAN_UPLOAD, CAN_DELETE, CREATED_BY)
  VALUES ('presdir', 2025, 'PRESIDENT DIRECTOR & CEO', 'Y', 'Y', 'SEED');

COMMIT;
