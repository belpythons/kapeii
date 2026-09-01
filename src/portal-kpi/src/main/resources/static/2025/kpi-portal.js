(function () {
  // DOM-enhancement pass: stamps target_name/period_index onto every pill,
  // then overlays live document state from /api/kpi/docs on top of the
  // server-rendered static HTML. Pills the API doesn't mention are left
  // completely alone -- that's what keeps the page correct before, during,
  // and after a partial backend/backfill migration.

  var PERIODS = ['KPI ' + (window.KPI_YEAR || 2025), 'Petunjuk Teknis', 'Tri Wulan - I', 'Tri Wulan - II', 'Tri Wulan - III', 'Tri Wulan - IV'];

  var PILL_ICON_SVG = '<svg viewBox="0 0 24 24" fill="none" xmlns="http://www.w3.org/2000/svg"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8l-6-6Z" stroke="currentColor" stroke-width="1.6"/><path d="M14 2v6h6" stroke="currentColor" stroke-width="1.6"/></svg>';
  var TRASH_ICON_SVG = '<svg viewBox="0 0 24 24" fill="none" xmlns="http://www.w3.org/2000/svg"><path d="M4 7h16M9 7V4h6v3m-8 0 1 13a2 2 0 0 0 2 2h4a2 2 0 0 0 2-2l1-13" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round"/></svg>';

  // Strip the accordion caret <svg> and the "N Section" badge out of a
  // .kpi-row-name node, leaving just the plain target name text.
  function getRowName(row) {
    var nameEl = row.querySelector(':scope > .kpi-row-name');
    if (!nameEl) return '';
    var clone = nameEl.cloneNode(true);
    clone.querySelectorAll('svg, .kpi-badge').forEach(function (el) { el.remove(); });
    return clone.textContent.replace(/\s+/g, ' ').trim();
  }

  // Resolve a pill's period index against the fixed PERIODS list, falling
  // back to its position within .kpi-links (and warning) if the label on
  // the pill doesn't match anything in PERIODS.
  function resolvePeriodIndex(pill, positionalIndex) {
    var label = pill.tagName === 'A' ? pill.getAttribute('data-period') : pill.getAttribute('data-period-label');
    var idx = PERIODS.indexOf(label);
    if (idx === -1) {
      console.warn('kpi-portal: pill period label "' + label + '" not found in PERIODS, falling back to position ' + positionalIndex, pill);
      idx = positionalIndex;
    }
    return idx;
  }

  // Pass 1: stamp data-target-name / data-period-index onto every pill so
  // (target_name, period_index) is recoverable from the DOM alone. Buttons
  // already carry these from server-side rendering -- only fill them in
  // when missing/wrong rather than blindly overwriting.
  function annotatePills() {
    document.querySelectorAll('.kpi-row').forEach(function (row) {
      var linksEl = row.querySelector(':scope > .kpi-links');
      if (!linksEl) return;
      var targetName = getRowName(row);
      var pills = linksEl.querySelectorAll(':scope > .kpi-pill');
      pills.forEach(function (pill, i) {
        var periodIndex = resolvePeriodIndex(pill, i);
        if (pill.getAttribute('data-target-name') !== targetName) {
          pill.setAttribute('data-target-name', targetName);
        }
        if (pill.getAttribute('data-period-index') !== String(periodIndex)) {
          pill.setAttribute('data-period-index', String(periodIndex));
        }
      });
    });
  }

  // Wrap a pill carrying data-doc-id in .kpi-pill-wrap and add a sibling
  // trash-can button. Sibling, not nested -- a <button> inside an <a> is
  // invalid HTML. Idempotent: does nothing if already wrapped.
  function wrapWithDeleteButton(pill) {
    var existingWrap = pill.closest('.kpi-pill-wrap');
    if (existingWrap) return existingWrap;
    var wrap = document.createElement('span');
    wrap.className = 'kpi-pill-wrap';
    pill.parentNode.insertBefore(wrap, pill);
    wrap.appendChild(pill);
    var delBtn = document.createElement('button');
    delBtn.type = 'button';
    delBtn.className = 'kpi-del-btn';
    delBtn.setAttribute('data-doc-id', pill.getAttribute('data-doc-id'));
    delBtn.title = 'Hapus dokumen';
    delBtn.setAttribute('aria-label', 'Hapus dokumen');
    delBtn.innerHTML = TRASH_ICON_SVG;
    wrap.appendChild(delBtn);
    return wrap;
  }

  function buildFilledPill(targetName, periodIndex, docId, docName) {
    var periodLabel = PERIODS[periodIndex] || '';
    var a = document.createElement('a');
    a.className = 'kpi-pill';
    a.href = KPI_API_BASE + '/file?id=' + docId + '&dl=1';
    a.setAttribute('data-doc-id', docId);
    a.setAttribute('data-target-name', targetName);
    a.setAttribute('data-period-index', String(periodIndex));
    a.setAttribute('data-period', periodLabel);
    a.title = docName || periodLabel;
    a.innerHTML = PILL_ICON_SVG;
    var lbl = document.createElement('span');
    lbl.className = 'lbl';
    lbl.textContent = periodLabel;
    a.appendChild(lbl);
    return a;
  }

  function findPillByTargetPeriod(targetName, periodIndex) {
    var sel = '.kpi-links [data-target-name="' + CSS.escape(targetName) + '"][data-period-index="' + periodIndex + '"]';
    return document.querySelector(sel);
  }

  // Pass 2: overlay live document state from the API onto the annotated
  // pills. Only pills matched to an item in `items` are touched -- anything
  // the API doesn't mention (whether because the backfill hasn't reached it
  // yet, or the API degraded) is left byte-for-byte as the server rendered
  // it, native new-tab / upload-modal behaviour intact.
  function applyDocs(items) {
    items.forEach(function (item) {
      var pill = findPillByTargetPeriod(item.target_name, item.period_index);
      if (!pill) return; // no matching slot in the DOM -- leave everything alone

      if (pill.tagName === 'BUTTON' && pill.classList.contains('is-empty')) {
        var a = buildFilledPill(item.target_name, item.period_index, item.doc_id, item.doc_name);
        pill.parentNode.replaceChild(a, pill);
        wrapWithDeleteButton(a);
      } else if (pill.tagName === 'A') {
        pill.setAttribute('data-doc-id', item.doc_id);
        pill.href = KPI_API_BASE + '/file?id=' + item.doc_id + '&dl=1';
        pill.removeAttribute('target'); // modal click handler is the primary path now
        if (item.doc_name) pill.title = item.doc_name;
        wrapWithDeleteButton(pill);
      }
      // Any other pill shape (shouldn't happen) is left untouched.
    });
  }

  // Build the exact "empty upload button" markup the server renders
  // elsewhere in index.html, so a fresh page load and this in-place revert
  // produce identical DOM.
  function buildEmptyButton(targetName, periodIndex) {
    var periodLabel = PERIODS[periodIndex] || '';
    var btn = document.createElement('button');
    btn.type = 'button';
    btn.className = 'kpi-pill is-empty';
    btn.setAttribute('data-target-name', targetName);
    btn.setAttribute('data-period-index', String(periodIndex));
    btn.setAttribute('data-period-label', periodLabel);
    var lbl = document.createElement('span');
    lbl.className = 'lbl';
    lbl.textContent = periodLabel;
    var upIc = document.createElement('span');
    upIc.className = 'up-ic';
    upIc.innerHTML = '&uarr; Upload';
    btn.appendChild(lbl);
    btn.appendChild(document.createTextNode(' '));
    btn.appendChild(upIc);
    return btn;
  }

  // Called by kpi-upload.js after a successful upload/replace, so the pill
  // updates in place instead of the page reloading (which used to collapse
  // whatever accordion section the user had open).
  function refreshPill(targetName, periodIndex, docId) {
    var existing = findPillByTargetPeriod(targetName, periodIndex);
    if (!existing) return;
    if (existing.tagName === 'BUTTON') {
      var a = buildFilledPill(targetName, periodIndex, docId, null);
      existing.parentNode.replaceChild(a, existing);
      wrapWithDeleteButton(a);
    } else if (existing.tagName === 'A') {
      existing.setAttribute('data-doc-id', docId);
      existing.href = KPI_API_BASE + '/file?id=' + docId + '&dl=1';
      existing.removeAttribute('target');
      wrapWithDeleteButton(existing);
    }
  }

  // Called by kpi-preview.js after a successful delete, so the pill swaps
  // back to an empty upload button in place -- no reload, accordion stays open.
  function revertPill(docId) {
    var pill = document.querySelector('.kpi-links a.kpi-pill[data-doc-id="' + CSS.escape(String(docId)) + '"]');
    if (!pill) return;
    var targetName = pill.getAttribute('data-target-name');
    var periodIndex = pill.getAttribute('data-period-index');
    var btn = buildEmptyButton(targetName, periodIndex);
    var wrap = pill.closest('.kpi-pill-wrap');
    if (wrap) {
      wrap.parentNode.replaceChild(btn, wrap);
    } else {
      pill.parentNode.replaceChild(btn, pill);
    }
  }

  window.KpiPortal = {
    refreshPill: refreshPill,
    revertPill: revertPill
  };

  // Build the inline "PIC: <nama>" chip + link to pic.html for a section row.
  // Linked from .kpi-row.is-section rows whose target_name has a PIC grant.
  function buildPicChip(targetName, pic) {
    var a = document.createElement('a');
    a.className = 'kpi-pic-chip';
    var q = 'pic.html?target=' + encodeURIComponent(targetName) + '&year=' + (window.KPI_YEAR || 2025);
    a.href = q;
    a.title = 'Lihat PIC section ini';
    var name = (pic && pic.display_name) || (pic && pic.username) || '';
    var label = 'PIC: ' + name;
    var span = document.createElement('span');
    span.textContent = label;
    var arrow = document.createElement('span');
    arrow.className = 'arrow';
    arrow.textContent = '\u203a';
    a.appendChild(span);
    a.appendChild(document.createTextNode(' '));
    a.appendChild(arrow);
    return a;
  }

  // Pass 3: overlay the Person-In-Charge list from the API. For each
  // .kpi-row.is-section whose target_name is in the /pics payload, append a
  // "PIC: <nama>" chip into its .kpi-row-name. Non-destructive and idempotent
  // (skips rows that already carry a chip), and rows the API doesn't mention
  // (or an API failure) are left byte-for-byte as server-rendered.
  function applyPics(items) {
    if (!items || !items.length) return;
    var byTarget = {};
    items.forEach(function (p) {
      if (!p || !p.target_name) return;
      (byTarget[p.target_name] = byTarget[p.target_name] || []).push(p);
    });
    document.querySelectorAll('.kpi-row.is-section').forEach(function (row) {
      if (row.querySelector(':scope > .kpi-row-name .kpi-pic-chip')) return;
      var nameEl = row.querySelector(':scope > .kpi-row-name');
      if (!nameEl) return;
      var targetName = getRowName(row);
      var pics = byTarget[targetName];
      if (!pics || !pics.length) return;
      nameEl.appendChild(buildPicChip(targetName, pics[0]));
    });
  }

  document.addEventListener('DOMContentLoaded', function () {
    annotatePills();

    fetch(KPI_API_BASE + '/docs?year=' + (window.KPI_YEAR || 2025), { cache: 'no-store' })
      .then(function (r) { return r.ok ? r.json() : null; })
      .then(function (data) {
        if (!data || !Array.isArray(data.items)) return;
        applyDocs(data.items);
      })
      .catch(function () {
        // Network/API failure: page stays exactly as server-rendered.
      });

    // PIC overlay is independent of the docs overlay.
    fetch(KPI_API_BASE + '/pics?year=' + (window.KPI_YEAR || 2025), { cache: 'no-store' })
      .then(function (r) { return r.ok ? r.json() : null; })
      .then(function (data) {
        if (!data || !Array.isArray(data.items)) return;
        applyPics(data.items);
      })
      .catch(function () {
        // Network/API failure: no chips -- page stays as server-rendered.
      });
  });

  // Delegated click handlers -- pills/buttons may be created after this
  // script runs (annotatePills/applyDocs), so these must be delegated on
  // document rather than bound per-element.
  //
  // Registered on the capture phase deliberately: index.html's accordion
  // toggle listener is bound directly to each [data-toggle] row (bubble
  // phase) and only excludes clicks on a.kpi-pill/button.kpi-pill, not on
  // .kpi-del-btn. A bubble-phase stopPropagation() here would fire *after*
  // that row listener already ran (the row is an ancestor, so it's earlier
  // in the bubble chain), so clicking the trash icon on a pill that lives
  // directly in a has-sections row would also toggle the accordion.
  // Capturing first and stopping propagation there prevents the event from
  // ever reaching the row.
  document.addEventListener('click', function (e) {
    var delBtn = e.target.closest('.kpi-del-btn');
    if (delBtn) {
      e.preventDefault();
      e.stopPropagation();
      if (window.KpiPreview) window.KpiPreview.confirmDelete(delBtn.getAttribute('data-doc-id'));
      return;
    }
    var pill = e.target.closest('a.kpi-pill:not(.is-empty)');
    if (pill) {
      if (!window.KpiPreview) return; // no modal module: let native navigation proceed
      if (e.ctrlKey || e.metaKey || e.shiftKey || e.button !== 0) return; // keep new-tab / download escape hatches
      e.preventDefault();
      var docId = pill.getAttribute('data-doc-id');
      if (docId) {
        window.KpiPreview.open(docId);
      } else {
        window.KpiPreview.openFile(pill.href, pill.title || '');
      }
    }
  }, true);
})();
