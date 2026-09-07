-- ============================================================================
-- 91_drop_demo_user.sql — cabut akun demo 'user' sebelum serah-terima produksi.
--
-- Urutannya penting: KPI_ACL_TARGET_T punya FK ke KPI_ACL_USER_T
-- (KPI_ACL_TGT_FK_USER), dan KPI_PIC_REQUEST_D_T ke KPI_PIC_REQUEST_T.
--
-- Jejak audit (APP_LOG, KPI_AUDIT_LOG_T) sengaja TIDAK dihapus: keduanya
-- catatan apa yang benar-benar terjadi, dan menghapus jejak audit lebih buruk
-- daripada meninggalkan baris milik akun demo.
--
-- Dokumen yang terlanjur diunggah akun demo TIDAK ikut terhapus — periksa
-- manual dengan query terakhir di berkas ini, lalu hapus lewat aplikasi
-- (bukan DELETE langsung) supaya arsip history dan audit-nya tetap konsisten.
-- ============================================================================
SET DEFINE OFF

DELETE FROM KPI_ACL_TARGET_T WHERE USERNAME = 'user';
DELETE FROM KPI_ACL_USER_T   WHERE USERNAME = 'user';

DELETE FROM KPI_PIC_REQUEST_D_T
 WHERE REQ_ID IN (SELECT REQ_ID FROM KPI_PIC_REQUEST_T WHERE USERNAME = 'user');
DELETE FROM KPI_PIC_REQUEST_T WHERE USERNAME = 'user';

DELETE FROM app_user_role
 WHERE user_id IN (SELECT user_id FROM app_user WHERE username = 'user');
DELETE FROM app_user WHERE username = 'user';

COMMIT;

-- Verifikasi: kelimanya harus 0
SELECT (SELECT COUNT(*) FROM app_user           WHERE username = 'user') AS app_user,
       (SELECT COUNT(*) FROM KPI_ACL_USER_T     WHERE USERNAME = 'user') AS acl_user,
       (SELECT COUNT(*) FROM KPI_ACL_TARGET_T   WHERE USERNAME = 'user') AS acl_target,
       (SELECT COUNT(*) FROM KPI_PIC_REQUEST_T  WHERE USERNAME = 'user') AS pengajuan,
       (SELECT COUNT(*) FROM app_user_role ur
          JOIN app_user u ON u.user_id = ur.user_id
         WHERE u.username = 'user')                                      AS user_role
  FROM dual;

-- Dokumen yang pernah diunggah akun demo (kalau ada, hapus lewat aplikasi)
SELECT DOC_ID, KPI_YEAR, TARGET_NAME, PERIOD_LABEL, DOC_NAME, STATUS
  FROM KPI_DOC_T
 WHERE UPDATED_BY = 'user' OR CREATED_BY = 'user'
 ORDER BY DOC_ID;
