-- verify_schema.sql — verifikasi skema KPI Portal terhadap Oracle (DDL 01-05)
-- Jalankan: sqlplus KPI/KPI_PASS@10.10.1.187:1521/KPI < verify_schema.sql
-- (atau melalui tool DBA). Semua baris harus menampilkan hasil yang sesuai.

SET PAGESIZE 100
SET LINESIZE 200
SET FEEDBACK OFF

PROMPT ==========================================================
PROMPT 1) SEQUENCE
PROMPT ==========================================================
SELECT sequence_name, last_number FROM user_sequences
 WHERE sequence_name IN ('SEQ_KPI_DOC','SEQ_KPI_HISTORY','SEQ_KPI_AUDIT_LOG')
 ORDER BY sequence_name;

PROMPT
PROMPT ==========================================================
PROMPT 2) TABEL (harus 4 baris)
PROMPT ==========================================================
SELECT table_name, num_rows FROM user_tables
 WHERE table_name IN ('KPI_DOC_T','KPI_HISTORY_T','KPI_AUDIT_LOG_T','KPI_TARGET_T','KPI_ACL_USER_T','KPI_ACL_T')
 ORDER BY table_name;

PROMPT
PROMPT ==========================================================
PROMPT 3) KOLOM KUNCI KPI_DOC_T
PROMPT ==========================================================
SELECT column_name, data_type, nullable FROM user_tab_columns
 WHERE table_name = 'KPI_DOC_T' AND column_name IN ('DOC_ID','KPI_YEAR','TARGET_NAME','PERIOD_INDEX','PERIOD_LABEL','DOC_NAME','CONTENT_TYPE','DOC_SIZE','DOC_SHA256','STATUS')
 ORDER BY column_id;

PROMPT
PROMPT ==========================================================
PROMPT 4) TARGET SEED (KPI_TARGET_T) — harus 44 baris
PROMPT ==========================================================
SELECT COUNT(*) AS target_count FROM KPI_TARGET_T;

PROMPT
PROMPT ==========================================================
PROMPT 5) ACL SEED (KPI_ACL_USER_T) — harus 22 baris; user aktif
PROMPT ==========================================================
SELECT COUNT(*) AS user_count FROM KPI_ACL_USER_T;
SELECT username, is_admin, status FROM KPI_ACL_USER_T ORDER BY username;

PROMPT
PROMPT ==========================================================
PROMPT 6) GRANT (KPI_ACL_T) — harus 95 baris
PROMPT ==========================================================
SELECT COUNT(*) AS grant_count FROM KPI_ACL_T;

PROMPT
PROMPT ==========================================================
PROMPT 7) KONSTRAIN + INDEX
PROMPT ==========================================================
SELECT constraint_name, constraint_type, table_name, status
 FROM user_constraints
 WHERE table_name IN ('KPI_DOC_T','KPI_HISTORY_T','KPI_AUDIT_LOG_T','KPI_TARGET_T','KPI_ACL_USER_T','KPI_ACL_T')
   AND constraint_type IN ('P','U')
 ORDER BY table_name, constraint_name;

PROMPT
PROMPT ==========================================================
PROMPT 8) AUDIT LOG — wajib terisi setelah aktivitas
PROMPT ==========================================================
SELECT COUNT(*) AS audit_count FROM KPI_AUDIT_LOG_T;

PROMPT
PROMPT ==========================================================
PROMPT 9) BARIS UPLOAD — wajib terisi setelah upload
PROMPT ==========================================================
SELECT COUNT(*) AS doc_count FROM KPI_DOC_T;
