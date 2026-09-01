# Page Actions

How to use the platform's per-page action grants (`READ`, `CREATE`, `UPDATE`,
`DELETE`, `ADD`, `REMOVE`, `SUBMIT`, plus any custom codes you add) to gate
buttons in templates, JavaScript-rendered components like DataTables, and the
server endpoints they target.

---

## Background

The platform exposes a `${pageActions}` model attribute on every authenticated
view via `GlobalModelAttributes`. It's a `Map<String, Set<String>>` keyed by
page URL (e.g. `/admin/user`), where the value is the set of action codes the
current user has been granted on that page. Action codes themselves live in
`app_cat` under `cat_type='PAGE_ACTION'`, so adding a new one is data-only.

## Gating buttons in Thymeleaf templates

Thymeleaf-rendered buttons gate themselves directly:

```html
<a th:if="${pageActions['/admin/user'] != null
       and pageActions['/admin/user'].contains('CREATE')}"
   th:href="@{/admin/user/new}" class="btn btn-success">New User</a>
```

## Gating buttons in JavaScript

Sometimes buttons are produced by **JavaScript at runtime** — most commonly
in DataTables column `render` callbacks (server-side or client-side
processing), Bootstrap toolbars built in JS, or any per-row action column.
Those don't see `${pageActions}` directly. Three patterns to bridge it.

### Pattern 1 — inline as a JS variable per page (recommended for DataTables)

Inject the slice for the current page into a `<script th:inline="javascript">`
block. Thymeleaf serializes a `Set<String>` as a JS array natively:

```html
<script th:inline="javascript">
    // Defaults to [] when the user has no grants on this page
    var pageActions = /*[[${pageActions['/admin/user']} ?: {}]]*/ [];
    function hasAction(code) { return pageActions.indexOf(code) !== -1; }
</script>
```

Then use it in a DataTables column `render`:

```js
$('#userTable').DataTable({
    ajax: '/myapps/admin/user/data',
    columns: [
        { data: 'username' },
        { data: 'fullName' },
        // ... other columns ...
        {
            data: null,
            orderable: false,
            className: 'col-actions',
            render: function (data, type, row) {
                var html = '';
                if (hasAction('UPDATE')) {
                    html += '<a class="btn btn-sm btn-outline-primary me-1" '
                          + 'href="/myapps/admin/user/' + row.userId + '/edit">'
                          + '<i class="bi bi-pencil"></i></a>';
                }
                if (hasAction('DELETE')) {
                    html += '<button class="btn btn-sm btn-outline-danger" '
                          + 'data-id="' + row.userId + '" '
                          + 'onclick="confirmDelete(this)">'
                          + '<i class="bi bi-trash"></i></button>';
                }
                return html;
            }
        }
    ]
});
```

To hide the entire actions column when no action is granted on it, add a
`columnDefs` entry:

```js
columnDefs: [{
    targets: -1,
    visible: hasAction('UPDATE') || hasAction('DELETE')
}]
```

### Pattern 2 — `data-*` attribute on the container

Use this when the JavaScript lives in a shared static file (e.g. `app.js`),
not in the template — you can't put a `th:inline` block there.

In the template:

```html
<table id="userTable"
       th:attr="data-actions=${#strings.listJoin(
           pageActions['/admin/user'] ?: {}, ',')}">
    <!-- ... -->
</table>
```

In your shared JS:

```js
var codes = ($('#userTable').data('actions') || '').split(',');
function hasAction(code) { return codes.indexOf(code) !== -1; }
```

### Pattern 3 — global `window.pageActions`

Use this when many pages have JS that needs to check actions — declare it once
in the layout and consume it everywhere:

In `layout/base.html` (or wherever your layout's head/scripts live):

```html
<script th:inline="javascript">
    window.pageActions = /*[[${pageActions}]]*/ {};
    window.hasAction = function (url, code) {
        var set = window.pageActions[url];
        return set && set.indexOf(code) !== -1;
    };
</script>
```

Anywhere in JS afterwards:

```js
if (hasAction('/admin/user', 'DELETE')) { /* ... */ }
```

Tradeoff: dumps every URL/action your user has access to into every page's
HTML. Size is fine (kilobytes), but it's identifying information about the
user's permissions — don't surface it on pages that mix authenticated and
anonymous traffic (e.g. the login page).

---

## Important: JS gates are cosmetic

The patterns above only hide UI elements. **The server still has to enforce
the same rule** — otherwise a user can craft the request by URL.

Platform provides `PageAccessGuard.requireAction(pageUrl, actionCode)` for
that purpose. Call it on every state-changing endpoint:

```java
@PostMapping("/save")
public String save(@ModelAttribute("user") AppUserForm form, RedirectAttributes ra) {
    pageAccessGuard.requireAction(AppUserForm.FORM_URL, "SUBMIT");
    userService.save(form.toEntity(), form.getRoleIds());
    // ...
}

@PostMapping("/{id}/delete")
public String delete(@PathVariable String id, RedirectAttributes ra) {
    pageAccessGuard.requireAction(AppUserForm.LIST_URL, "DELETE");
    userService.delete(id);
    // ...
}
```

A user without the grant gets `AccessDeniedException` (HTTP 403) regardless of
whether the button was hidden in their browser.

---

## Gotcha: don't mix server-rendered and JS-rendered action cells

If you Thymeleaf-render the actions column on first load and then DataTables
re-renders it (e.g. after a sort, page change, or search), the rerendered
cell will be missing the `th:if` gating because the row data doesn't carry
that information.

**Fix:** render the actions column entirely from the DataTable `render`
function (Pattern 1 above) — don't rely on the initial server-side HTML for
that column. Then `hasAction(...)` is the single source of truth and the
column behaves identically across initial load, refilter, repaginate, and
re-fetch.

---

## Adding a new action code

The action codes are data, not code — adding one does not require a code
change in platform.

1. Insert into the `PAGE_ACTION` catalog (Oracle) or `app_cat` (H2 dev seed):

   ```sql
   INSERT INTO app_cat (cat_type, cat_value, cat_label, is_active, order_by)
   VALUES ('PAGE_ACTION', 'EXPORT', 'Export', 'Y', 80);
   ```

2. Open **Role Management** for any role that needs the new action — the new
   `Export` checkbox column appears automatically in the Pages & Actions grid
   (it's driven by `${appCats['PAGE_ACTION']}`). Tick it for the relevant
   pages and save.

3. Gate the corresponding button in your template / JS / controller:

   ```html
   <button th:if="${pageActions['/admin/report'] != null
                and pageActions['/admin/report'].contains('EXPORT')}"
           class="btn btn-outline-secondary"
           th:onclick="@{/admin/report/export}">Export</button>
   ```

   ```java
   @PostMapping("/export")
   public ResponseEntity<byte[]> export(...) {
       pageAccessGuard.requireAction("/admin/report", "EXPORT");
       // ...
   }
   ```

No DDL change. No new column. The `app_role_page.action_code` column is a
comma-joined string, so additional codes are just additional comma-separated
tokens in existing rows.
