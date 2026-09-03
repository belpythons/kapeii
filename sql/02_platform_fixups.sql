-- ============================================================================
-- 02_platform_fixups.sql — selaraskan schema lama dengan entity platform 1.2.2.
--
-- (a) app_user.user_id / app_user_role.user_id adalah VARCHAR2(32), sedangkan
--     platform AppUser meng-generate UUID 36 karakter di @PrePersist.
--     Tanpa pelebaran ini, SETIAP pembuatan user baru gagal ORA-12899 —
--     termasuk auto-provisioning user LDAP saat login pertama.
--     Melebarkan kolom aman: tidak ada FK, baris lama (32 char) tetap valid.
--
-- (b) SEQ_APP_PAGE / SEQ_APP_MENU / SEQ_APP_ROLE masih di angka 1 padahal
--     baris seed sudah memakai id sampai 18 / 13 / 3 (dimasukkan dengan id
--     eksplisit). NEXTVAL pertama dari UI admin akan bentrok. Di-set ulang
--     mulai 200 agar tidak pernah beririsan dengan rentang seed platform
--     maupun halaman KPI yang didaftarkan 04_kpi_pages_menu.sql (100-an).
-- ============================================================================
SET DEFINE OFF

ALTER TABLE app_user      MODIFY (user_id VARCHAR2(36));
ALTER TABLE app_user_role MODIFY (user_id VARCHAR2(36));

DECLARE
  PROCEDURE recreate_seq(p_seq VARCHAR2, p_start NUMBER) IS
  BEGIN
    BEGIN
      EXECUTE IMMEDIATE 'DROP SEQUENCE ' || p_seq;
    EXCEPTION WHEN OTHERS THEN
      IF SQLCODE != -2289 THEN RAISE; END IF;   -- -2289 = sequence does not exist
    END;
    EXECUTE IMMEDIATE 'CREATE SEQUENCE ' || p_seq
                      || ' START WITH ' || p_start || ' INCREMENT BY 1 NOCACHE NOCYCLE';
  END;
BEGIN
  recreate_seq('SEQ_APP_PAGE', 200);
  recreate_seq('SEQ_APP_MENU', 200);
  recreate_seq('SEQ_APP_ROLE', 200);
END;
/

COMMIT;
