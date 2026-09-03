-- Cadangan DDL view kpi@ELLDEV sebelum sinkronisasi.
-- View TIDAK di-drop oleh SyncElldev; berkas ini jaring pengaman saja.

CREATE OR REPLACE FORCE EDITIONABLE VIEW "KPI"."APP_EMP_INFO_VIEW" ("EMPLID", "PTM_ID", "NAME_DISPLAY", "DEPTID", "DEPT_DESC", "PB_SECTION", "SECTION_DESC", "POSITION_NBR", "POSITION_DESC", "POSITION_ENTRY_DT", "POS_REPORT_TO", "POS_REPORT_TO_DESC", "NAME_REPORT_TO", "SAL_GRADE", "SAL_GRADE_ALPHA", "SAL_GRADE_DT", "PB_PTM_SAL_GRADE", "JOBCODE", "JOB_GRADE", "JOB_GRADE_DT", "HIRE_DT", "SERVICE_DT", "PROFESIONAL_EXPERIENCE_DT", "HIRE_DT_PANJAR_PAP", "HIRE_DT_PAP", "BIRTHDATE", "BIRTH_CITY_CD", "BIRTH_CITY_DESC", "BIRTH_STATE_CD", "BIRTH_STATE_DESC", "MPP_DATE", "GENDER_DESC", "PAY_GROUP", "TAX_MARITAL_STS", "MAR_STATUS_DT", "HIGHEST_EDUC_LVL", "FARTHEST_CITY", "RELIGION_DESC", "PB_ETHNIC_GROUP", "BLOOD_TYPE", "PHONE_HOME", "PHONE_OFFICE", "PHONE_HP", "PER_ORG", "PB_EMP_CATEGORY", "EMP_CATEGORY", "LOCATION", "PB_SUB_LOCATION", "SUB_LOC", "SHIFT", "SHIFT_DESC", "UNION_CD", "HOUSING_TYPE", "ADDRESS", "ADDRESS_LONG", "CITY", "STATE", "POSTAL", "EMAIL", "EKI1", "EKI1_CATEGORY", "EKI2", "EKI2_CATEGORY", "EKI3", "EKI3_CATEGORY", "EKI4", "EKI4_CATEGORY", "EKI5", "EKI5_CATEGORY", "SPOUSE_NM", "SPOUSE_BIRTH_CITY_CD", "SPOUSE_BIRTH_CITY_DESC", "SPOUSE_BIRTH_STATE_CD", "SPOUSE_BIRTH_STATE_DESC", "HIGHEST_EDUC_DESC", "JPM_PROFILE_ID", "EDUCATION", "NPWP", "PB_UPK", "UPOKPS", "PASSPORT_NO", "PASSPORT_EXP", "PASSPORT_CITY", "EMPLID_REPORT_TO", "EDUC_CD", "EDUC_SHORT", "EDUC_JURUSAN", "EDUC_NAME", "EDUC_CITY", "EFFDT_JOB_DATA", "ACTION", "ACTION_DESC", "REASON", "REASON_DESC", "EMP_STATUS", "EMP_STATUS_DESC", "PAYROLL_STATUS", "COST_CENTER", "ORG_MAR_STS", "SPOUSE_BIRTHDATE", "EMPLOYEE_ID_ZP", "KTP", "SCHEDULE_ID", "ROSTER_ID", "JOB_FAMILY", "JOB_FAM_DESC", "STATE_DESC", "ADDRESS_COUNTRY_CD", "TKI", "PBA", "EDUC_LULUS") AS 
  SELECT
       emplid, ptm_id, name_display, deptid,
       dept_desc, TRIM(pb_section) AS pb_section, TRIM(section_desc) AS section_desc, position_nbr,
       position_desc, position_entry_dt, pos_report_to, pos_report_to_desc,
       name_report_to, sal_grade, sal_grade_alpha, sal_grade_dt,
       pb_ptm_sal_grade, jobcode, job_grade, job_grade_dt,
       hire_dt, service_dt, profesional_experience_dt, hire_dt_panjar_pap,
       hire_dt_pap, birthdate, birth_city_cd, birth_city_desc,
       birth_state_cd, birth_state_desc, mpp_date, gender_desc,
       pay_group, tax_marital_sts, mar_status_dt, highest_educ_lvl,
       farthest_city, religion_desc, pb_ethnic_group, blood_type,
       phone_home, phone_office, phone_hp, per_org,
       pb_emp_category, emp_category, location, pb_sub_location,
       sub_loc, shift, shift_desc, union_cd,
       housing_type, address, address_long, city,
       state, postal, email, eki1,
       eki1_category, eki2, eki2_category, eki3,
       eki3_category, eki4, eki4_category, eki5,
       eki5_category, spouse_nm, spouse_birth_city_cd, spouse_birth_city_desc,
       spouse_birth_state_cd, spouse_birth_state_desc, highest_educ_desc, jpm_profile_id,
       education, npwp, pb_upk, upokps,
       passport_no, passport_exp, passport_city, emplid_report_to,
       educ_cd, educ_short, educ_jurusan, educ_name,
       educ_city, effdt_job_data, action, action_desc,
       reason, reason_desc, emp_status, emp_status_desc,
       payroll_status, cost_center, org_mar_sts, spouse_birthdate,
       employee_id_zp, ktp, schedule_id, roster_id,
       job_family, job_fam_desc, state_desc, address_country_cd,
       tki, pba, educ_lulus
FROM   ellora.ps_bx_emp_info_detail
WHERE  emp_status = 'A'
AND    deptid <> 'XXXXXX'
;

CREATE OR REPLACE FORCE EDITIONABLE VIEW "KPI"."APP_EMP_LKP_VIEW" ("EMPLID", "NAME_DISPLAY", "DEPT_ID", "DEPT_DESC", "SECTION_ID", "SECTION_DESC", "POSITION_NBR", "POSITION_DESC", "POS_REPORT_TO", "POS_REPORT_TO_DESC", "NAME_REPORT_TO", "EMAIL", "EMPLID_REPORT_TO", "EMP_STATUS", "EMP_STATUS_DESC", "COST_CENTER", "IS_PTB", "IS_EXTENSION") AS 
  SELECT pers.empl_id                    AS emplid,
       pers.empl_name                  AS name_display,
       pers.dept_id,
       pers.dept                       AS dept_desc,
       pers.section_id,
       pers.section                    AS section_desc,
       TRIM(pers.pos_id)               AS position_nbr,
       TRIM(pers.pos_title)            AS position_desc,
       TRIM(pers.superior_pos_id)      AS pos_report_to,
       CAST(NULL AS VARCHAR2(100))     AS pos_report_to_desc,
       CAST(NULL AS VARCHAR2(100))     AS name_report_to,
       pers.email,
       CAST(NULL AS VARCHAR2(20))      AS emplid_report_to,
       'A'                             AS emp_status,
       'ACTIVE'                        AS emp_status_desc,
       CAST(NULL AS VARCHAR2(50))      AS cost_center,
       CASE WHEN pers.empl_id LIKE '1%' THEN 1 ELSE 0 END AS is_ptb,
       pers.is_extension
FROM   ellora.tbl_person pers
WHERE  pers.is_active = 1
UNION ALL
SELECT 'ADMIN', 'SYSTEM ADMINISTRATOR', 'E00000', 'BUSINESS SUPPORT',
       'E03000', 'INFORMATION TECHNOLOGY', 'E03ADM', 'IT ADMINISTRATOR',
       'E03000', 'MANAGER, INFORMATION TECH', NULL, 'admin@badaklng.com',
       NULL, 'A', 'ACTIVE', NULL, 0, 1
FROM   dual
;

CREATE OR REPLACE FORCE EDITIONABLE VIEW "KPI"."APP_FILE_VIEW" ("FILE_ID", "REF_ID", "FILE_NAME", "FILE_TYPE", "FILE_SIZE", "FILE_SIZE_KB") AS 
  SELECT file_id,
       ref_id,
       file_name,
       file_type,
       file_size,
       ROUND(file_size / 1024, 2) AS file_size_kb
FROM   app_file
;

CREATE OR REPLACE FORCE EDITIONABLE VIEW "KPI"."APP_MAIL_QUEUE_VIEW" ("MAIL_ID", "MAIL_TO", "MAIL_CC", "MAIL_BCC", "MAIL_SUBJECT", "MAIL_BODY", "ERROR_MSG", "RETRY", "MAX_ATTEMPT", "ANY_KEY", "SUBMIT_DATE", "MAIL_SENT", "STATUS", "STATUS_DESC") AS 
  SELECT "MAIL_ID","MAIL_TO","MAIL_CC","MAIL_BCC","MAIL_SUBJECT","MAIL_BODY","ERROR_MSG","RETRY","MAX_ATTEMPT","ANY_KEY","SUBMIT_DATE","MAIL_SENT","STATUS","STATUS_DESC"
FROM   app_mail_view
WHERE  status IN ('N', 'R')
ORDER  BY submit_date
;

CREATE OR REPLACE FORCE EDITIONABLE VIEW "KPI"."APP_MAIL_VIEW" ("MAIL_ID", "MAIL_TO", "MAIL_CC", "MAIL_BCC", "MAIL_SUBJECT", "MAIL_BODY", "ERROR_MSG", "RETRY", "MAX_ATTEMPT", "ANY_KEY", "SUBMIT_DATE", "MAIL_SENT", "STATUS", "STATUS_DESC") AS 
  SELECT mail_id,
       mail_to,
       mail_cc,
       mail_bcc,
       mail_subject,
       mail_body,
       mail_error         AS error_msg,
       mail_retry         AS retry,
       3                  AS max_attempt,
       mail_key           AS any_key,
       created_date       AS submit_date,
       mail_sent,
       CASE
           WHEN mail_sent IS NOT NULL   THEN 'S'
           WHEN mail_retry >= 3         THEN 'F'
           WHEN mail_error IS NOT NULL  THEN 'R'
           ELSE 'N'
       END AS status,
       CASE
           WHEN mail_sent IS NOT NULL   THEN 'Sent'
           WHEN mail_retry >= 3         THEN 'Failed'
           WHEN mail_error IS NOT NULL  THEN 'Retrying'
           ELSE 'Pending'
       END AS status_desc
FROM   app_mail
;

CREATE OR REPLACE FORCE EDITIONABLE VIEW "KPI"."APP_MENU_LVL_VIEW" ("MENU_ID", "MENU_LVL") AS 
  SELECT menu_id,
       LEVEL AS menu_lvl
FROM   app_menu
START WITH parent_menu_id IS NULL
CONNECT BY PRIOR menu_id = parent_menu_id
;

CREATE OR REPLACE FORCE EDITIONABLE VIEW "KPI"."APP_MENU_VIEW" ("USER_ID", "MENU_ID", "MENU_NAME", "MENU_ORDER", "MENU_ICON", "MENU_LVL", "MENU_PARENT", "PAGE_ID", "PAGE_NAME", "MENU_URL", "CREATED_BY", "CREATED_DATE", "UPDATED_BY", "UPDATED_DATE") AS 
  SELECT g.user_id,
       m.menu_id,
       m.menu_name,
       m.menu_order,
       m.menu_icon,
       lv.menu_lvl,
       m.parent_menu_id      AS menu_parent,
       m.page_id,
       p.page_name,
       p.page_url            AS menu_url,
       m.created_by,
       m.created_date,
       m.updated_by,
       m.updated_date
FROM   app_menu m
       JOIN app_menu_lvl_view lv ON lv.menu_id = m.menu_id
       JOIN (SELECT DISTINCT ur.user_id,
                             rm.menu_id
             FROM   app_user_role ur
                    JOIN app_role_menu rm ON rm.role_id = ur.role_id
                    JOIN app_role      r  ON r.role_id  = ur.role_id
                                          AND r.active_flag = 'Y') g
            ON g.menu_id = m.menu_id
       LEFT JOIN app_page p ON p.page_id = m.page_id
WHERE  m.active_flag = 'Y'
;

CREATE OR REPLACE FORCE EDITIONABLE VIEW "KPI"."APP_ORGANIZATION" ("ORG_ID", "DESCRIPTION", "SUPERIOR_ORG_ID", "ORG_LEVEL", "IS_ACTIVE", "SHORT_DESC", "COST_CENTER") AS 
  SELECT org_id,
       description,
       superior_org_id,
       org_level,
       CASE WHEN active = 'Y' THEN 1 ELSE 0 END AS is_active,
       short_desc,
       cost_center
FROM   ellora.css_organization
;

CREATE OR REPLACE FORCE EDITIONABLE VIEW "KPI"."APP_PERSON" ("EMPL_ID", "EMPL_NAME", "DEPT", "SECTION", "POS_ID", "POS_TITLE", "IS_ACTIVE", "SECTION_ID", "DEPT_ID", "EMAIL", "SUPERIOR_POS_ID", "START_DATE", "END_DATE", "IS_EXTENSION") AS 
  SELECT empl_id,
       empl_name,
       dept,
       section,
       TRIM(pos_id)          AS pos_id,
       TRIM(pos_title)       AS pos_title,
       is_active,
       section_id,
       dept_id,
       email,
       TRIM(superior_pos_id) AS superior_pos_id,
       start_date,
       end_date,
       is_extension
FROM   ellora.tbl_person
;

CREATE OR REPLACE FORCE EDITIONABLE VIEW "KPI"."APP_POSITION_LIST_VIEW" ("POSITION_ID", "POS_TITLE", "SUPERIOR_ID", "EMPLOYEE_ID", "SURNAME", "BIRTH_PLACE", "BIRTH_DATE", "DEPARTMENT", "SECTION", "HIRE_DT", "SERV_DT", "PROF_SERV_DT", "ISASSISTANT", "PICTURE", "EMP_GRADE_CAT", "EMPLOYEE_ID_ZP", "EMPLID", "SUPID", "POSID") AS 
  SELECT position_id,
       pos_title,
       superior_id,
       employee_id,
       surname,
       birth_place,
       birth_date,
       department,
       section,
       hire_dt,
       serv_dt,
       prof_serv_dt,
       isassistant,
       picture,
       emp_grade_cat,
       employee_id_zp,
       emplid,
       supid,
       posid
FROM   ellora.tblposition_list
;

CREATE OR REPLACE FORCE EDITIONABLE VIEW "KPI"."APP_POSITION_LKP_VIEW" ("POSITION_ID", "POS_TITLE", "TOTAL_PERSON") AS 
  SELECT TRIM(position_id)     AS position_id,
       MAX(TRIM(pos_title))  AS pos_title,
       COUNT(position_id)    AS total_person
FROM   ellora.tblposition_list
WHERE  TRIM(employee_id) IS NOT NULL
GROUP  BY TRIM(position_id)
UNION ALL
SELECT 'XXXXXX', 'DUMMY POS', 0 FROM dual
;

CREATE OR REPLACE FORCE EDITIONABLE VIEW "KPI"."APP_POSITION_TMP_VIEW" ("POSITION_ID", "EMPLOYEE_ID", "START_DATE", "END_DATE", "POSID", "EMPID") AS 
  SELECT position_id,
       employee_id,
       start_date,
       end_date,
       posid,
       empid
FROM   ellora.tblposition_tmp
;

CREATE OR REPLACE FORCE EDITIONABLE VIEW "KPI"."APP_POSITION_VIEW" ("POS_ID", "POS_TITLE", "SUPERIOR_ID", "EMPL_ID", "EMPL_NAME", "DEPT_ID", "SECTION_ID", "DEPT_DESC", "SECTION_DESC", "EMPL_EMAIL", "PJS_EMPL_ID", "PJS_EMPL_NAME", "PJS_EMAIL", "START_DATE", "END_DATE", "HOLDER_EMPL_ID", "HOLDER_EMPL_NAME", "HOLDER_EMAIL") AS 
  SELECT dt.pos_id,
       TRIM(dt.pos_title)                  AS pos_title,
       dt.superior_id,
       dt.empl_id,
       dt.empl_name,
       dt.dept_id,
       dt.section_id,
       dt.dept_desc,
       dt.section_desc,
       dt.empl_email,
       dt.pjs_empl_id,
       dt.pjs_empl_name,
       dt.pjs_email,
       dt.start_date,
       dt.end_date,
       NVL(dt.pjs_empl_id,   dt.empl_id)    AS holder_empl_id,
       NVL(dt.pjs_empl_name, dt.empl_name)  AS holder_empl_name,
       NVL(dt.pjs_email,     dt.empl_email) AS holder_email
FROM   (SELECT mainpos.posid            AS pos_id,
               mainpos.pos_title,
               mainpos.superior_id,
               mainpos.employee_id      AS empl_id,
               pos1.name_display        AS empl_name,
               pos1.deptid              AS dept_id,
               TRIM(pos1.pb_section)    AS section_id,
               pos1.dept_desc,
               TRIM(pos1.section_desc)  AS section_desc,
               pos1.email               AS empl_email,
               tmppos.empid             AS pjs_empl_id,
               pos2.name_display        AS pjs_empl_name,
               pos2.email               AS pjs_email,
               tmppos.start_date,
               tmppos.end_date
        FROM   ellora.tblposition_list mainpos
               LEFT JOIN ellora.ps_bx_emp_info_detail pos1
                    ON mainpos.emplid = pos1.emplid
               LEFT JOIN ellora.tblposition_tmp tmppos
                    ON mainpos.posid = tmppos.posid
               LEFT JOIN ellora.ps_bx_emp_info_detail pos2
                    ON tmppos.empid = pos2.emplid) dt
;

CREATE OR REPLACE FORCE EDITIONABLE VIEW "KPI"."APP_ROLE_MENU_VIEW" ("ROLE_ID", "ROLE_NAME", "MENU_ID", "MENU_NAME", "MENU_PARENT", "MENU_ORDER", "MENU_LVL", "MENU_ICON", "PAGE_ID", "PAGE_NAME", "MENU_URL", "ACTIVE_FLAG", "IS_SHOWED", "ACCESS_CODE") AS 
  SELECT r.role_id,
       r.role_name,
       m.menu_id,
       m.menu_name,
       m.parent_menu_id  AS menu_parent,
       m.menu_order,
       lv.menu_lvl,
       m.menu_icon,
       m.page_id,
       p.page_name,
       p.page_url        AS menu_url,
       m.active_flag,
       CASE WHEN rm.role_id IS NULL THEN 0 ELSE 1 END AS is_showed,
       rp.action_code    AS access_code
FROM   app_role r
       CROSS JOIN app_menu m
       JOIN app_menu_lvl_view lv ON lv.menu_id = m.menu_id
       LEFT JOIN app_page      p  ON p.page_id  = m.page_id
       LEFT JOIN app_role_menu rm ON rm.role_id = r.role_id
                                  AND rm.menu_id = m.menu_id
       LEFT JOIN app_role_page rp ON rp.role_id = r.role_id
                                  AND rp.page_id = m.page_id
;

