# DataTables — Server-Side Rendering with Filter Form

How to build a list page that runs **fully server-side** (the table never
holds the full dataset; every page / sort / search round-trips to the API)
and accepts **multi-column filters from a separate form** rather than the
DataTables built-in single-box search.

The platform already ships three controllers built on this pattern —
`AppLogController`, `AppErrorController`, `AppMailController`. Use them as
reference; this manual generalizes the same shape into a checklist you can
follow for any new module.

---

## Architecture

```
Browser
 ├── GET  /admin/<module>          ← Thymeleaf shell + filter form (no rows yet)
 │                                   └── inline JS initializes DataTable
 │                                       and wires the Search button
 └── POST /admin/<module>/data     ← AJAX, returns DataTableResponse JSON
        ↑
        └── Controller binds DataTables payload + filter fields into one
            <Module>Form, hands them to a Service that builds a JPA
            Specification, returns a Page<Entity>, controller maps to
            Map<String, Object> rows.
```

Why both `start/length/draw` AND filter fields end up on the same form: the
DataTable JS sends them in the *same* AJAX POST. Spring binds everything
into one `@ModelAttribute` if all the field names live on one class.

---

## Step 1 — DTO + form

The platform's `BaseForm` already carries the DataTables fields (`draw`,
`start`, `length`, `search`). Subclass it and add **only your filter
fields**. Keep them as `String` even for dates — parsing is the service's
job, and `String` makes blank values trivially detectable.

```java
package com.badaklng.<app>.model;

import com.badaklng.platform.model.BaseForm;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter @Setter @NoArgsConstructor
public final class InvoiceForm extends BaseForm {

    public static final String LIST_URL = "/admin/invoice";
    public static final String FORM_URL = "/admin/invoice/form";

    // Filter fields — one String per searchable column. Names must match
    // the JS `filterParams` keys in the template.
    private String invoiceNo;
    private String customer;
    private String status;
    private String issuedDateFrom;
    private String issuedDateTo;
    private String amountMin;
    private String amountMax;
}
```

The DataTables payload also includes `columns[N][...]` arrays, which Spring
tries to bind. Two ways to handle them:
- **Easiest**: don't sort/search via DataTables-built-in (set `ordering:false,
  searching:false` in the JS); ignore the `columns[]` payload entirely and
  delete it client-side (`delete d.columns;`).
- **If you do want column-level sorting**, accept a `List<DtColumn>` field
  on the form and read the requested order from `order[0][column]` /
  `order[0][dir]` (omitted from this manual to keep the example tight).

---

## Step 2 — Repository

Use Spring Data JPA's `JpaSpecificationExecutor` so you can compose
predicates dynamically per request:

```java
package com.badaklng.<app>.repository;

import com.badaklng.<app>.entity.Invoice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface InvoiceRepository extends
        JpaRepository<Invoice, Long>,
        JpaSpecificationExecutor<Invoice> { }
```

That's it — no `@Query`. The Specification we build in the service produces
the `WHERE` clause based on which filter fields are non-blank.

---

## Step 3 — Service: build a Specification

This is where the multi-column filter logic lives. One `if` per filter field
keeps it readable; combine with `cb.and(...)` at the end.

```java
package com.badaklng.<app>.service;

import com.badaklng.<app>.entity.Invoice;
import com.badaklng.<app>.model.InvoiceForm;
import com.badaklng.<app>.repository.InvoiceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

import javax.persistence.criteria.Predicate;
import java.math.BigDecimal;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;

@Service
@RequiredArgsConstructor
public class InvoiceService {

    private final InvoiceRepository repo;

    public long countTotal() { return repo.count(); }

    public Page<Invoice> findFiltered(InvoiceForm f, Pageable pageable) {
        return repo.findAll(buildSpec(f), pageable);
    }

    private Specification<Invoice> buildSpec(InvoiceForm f) {
        return (root, query, cb) -> {
            List<Predicate> ps = new ArrayList<>();

            if (hasText(f.getInvoiceNo())) {
                ps.add(cb.like(cb.lower(root.get("invoiceNo")),
                        "%" + f.getInvoiceNo().toLowerCase() + "%"));
            }
            if (hasText(f.getCustomer())) {
                ps.add(cb.like(cb.lower(root.get("customer").get("name")),
                        "%" + f.getCustomer().toLowerCase() + "%"));
            }
            if (hasText(f.getStatus())) {
                // exact match for enum-like fields
                ps.add(cb.equal(root.get("status"), f.getStatus()));
            }
            if (hasText(f.getIssuedDateFrom())) {
                Date from = parseDate(f.getIssuedDateFrom());
                if (from != null) ps.add(
                    cb.greaterThanOrEqualTo(root.get("issuedDate"), from));
            }
            if (hasText(f.getIssuedDateTo())) {
                Date to = parseDate(f.getIssuedDateTo());
                if (to != null) ps.add(
                    cb.lessThanOrEqualTo(root.get("issuedDate"), endOfDay(to)));
            }
            if (hasText(f.getAmountMin())) {
                ps.add(cb.greaterThanOrEqualTo(
                    root.get("amount"), new BigDecimal(f.getAmountMin())));
            }
            if (hasText(f.getAmountMax())) {
                ps.add(cb.lessThanOrEqualTo(
                    root.get("amount"), new BigDecimal(f.getAmountMax())));
            }
            return cb.and(ps.toArray(new Predicate[0]));
        };
    }

    private boolean hasText(String s) { return s != null && !s.trim().isEmpty(); }

    private Date parseDate(String s) {
        try { return new SimpleDateFormat("yyyy-MM-dd").parse(s); }
        catch (ParseException e) { return null; }
    }

    private Date endOfDay(Date d) {
        Calendar c = Calendar.getInstance();
        c.setTime(d);
        c.set(Calendar.HOUR_OF_DAY, 23);
        c.set(Calendar.MINUTE, 59);
        c.set(Calendar.SECOND, 59);
        return c.getTime();
    }
}
```

Notes:
- `cb.like(cb.lower(...), "%foo%")` is the canonical case-insensitive
  contains-search; works on Oracle and H2 alike.
- For joined fields (`root.get("customer").get("name")`), JPA generates the
  needed `JOIN`; no extra config.
- Date ranges: use `endOfDay(to)` so the user's selected end date is
  inclusive (otherwise `<= 2026-05-03 00:00` excludes anything created later
  that same day).
- Always test for blank — sending `WHERE invoiceNo LIKE '%%'` won't break,
  but it does push the database to scan needlessly when filters are unset.

---

## Step 4 — Controller

Two endpoints: a plain GET that returns the shell template, and a POST
that returns the JSON the DataTable consumes. Both go through
`PageAccessGuard`.

```java
package com.badaklng.<app>.controller;

import com.badaklng.platform.dto.DataTableResponse;
import com.badaklng.platform.security.PageAccessGuard;
import com.badaklng.<app>.entity.Invoice;
import com.badaklng.<app>.model.InvoiceForm;
import com.badaklng.<app>.service.InvoiceService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.text.SimpleDateFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Controller
@RequestMapping("/admin/invoice")
@RequiredArgsConstructor
public class InvoiceController {

    private final InvoiceService service;
    private final PageAccessGuard pageAccessGuard;

    @GetMapping
    public String list(Model model) {
        model.addAttribute("pageTitle",
            pageAccessGuard.require(InvoiceForm.LIST_URL));
        return "admin/invoice/list";
    }

    /**
     * DataTables AJAX endpoint. Spring binds DataTables payload + filter
     * fields into the same InvoiceForm because both share field names with
     * BaseForm + InvoiceForm.
     */
    @PostMapping("/data")
    @ResponseBody
    public DataTableResponse<Map<String, Object>> data(
            @ModelAttribute InvoiceForm form) {
        try {
            int pageSize = Math.max(form.getLength(), 1);
            int pageNum  = form.getStart() / pageSize;

            PageRequest pageable = PageRequest.of(
                pageNum, pageSize,
                Sort.by("issuedDate").descending());

            Page<Invoice> page = service.findFiltered(form, pageable);

            SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy");
            List<Map<String, Object>> rows = page.getContent().stream()
                .map(inv -> {
                    Map<String, Object> r = new LinkedHashMap<>();
                    r.put("invoiceId",  inv.getInvoiceId());
                    r.put("invoiceNo",  inv.getInvoiceNo());
                    r.put("customer",   inv.getCustomer().getName());
                    r.put("status",     inv.getStatus());
                    r.put("amount",     inv.getAmount());
                    r.put("issuedDate", inv.getIssuedDate() != null
                        ? sdf.format(inv.getIssuedDate()) : "");
                    return r;
                })
                .collect(Collectors.toList());

            return new DataTableResponse<>(
                form.getDraw(),
                service.countTotal(),     // unfiltered count for "Showing X of Y"
                page.getTotalElements(),  // filtered count
                rows);

        } catch (Exception e) {
            return DataTableResponse.error(form.getDraw(), e.getMessage());
        }
    }
}
```

Notes:
- Always wrap the body in `try/catch` and return `DataTableResponse.error(...)`
  — DataTables shows the message inline in the table instead of a generic
  "DataTables warning" alert.
- Build the row map from a fresh `LinkedHashMap` — never serialize the JPA
  entity directly. Lazy associations on the entity will trigger N+1 queries
  during JSON serialization, or worse, fail with `LazyInitializationException`
  outside the transaction.
- `recordsTotal` and `recordsFiltered` are different on purpose: the first
  is "rows in the table without any filter," the second is "rows that match
  the current filter." The DataTable footer uses both.

---

## Step 5 — Template (Thymeleaf)

Filter form on top, empty `<table>` shell underneath, init script at the
bottom. The browser sees an empty table on first paint; DataTables
immediately fires its initial AJAX, the server returns the first page.

```html
<!DOCTYPE html>
<html lang="en"
      xmlns:th="http://www.thymeleaf.org"
      xmlns:layout="http://www.ultraq.net.nz/thymeleaf/layout"
      layout:decorate="~{layout/base}">
<body>
<div layout:fragment="content">

    <!-- Filter form -->
    <div class="card shadow-sm mb-3">
        <div class="card-body pb-2">
            <div class="row g-2 align-items-end">
                <div class="col-md-2">
                    <label class="form-label form-label-sm mb-1">Invoice #</label>
                    <input type="text" id="f-invoiceNo"
                           class="form-control form-control-sm"/>
                </div>
                <div class="col-md-3">
                    <label class="form-label form-label-sm mb-1">Customer</label>
                    <input type="text" id="f-customer"
                           class="form-control form-control-sm"/>
                </div>
                <div class="col-md-2">
                    <label class="form-label form-label-sm mb-1">Status</label>
                    <select id="f-status" class="form-select form-select-sm">
                        <option value="">All</option>
                        <option th:each="opt : ${appCats['INVOICE_STATUS']}"
                                th:value="${opt.catValue}"
                                th:text="${opt.catLabel}"></option>
                    </select>
                </div>
                <div class="col-md-2">
                    <label class="form-label form-label-sm mb-1">Issued From</label>
                    <input type="date" id="f-dateFrom"
                           class="form-control form-control-sm"/>
                </div>
                <div class="col-md-2">
                    <label class="form-label form-label-sm mb-1">Issued To</label>
                    <input type="date" id="f-dateTo"
                           class="form-control form-control-sm"/>
                </div>
                <div class="col-md-1">
                    <button type="button" id="btnSearch"
                            class="btn btn-primary btn-sm w-100">
                        <i class="bi bi-search"></i>
                    </button>
                </div>
            </div>
            <div class="row g-2 mt-1">
                <div class="col-md-2">
                    <label class="form-label form-label-sm mb-1">Amount Min</label>
                    <input type="number" id="f-amountMin"
                           class="form-control form-control-sm" step="0.01"/>
                </div>
                <div class="col-md-2">
                    <label class="form-label form-label-sm mb-1">Amount Max</label>
                    <input type="number" id="f-amountMax"
                           class="form-control form-control-sm" step="0.01"/>
                </div>
                <div class="col-md-1">
                    <button type="button" id="btnReset"
                            class="btn btn-outline-secondary btn-sm w-100">
                        <i class="bi bi-x-lg"></i>
                    </button>
                </div>
            </div>
        </div>
    </div>

    <!-- Table shell -->
    <div class="card shadow-sm">
        <div class="card-body">
            <table id="invoiceTable" class="table table-hover table-sm w-100">
                <thead class="table-dark">
                    <tr>
                        <th style="width:50px">#</th>
                        <th>Invoice #</th>
                        <th>Customer</th>
                        <th>Status</th>
                        <th class="text-end">Amount</th>
                        <th>Issued</th>
                        <th class="col-actions">Actions</th>
                    </tr>
                </thead>
            </table>
        </div>
    </div>

</div>

<th:block layout:fragment="scripts-extra">
<script th:inline="javascript">
$(document).ready(function () {

    var dataUrl = /*[[@{/admin/invoice/data}]]*/ '/admin/invoice/data';

    // Slice of pageActions for this page — used by the actions column render
    var pageActions = /*[[${pageActions['/admin/invoice']} ?: {}]]*/ [];
    function hasAction(c) { return pageActions.indexOf(c) !== -1; }

    var filterParams = {};

    var table = $('#invoiceTable').DataTable({
        serverSide: true,
        processing: true,
        ordering:   false,   // disable header-click sort (server fixes order)
        searching:  false,   // disable built-in single-box search; we use our form
        pageLength: 10,
        lengthMenu: [10, 25, 50, 100],
        ajax: {
            url: dataUrl,
            type: 'POST',
            data: function (d) {
                // DataTables sends columns[N][...] which Spring tries to bind;
                // strip it to avoid binding errors and shrink the payload.
                delete d.columns;
                return $.extend({}, d, filterParams);
            }
        },
        columns: [
            {
                data: null,
                render: function (data, type, row, meta) {
                    return meta.row + meta.settings._iDisplayStart + 1;
                }
            },
            { data: 'invoiceNo' },
            { data: 'customer' },
            {
                data: 'status',
                render: function (s) {
                    if (!s) return '';
                    var color = s === 'PAID' ? 'success'
                              : s === 'OVERDUE' ? 'danger'
                              : 'secondary';
                    return '<span class="badge bg-' + color + '">' + s + '</span>';
                }
            },
            {
                data: 'amount',
                className: 'text-end',
                render: function (v) {
                    return v == null ? '' : Number(v).toLocaleString('id-ID',
                            { minimumFractionDigits: 2 });
                }
            },
            { data: 'issuedDate' },
            {
                data: null,
                orderable: false,
                className: 'col-actions',
                render: function (data, type, row) {
                    var html = '';
                    if (hasAction('UPDATE')) {
                        html += '<a class="btn btn-sm btn-outline-primary me-1" '
                              + 'href="/myapps/admin/invoice/' + row.invoiceId + '/edit">'
                              + '<i class="bi bi-pencil"></i></a>';
                    }
                    if (hasAction('DELETE')) {
                        html += '<button class="btn btn-sm btn-outline-danger" '
                              + 'data-id="' + row.invoiceId + '" '
                              + 'onclick="confirmDelete(this)">'
                              + '<i class="bi bi-trash"></i></button>';
                    }
                    return html;
                }
            }
        ]
    });

    function collectFilters() {
        filterParams = {};
        var v;
        v = $('#f-invoiceNo').val().trim(); if (v) filterParams.invoiceNo      = v;
        v = $('#f-customer').val().trim();  if (v) filterParams.customer       = v;
        v = $('#f-status').val();           if (v) filterParams.status         = v;
        v = $('#f-dateFrom').val();         if (v) filterParams.issuedDateFrom = v;
        v = $('#f-dateTo').val();           if (v) filterParams.issuedDateTo   = v;
        v = $('#f-amountMin').val();        if (v) filterParams.amountMin      = v;
        v = $('#f-amountMax').val();        if (v) filterParams.amountMax      = v;
    }

    $('#btnSearch').on('click', function () {
        collectFilters();
        table.ajax.reload();   // resets page index back to 0
    });

    $('#btnReset').on('click', function () {
        $('.card:first input, .card:first select').val('');
        filterParams = {};
        table.ajax.reload();
    });

    // Enter inside any filter input triggers Search
    $('.card:first input').on('keydown', function (e) {
        if (e.key === 'Enter') $('#btnSearch').trigger('click');
    });
});
</script>
</th:block>
</body>
</html>
```

Key points:
- `searching: false` and `ordering: false` disable DataTables' built-in
  search box and column-sort headers — replaced by your filter form. Drop
  these (set to `true`) if you want both, but then you also need to read
  `search.value` and `order[]` in the controller.
- `delete d.columns;` removes the per-column metadata DataTables sends so
  Spring's `@ModelAttribute` doesn't try to bind it (the bracket-notation
  field names like `columns[0][data]` cause noisy binding errors otherwise).
- `$.extend({}, d, filterParams)` merges DataTables fields with your filter
  fields into the same POST body. This is what makes the controller's single
  `@ModelAttribute InvoiceForm` work.
- `table.ajax.reload()` after Search resets the displayed page index to 0
  — important, otherwise a user on page 5 of an old result might land on a
  non-existent page 5 of the new filtered result.

---

## Common mistakes

1. **Returning the JPA entity instead of a `Map`.** Lazy associations
   trigger N+1 lookups during Jackson serialization, and may explode with
   `LazyInitializationException` outside the transaction. Always project to
   a `Map<String,Object>` (or a dedicated row DTO).
2. **Forgetting `delete d.columns;` on the JS side.** Spring's `@ModelAttribute`
   binder logs warnings and may pollute the form with junk fields named
   `columns[0][data]`. Harmless functionally; noisy in logs.
3. **Sorting by an unindexed column.** With server-side, every page-flip
   issues `ORDER BY ...`. Add a DB index on whichever column is the default
   sort, or you'll feel it past ~100K rows.
4. **`recordsTotal` and `recordsFiltered` swapped.** Wrong order silently
   miscounts the "Showing X to Y of Z" footer. `recordsTotal` is the full
   count; `recordsFiltered` is after-filter.
5. **Searching with leading wildcard on an indexed varchar column** (`LIKE
   '%foo%'`). Forces a full scan even with an index. For high-volume tables,
   require a leading-anchored search (`LIKE 'foo%'`) or move to a real
   search engine; cosmetic UI workaround: explicitly tell the user "starts
   with" semantics.
6. **Server returns 500 on bad filter input.** Wrap the controller body in
   `try/catch` and return `DataTableResponse.error(form.getDraw(), msg)` so
   the failure shows up in the table, not as a generic browser alert.

---

## Adding column-level sorting (optional)

If you do want clickable sortable headers, change three things:

1. **Form** — add a `List<DtOrder>` field with `column` (int) and `dir`
   (String) sub-fields, and a `List<DtColumn>` with at least `data`
   (String).
2. **JS** — flip `ordering: true` and remove `delete d.columns;`. Add a
   per-column `orderable: true/false` flag.
3. **Controller** — read `form.getOrder().get(0)`, look up the JPA field
   name from `form.getColumns().get(orderColumnIndex).getData()`, and pass a
   `Sort` to the `PageRequest`. Validate the field name against an
   allowlist before passing it to JPA — never trust the raw client value as
   a column name (SQL injection risk in `Sort.by(...)`).

---

## Reference implementations in platform

- `controller/system/AppLogController` + `service/system/AppLogService` +
  `templates/admin/log/list.html` — multi-column filter form, single-row
  rendering, no per-row actions.
- `controller/system/AppErrorController` — same shape, focused on error log.
- `controller/system/AppMailController` — same shape with status-badge
  formatting.

When in doubt, copy the closest one and rename the fields.
