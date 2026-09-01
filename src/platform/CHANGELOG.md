# Changelog

All notable changes to the platform library are recorded here.
Versions follow [SemVer](https://semver.org/): MAJOR.MINOR.PATCH.

## [1.2.0] — 2026-06-29

### Added
- `AppFile` entity (`app_file` table) for storing binary file attachments:
  `file_id` (UUID PK), `ref_id` (nullable back-reference), `file_name`,
  `file_type`, `file_data` (BLOB), `file_size` (BINARY_DOUBLE).
- `AppFileRepository` with `findByRefId()` and `JpaSpecificationExecutor`
  support. Consumer apps can extend it to add app-specific queries.
- DDL: `app_file` table and `idx_app_file_ref` index added to `01_ddl.sql`.

## [1.1.0] — 2026-05-03

### Added
- Per-page action grants on `app_role_page` via a comma-joined
  `action_code` column. Codes (`READ`, `CREATE`, `UPDATE`, `DELETE`, `ADD`,
  `REMOVE`, `SUBMIT`) are data-driven through the `PAGE_ACTION` catalog —
  add new ones without a schema change.
- `PageAccessGuard.requireAction(url, code)` and `hasAction(url, code)` for
  endpoint and template gating; existing `require(url)` is unchanged.
- `${pageActions}` model attribute exposed by `GlobalModelAttributes` —
  `Map<String, Set<String>>` keyed by page URL, used by Thymeleaf templates
  and JS render callbacks (e.g. DataTables) to gate buttons.
- Role form rebuilt as a per-page action checkbox grid driven by
  `appCats['PAGE_ACTION']`; new actions appear automatically.
- `CommonUtils` (in `com.badaklng.platform.util`) consolidating helpers that
  were duplicated across `AppLog`, `AppError`, and `AppMail` services:
  `hasText`, `parseDate`, `parseTime`, `parseDateTime`, `endOfDay`,
  `truncate`, `getClientIp`. Constants `FILTER_DATE_FORMAT`,
  `FILTER_TIME_FORMAT`, `FILTER_DATETIME_FORMAT`.
- Documentation: `docs/manuals/page_actions.md` and
  `docs/manuals/datatables_serverside.md`.

### Changed
- `app_role_page` PK is unchanged at `(role_id, page_id)`; `action_code`
  added as a non-PK `VARCHAR2(500) NOT NULL` column. Apps upgrading from
  1.0.0 must run a migration: `ALTER TABLE app_role_page ADD action_code
  VARCHAR2(500)` then backfill existing rows from the catalog and set
  `NOT NULL`.
- `SecurityConfig`'s public allowlist should include `/image/**` (previous
  `/images/**` was a typo). Apps that ship their own `SecurityConfig` are
  unaffected; the platform-default config in `skeleton` was updated.
- `AppLogService` / `AppErrorService` / `AppMailService` use
  `CommonUtils.*` instead of private helpers — no behavioral change for
  callers.

## [1.0.0] — 2026-05-02

### Added
- Initial extraction from `badaklng/skeleton` repo.
- Authentication: LOCAL (BCrypt) + LDAP (bind-only).
- System admin module: users, roles, pages, menus.
- Catalog (`AppCat`) and parameters (`AppParameter`) with cached lookup.
- Activity log (`AppLog`) with server-side DataTables.
- Error log (`AppError`) — captures every unhandled exception.
- Scheduled jobs (`AppJob` + Quartz) driven by `JOB_SCHEDULE` catalog.
- Scheduler Monitor page with start / stop (pause / resume).
- Mail queue (`AppMail`) with `MailJob` (every-minute drain), configurable
  via `MAIL_FROM` / `MAIL_SERVER` parameters.
- Admin notification mail for unhandled exceptions (`ADMIN_MAIL` parameter).
- Native job registration plumbing (`AppNativeJobRegistration`) so apps can
  add Quartz Job classes with one line of code.
- Thymeleaf base layout, Bootstrap 5, DataTables (server-side + responsive),
  SweetAlert2, Flatpickr (Indonesian locale), self-hosted FontAwesome.

### Notes
- Pre-extraction history lives under `com.badaklng.common.*` in the
  skeleton repository. The rename to `com.badaklng.platform.*` happened
  in the same commit as the extraction, so `git subtree split` could not
  preserve the line-by-line history. Use `git log` in the skeleton repo
  for archaeology.
