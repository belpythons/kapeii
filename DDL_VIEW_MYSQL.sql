CREATE OR REPLACE VIEW APP_PERSON AS
SELECT 
  empl_id,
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
FROM ellora.tbl_person;

CREATE OR REPLACE VIEW APP_FILE_VIEW AS
SELECT 
  file_id,
  ref_id,
  file_name,
  file_type,
  file_size,
  ROUND(file_size / 1024, 2) AS file_size_kb
FROM app_file;

CREATE OR REPLACE VIEW APP_MAIL_VIEW AS
SELECT 
  mail_id,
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
FROM app_mail;

CREATE OR REPLACE VIEW APP_MAIL_QUEUE_VIEW AS
SELECT 
  mail_id,
  mail_to,
  mail_cc,
  mail_bcc,
  mail_subject,
  mail_body,
  error_msg,
  retry,
  max_attempt,
  any_key,
  submit_date,
  mail_sent,
  status,
  status_desc
FROM app_mail_view
WHERE status IN ('N', 'R')
ORDER BY submit_date;

CREATE OR REPLACE VIEW APP_MENU_LVL_VIEW AS
WITH RECURSIVE menu_tree (menu_id, menu_lvl) AS (
  SELECT menu_id, 1 AS menu_lvl
  FROM app_menu
  WHERE parent_menu_id IS NULL
  UNION ALL
  SELECT m.menu_id, mt.menu_lvl + 1 AS menu_lvl
  FROM app_menu m
  INNER JOIN menu_tree mt ON m.parent_menu_id = mt.menu_id
)
SELECT menu_id, menu_lvl FROM menu_tree;

CREATE OR REPLACE VIEW APP_MENU_VIEW AS
SELECT 
  g.user_id,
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
FROM app_menu m
JOIN app_menu_lvl_view lv ON lv.menu_id = m.menu_id
JOIN (
  SELECT DISTINCT ur.user_id, rm.menu_id
  FROM app_user_role ur
  JOIN app_role_menu rm ON rm.role_id = ur.role_id
  JOIN app_role r ON r.role_id = ur.role_id AND r.active_flag = 'Y'
) g ON g.menu_id = m.menu_id
LEFT JOIN app_page p ON p.page_id = m.page_id
WHERE m.active_flag = 'Y';

CREATE OR REPLACE VIEW APP_ROLE_MENU_VIEW AS
SELECT 
  r.role_id,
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
FROM app_role r
CROSS JOIN app_menu m
JOIN app_menu_lvl_view lv ON lv.menu_id = m.menu_id
LEFT JOIN app_page p ON p.page_id = m.page_id
LEFT JOIN app_role_menu rm ON rm.role_id = r.role_id AND rm.menu_id = m.menu_id
LEFT JOIN app_role_page rp ON rp.role_id = r.role_id AND rp.page_id = m.page_id;
