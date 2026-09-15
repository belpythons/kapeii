-- ============================================================================
-- 90_check_pic_idempotent.sql — READ-ONLY. Invarian yang harus selalu benar
-- setelah fitur persetujuan PIC dipakai. Jalankan kapan saja; tidak mengubah
-- apa pun. Setiap query HARUS mengembalikan 0 baris / nilai 0.
--
-- Sisi SQL dari approve() tidak bisa diuji tanpa Oracle (SELECT ... FROM dual,
-- NOT EXISTS, SYSDATE), jadi pemeriksaannya berupa invarian di sini.
-- Sisi logikanya diuji terpisah:
--   java -ea -cp boot/target/classes com.badaklng.kpi.service.KpiPicRequestSelfCheck
-- ============================================================================

-- 1. Tidak boleh ada baris ACL ganda untuk (user, tahun, target).
--    Inilah yang dilanggar pola "nonaktifkan lalu INSERT" milik
--    KpiDao.upsertPic (ORA-00001). approve() memakai UPDATE-lalu-INSERT.
--    Harus: 0 baris.
SELECT USERNAME, KPI_YEAR, TARGET_NAME, COUNT(*) AS jumlah
  FROM KPI_ACL_TARGET_T
 GROUP BY USERNAME, KPI_YEAR, TARGET_NAME
HAVING COUNT(*) > 1;

-- 2. Setiap pengajuan APPROVED harus punya hak di SETIAP tahun yang memiliki
--    target itu — aturan "berlaku semua tahun". Harus: 0 baris.
SELECT r.REQ_ID, r.USERNAME, d.TARGET_NAME,
       (SELECT COUNT(DISTINCT t.KPI_YEAR) FROM KPI_TARGET_T t
         WHERE t.TARGET_NAME = d.TARGET_NAME AND t.ACTIVE = 'Y')          AS tahun_tersedia,
       (SELECT COUNT(*) FROM KPI_ACL_TARGET_T a
         WHERE a.USERNAME = r.USERNAME AND a.TARGET_NAME = d.TARGET_NAME
           AND a.ACTIVE = 'Y')                                            AS tahun_diberikan
  FROM KPI_PIC_REQUEST_T r
  JOIN KPI_PIC_REQUEST_D_T d ON d.REQ_ID = r.REQ_ID AND d.SELECTED = 'Y'
 WHERE r.STATUS = 'APPROVED'
   AND (SELECT COUNT(DISTINCT t.KPI_YEAR) FROM KPI_TARGET_T t
         WHERE t.TARGET_NAME = d.TARGET_NAME AND t.ACTIVE = 'Y')
     <> (SELECT COUNT(*) FROM KPI_ACL_TARGET_T a
          WHERE a.USERNAME = r.USERNAME AND a.TARGET_NAME = d.TARGET_NAME
            AND a.ACTIVE = 'Y');

-- 3. Target yang di-uncheck admin (SELECTED='N') tidak boleh mendapat hak
--    dari pengajuan itu. Harus: 0 baris.
--    (Bisa saja muncul bila user punya pengajuan LAIN yang menyetujui target
--    yang sama — periksa manual bila query ini mengembalikan baris.)
SELECT r.REQ_ID, r.USERNAME, d.TARGET_NAME
  FROM KPI_PIC_REQUEST_T r
  JOIN KPI_PIC_REQUEST_D_T d ON d.REQ_ID = r.REQ_ID AND d.SELECTED = 'N'
 WHERE r.STATUS = 'APPROVED'
   AND EXISTS (SELECT 1 FROM KPI_ACL_TARGET_T a
                WHERE a.USERNAME = r.USERNAME AND a.TARGET_NAME = d.TARGET_NAME
                  AND a.ACTIVE = 'Y')
   AND NOT EXISTS (SELECT 1 FROM KPI_PIC_REQUEST_T r2
                     JOIN KPI_PIC_REQUEST_D_T d2 ON d2.REQ_ID = r2.REQ_ID
                    WHERE r2.USERNAME = r.USERNAME AND r2.STATUS = 'APPROVED'
                      AND d2.SELECTED = 'Y' AND d2.TARGET_NAME = d.TARGET_NAME);

-- 4. Setiap PIC di KPI_ACL_TARGET_T harus punya baris induk di KPI_ACL_USER_T.
--    FK KPI_ACL_TGT_FK_USER menegakkannya, tapi query ini menangkap keadaan
--    aneh bila FK pernah di-disable. Harus: 0 baris.
SELECT DISTINCT a.USERNAME
  FROM KPI_ACL_TARGET_T a
 WHERE NOT EXISTS (SELECT 1 FROM KPI_ACL_USER_T u WHERE u.USERNAME = a.USERNAME);

-- 5. Satu user tidak boleh punya lebih dari satu pengajuan PENDING.
--    Harus: 0 baris.
SELECT USERNAME, COUNT(*) AS pending
  FROM KPI_PIC_REQUEST_T
 WHERE STATUS = 'PENDING'
 GROUP BY USERNAME
HAVING COUNT(*) > 1;

-- 6. Penanggungan PIC hasil rollover tahun (KpiYearRolloverJob, CREATED_BY
--    'SCHEDULER') harus selalu punya pasangan target di KPI_TARGET_T pada
--    tahun yang sama -- FK KPI_ACL_TGT_FK_TARGET menegakkannya, query ini
--    menangkap keadaan aneh bila FK pernah di-disable. Harus: 0 baris.
SELECT a.USERNAME, a.KPI_YEAR, a.TARGET_NAME
  FROM KPI_ACL_TARGET_T a
 WHERE a.CREATED_BY = 'SCHEDULER'
   AND NOT EXISTS (SELECT 1 FROM KPI_TARGET_T t
                    WHERE t.KPI_YEAR = a.KPI_YEAR AND t.TARGET_NAME = a.TARGET_NAME);
