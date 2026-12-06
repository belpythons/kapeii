-- ============================================================================
-- 03_h2_demo_seeder.sql
-- 1) Demo accounts:
--      - admin / admin123 (ADMIN, full access)
--      - user  / user123  (USER without PIC, for testing Request PIC flow)
--      - pic   / pic123   (USER with PIC grants, for testing Upload & Capaian)
--    BCrypt hash below ($2a$10$Bpe6Lz1m2320YntDO7KuCOcdM0lx9Ml5FjuLL8ntgpAPhBBTMY1X.)
--    is "user123"; for "admin123" we keep existing admin hash from dump, or
--    reset if missing. Let's use the verified "user123" hash for user & pic.
-- 2) Realistic sample KPI_CAPAIAN_T data for 2025 & 2026 (including >100%)
-- ============================================================================

-- Ensure admin is LOCAL and active
UPDATE APP_USER SET AUTH_TYPE = 'LOCAL', ACTIVE_FLAG = 'Y' WHERE USERNAME = 'admin';

-- Demo account: user / user123 (no PIC assignments -> tests Request PIC flow)
MERGE INTO APP_USER (USER_ID, USERNAME, PASSWORD, FULL_NAME, EMAIL, AUTH_TYPE, ACTIVE_FLAG, CREATED_BY, CREATED_DATE)
KEY (USERNAME)
VALUES (
  '00000000-0000-0000-0000-000000000010',
  'user',
  '$2a$10$Bpe6Lz1m2320YntDO7KuCOcdM0lx9Ml5FjuLL8ntgpAPhBBTMY1X.',
  'Demo User',
  'demo-user@badaklng.com',
  'LOCAL', 'Y', 'SYSTEM', SYSDATE
);

MERGE INTO APP_USER_ROLE (USER_ID, ROLE_ID, ADDED_BY, ADDED_DATE)
KEY (USER_ID, ROLE_ID)
SELECT u.USER_ID, r.ROLE_ID, 'SYSTEM', SYSDATE
  FROM APP_USER u CROSS JOIN APP_ROLE r
 WHERE u.USERNAME = 'user' AND r.ROLE_NAME = 'USER';

-- Demo account: pic / user123 (has PIC assignments -> tests Upload & Capaian)
-- Note: uses same verified BCrypt hash ("user123") or can be changed in UI
MERGE INTO APP_USER (USER_ID, USERNAME, PASSWORD, FULL_NAME, EMAIL, AUTH_TYPE, ACTIVE_FLAG, CREATED_BY, CREATED_DATE)
KEY (USERNAME)
VALUES (
  '00000000-0000-0000-0000-000000000020',
  'pic',
  '$2a$10$Bpe6Lz1m2320YntDO7KuCOcdM0lx9Ml5FjuLL8ntgpAPhBBTMY1X.',
  'Demo PIC Unit Kerja',
  'demo-pic@badaklng.com',
  'LOCAL', 'Y', 'SYSTEM', SYSDATE
);

MERGE INTO APP_USER_ROLE (USER_ID, ROLE_ID, ADDED_BY, ADDED_DATE)
KEY (USER_ID, ROLE_ID)
SELECT u.USER_ID, r.ROLE_ID, 'SYSTEM', SYSDATE
  FROM APP_USER u CROSS JOIN APP_ROLE r
 WHERE u.USERNAME = 'pic' AND r.ROLE_NAME = 'USER';

MERGE INTO KPI_ACL_USER_T (USERNAME, DISPLAY_NAME, AUTH_MODE, IS_ADMIN, ACTIVE, CREATED_BY, CREATED_DATE, LOGIN_NAME)
KEY (USERNAME)
VALUES ('pic', 'Demo PIC Unit Kerja', 'LOCAL', 'N', 'Y', 'SYSTEM', SYSDATE, 'pic');

MERGE INTO KPI_ACL_TARGET_T (USERNAME, KPI_YEAR, TARGET_NAME, CAN_UPLOAD, CAN_DELETE, ACTIVE, CREATED_BY, CREATED_DATE)
KEY (USERNAME, KPI_YEAR, TARGET_NAME)
SELECT 'pic', t.KPI_YEAR, t.TARGET_NAME, 'Y', 'Y', 'Y', 'SYSTEM', SYSDATE
  FROM KPI_TARGET_T t
 WHERE t.ACTIVE = 'Y'
   AND t.TARGET_NAME IN ('IT Section', 'Engineering & Comm', 'Constr & Pre-Com');

-- Realistic sample KPI_CAPAIAN_T rows for 2025 & 2026 (including >100% & decimal)
MERGE INTO KPI_CAPAIAN_T (
  KPI_YEAR, TARGET_NAME,
  CAPAIAN_TW1, CAPAIAN_TW2, CAPAIAN_TW3, CAPAIAN_TW4,
  DIALOG_TW1_DATE, DIALOG_TW2_DATE, DIALOG_TW3_DATE, DIALOG_TW4_DATE,
  CREATED_BY, CREATED_DATE, UPDATED_BY, UPDATED_DATE
)
KEY (KPI_YEAR, TARGET_NAME)
SELECT
  t.KPI_YEAR,
  t.TARGET_NAME,
  s.TW1, s.TW2, s.TW3, s.TW4,
  s.D1, s.D2, s.D3, s.D4,
  'SEED', SYSDATE, 'SEED', SYSDATE
FROM KPI_TARGET_T t
JOIN (
  SELECT 2025 AS YR, 'PRESIDENT DIRECTOR & CEO' AS TGT, 98.50 AS TW1, 101.25 AS TW2, 103.40 AS TW3, 104.80 AS TW4,
         DATE '2025-04-15' AS D1, DATE '2025-07-16' AS D2, DATE '2025-10-14' AS D3, DATE '2026-01-20' AS D4 FROM DUAL UNION ALL
  SELECT 2025, 'DIRECTOR & COO',           95.20,  97.80,  99.10, 100.50,
         DATE '2025-04-17', DATE '2025-07-18', DATE '2025-10-16', DATE '2026-01-22' FROM DUAL UNION ALL
  SELECT 2025, 'VICE PRESIDENT PRODUCTION', 96.75, 98.40, 102.15, 105.60,
         DATE '2025-04-18', DATE '2025-07-21', DATE '2025-10-17', DATE '2026-01-23' FROM DUAL UNION ALL
  SELECT 2025, 'IT Section',               100.00, 102.50, 104.00, 108.75,
         DATE '2025-04-21', DATE '2025-07-22', DATE '2025-10-20', DATE '2026-01-24' FROM DUAL UNION ALL
  SELECT 2025, 'SHE&Q DEPT',                99.10, 100.20, 101.50, 102.00,
         DATE '2025-04-22', DATE '2025-07-23', DATE '2025-10-21', DATE '2026-01-25' FROM DUAL UNION ALL
  SELECT 2025, 'OPERATION DEPT',            94.80,  96.50,  98.90, 101.10,
         DATE '2025-04-23', DATE '2025-07-24', DATE '2025-10-22', DATE '2026-01-26' FROM DUAL UNION ALL
  SELECT 2026, 'PRESIDENT DIRECTOR & CEO', 101.20, 103.50, NULL,   NULL,
         DATE '2026-04-16', DATE '2026-07-15', NULL,              NULL              FROM DUAL UNION ALL
  SELECT 2026, 'IT Section',               104.50, 107.25, 109.10, NULL,
         DATE '2026-04-17', DATE '2026-07-17', DATE '2026-10-15', NULL              FROM DUAL UNION ALL
  SELECT 2026, 'Engineering & Comm',        97.40, 100.80, NULL,   NULL,
         DATE '2026-04-20', DATE '2026-07-20', NULL,              NULL              FROM DUAL UNION ALL
  SELECT 2026, 'Constr & Pre-Com',          95.00,  98.25, NULL,   NULL,
         DATE '2026-04-20', DATE '2026-07-20', NULL,              NULL              FROM DUAL
) s ON s.YR = t.KPI_YEAR AND s.TGT = t.TARGET_NAME
WHERE t.ACTIVE = 'Y';
