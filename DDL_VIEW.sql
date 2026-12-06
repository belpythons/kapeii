SET DEFINE OFF

CREATE OR REPLACE FORCE EDITIONABLE VIEW APP_PERSON
  (EMPL_ID, EMPL_NAME, DEPT, SECTION, POS_ID, POS_TITLE, IS_ACTIVE, SECTION_ID,
   DEPT_ID, EMAIL, SUPERIOR_POS_ID, START_DATE, END_DATE, IS_EXTENSION) AS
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

CREATE OR REPLACE FORCE EDITIONABLE VIEW APP_FILE_VIEW
  (FILE_ID, REF_ID, FILE_NAME, FILE_TYPE, FILE_SIZE, FILE_SIZE_KB) AS
  SELECT file_id,
       ref_id,
       file_name,
       file_type,
       file_size,
       ROUND(file_size / 1024, 2) AS file_size_kb
FROM   app_file
;

CREATE OR REPLACE FORCE EDITIONABLE VIEW APP_MAIL_VIEW
  (MAIL_ID, MAIL_TO, MAIL_CC, MAIL_BCC, MAIL_SUBJECT, MAIL_BODY, ERROR_MSG,
   RETRY, MAX_ATTEMPT, ANY_KEY, SUBMIT_DATE, MAIL_SENT, STATUS, STATUS_DESC) AS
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

CREATE OR REPLACE FORCE EDITIONABLE VIEW APP_MAIL_QUEUE_VIEW
  (MAIL_ID, MAIL_TO, MAIL_CC, MAIL_BCC, MAIL_SUBJECT, MAIL_BODY, ERROR_MSG,
   RETRY, MAX_ATTEMPT, ANY_KEY, SUBMIT_DATE, MAIL_SENT, STATUS, STATUS_DESC) AS
  SELECT MAIL_ID,MAIL_TO,MAIL_CC,MAIL_BCC,MAIL_SUBJECT,MAIL_BODY,ERROR_MSG,RETRY,MAX_ATTEMPT,ANY_KEY,SUBMIT_DATE,MAIL_SENT,STATUS,STATUS_DESC
FROM   app_mail_view
WHERE  status IN ('N', 'R')
ORDER  BY submit_date
;

CREATE OR REPLACE FORCE EDITIONABLE VIEW APP_MENU_LVL_VIEW (MENU_ID, MENU_LVL) AS
  SELECT menu_id,
       LEVEL AS menu_lvl
FROM   app_menu
START WITH parent_menu_id IS NULL
CONNECT BY PRIOR menu_id = parent_menu_id
;

CREATE OR REPLACE FORCE EDITIONABLE VIEW APP_MENU_VIEW
  (USER_ID, MENU_ID, MENU_NAME, MENU_ORDER, MENU_ICON, MENU_LVL, MENU_PARENT,
   PAGE_ID, PAGE_NAME, MENU_URL, CREATED_BY, CREATED_DATE, UPDATED_BY, UPDATED_DATE) AS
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

CREATE OR REPLACE FORCE EDITIONABLE VIEW APP_ROLE_MENU_VIEW
  (ROLE_ID, ROLE_NAME, MENU_ID, MENU_NAME, MENU_PARENT, MENU_ORDER, MENU_LVL,
   MENU_ICON, PAGE_ID, PAGE_NAME, MENU_URL, ACTIVE_FLAG, IS_SHOWED, ACCESS_CODE) AS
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
