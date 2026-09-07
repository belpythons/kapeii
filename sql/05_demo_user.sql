-- ============================================================================
-- 05_demo_user.sql — akun demo untuk role USER.
--
--     username : user
--     password : user123
--     role     : USER (role_id 3)
--
-- Idempoten: aman dijalankan berulang kali.
--
-- auth_type='LOCAL' membuatnya hidup berdampingan dengan akun LDAP.
-- CustomAuthenticationProvider platform bercabang pada kolom itu PER-USER,
-- jadi menyalakan app.ldap.enabled=true tidak mematikan akun ini — sama
-- seperti akun 'admin'.
--
-- Hash BCrypt di bawah dihasilkan BCryptPasswordEncoder versi yang sama dengan
-- yang dipakai aplikasi (Spring Security 5.7 dari Boot 2.7.18), dan sudah
-- diverifikasi cocok dengan hash 'admin123' yang sudah ada di app_user.
--
-- CATATAN: user_id maksimal 36 karakter. Kolomnya dilebarkan dari 32 ke 36 oleh
-- 02_platform_fixups.sql; nilai 37 karakter akan gagal ORA-12899.
-- ============================================================================
SET DEFINE OFF

INSERT INTO app_user (user_id, username, password, full_name, email,
                      auth_type, active_flag, created_by, created_date)
SELECT '00000000-0000-0000-0000-000000000010',
       'user',
       '$2a$10$Bpe6Lz1m2320YntDO7KuCOcdM0lx9Ml5FjuLL8ntgpAPhBBTMY1X.',
       'Demo User',
       'demo@badaklng.com',
       'LOCAL', 'Y', 'SYSTEM', SYSDATE
  FROM dual
 WHERE NOT EXISTS (SELECT 1 FROM app_user WHERE username = 'user');

INSERT INTO app_user_role (user_id, role_id, added_by, added_date)
SELECT u.user_id, r.role_id, 'SYSTEM', SYSDATE
  FROM app_user u
  CROSS JOIN app_role r
 WHERE u.username = 'user'
   AND r.role_name = 'USER'
   AND NOT EXISTS (SELECT 1 FROM app_user_role ur
                    WHERE ur.user_id = u.user_id AND ur.role_id = r.role_id);

COMMIT;

-- ----------------------------------------------------------------------------
-- Sengaja TANPA penanggungan PIC.
--
-- Dengan begitu satu akun ini bisa mendemokan seluruh alur berurutan:
--   1. login 'user'  -> layar kosong + tombol Request Person In Charge
--   2. ajukan department/section -> spanduk "menunggu persetujuan"
--   3. login 'admin' -> setujui (boleh sambil meng-uncheck salah satu)
--   4. login 'user'  -> daftar dokumen unit kerjanya; tombol hapus hanya di situ
--   5. ulangi lalu tolak -> pop-up alasan penolakan muncul sekali
--
-- Kalau langsung dibuat ber-PIC, langkah 1-3 tidak bisa didemokan tanpa
-- membersihkan database lebih dulu.
--
-- Kalau tetap ingin akun demo langsung punya penanggungan, jalankan blok di
-- bawah (hapus komentarnya) dan ganti nama unit kerjanya. Bentuknya sengaja
-- sama persis dengan KpiPicRequestService.grantAllYears(): UPDATE dulu, baru
-- INSERT yang belum ada, untuk SETIAP tahun yang punya target itu.
-- ----------------------------------------------------------------------------
--
-- INSERT INTO KPI_ACL_USER_T (USERNAME, DISPLAY_NAME, AUTH_MODE, IS_ADMIN,
--                             ACTIVE, CREATED_BY, CREATED_DATE)
-- SELECT 'user', 'Demo User', 'LOCAL', 'N', 'Y', 'SYSTEM', SYSDATE FROM dual
--  WHERE NOT EXISTS (SELECT 1 FROM KPI_ACL_USER_T WHERE USERNAME = 'user');
--
-- UPDATE KPI_ACL_TARGET_T
--    SET CAN_UPLOAD = 'Y', CAN_DELETE = 'Y', ACTIVE = 'Y',
--        UPDATED_BY = 'SYSTEM', UPDATED_DATE = SYSDATE
--  WHERE USERNAME = 'user' AND TARGET_NAME = 'IT Section';
--
-- INSERT INTO KPI_ACL_TARGET_T (USERNAME, KPI_YEAR, TARGET_NAME, CAN_UPLOAD,
--                               CAN_DELETE, ACTIVE, CREATED_BY, CREATED_DATE)
-- SELECT 'user', t.KPI_YEAR, t.TARGET_NAME, 'Y', 'Y', 'Y', 'SYSTEM', SYSDATE
--   FROM KPI_TARGET_T t
--  WHERE t.TARGET_NAME = 'IT Section' AND t.ACTIVE = 'Y'
--    AND NOT EXISTS (SELECT 1 FROM KPI_ACL_TARGET_T a
--                     WHERE a.USERNAME = 'user' AND a.KPI_YEAR = t.KPI_YEAR
--                       AND a.TARGET_NAME = t.TARGET_NAME);
-- COMMIT;

-- Verifikasi
SELECT u.username, u.full_name, u.auth_type, u.active_flag, r.role_name
  FROM app_user u
  LEFT JOIN app_user_role ur ON ur.user_id = u.user_id
  LEFT JOIN app_role r ON r.role_id = ur.role_id
 WHERE u.username = 'user';
