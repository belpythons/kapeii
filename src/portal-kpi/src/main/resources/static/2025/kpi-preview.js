(function () {
  // Preview modal: mirrors kpi-upload.js's buildModal/openModal/closeModal
  // structure (lazy modal creation, Escape key, backdrop click).
  //
  // Metadata (filename, target, period, size, updated-by) is fetched fresh
  // from /api/kpi/docs on every open() call rather than reusing kpi-portal.js's
  // initial fetch -- this keeps the module independent of script load order
  // and stays correct for documents uploaded/replaced after the page first
  // loaded (kpi-portal.js's cache would be stale in that case).

  var MOBILE_UA = /iPhone|iPad|Android/i;
  var IFRAME_LOAD_TIMEOUT = 4000;

  var overlay, bodyEl, titleEl, subEl, downloadBtn, deleteBtn;
  var confirmOverlay, confirmForm, confirmErr, confirmSubmitBtn;
  var currentDocId = null;
  var frameTimer = null;

  function buildModal() {
    overlay = document.createElement('div');
    overlay.className = 'kpi-preview-overlay';
    overlay.innerHTML =
      '<div class="kpi-preview-modal">' +
        '<div class="kpi-preview-head">' +
          '<div>' +
            '<h3 id="kpiPreviewTitle"></h3>' +
            '<div class="sub" id="kpiPreviewSub"></div>' +
          '</div>' +
          '<button type="button" class="kpi-preview-closex" id="kpiPreviewCloseX" aria-label="Tutup">&times;</button>' +
        '</div>' +
        '<div class="kpi-preview-body" id="kpiPreviewBody"></div>' +
        '<div class="kpi-preview-actions">' +
          '<button type="button" class="btn-cancel" id="kpiPreviewClose">Tutup</button>' +
          '<a class="btn-submit" id="kpiPreviewDownload" download>Unduh</a>' +
          '<button type="button" class="btn-danger" id="kpiPreviewDelete">Hapus</button>' +
        '</div>' +
      '</div>';
    document.body.appendChild(overlay);

    titleEl = overlay.querySelector('#kpiPreviewTitle');
    subEl = overlay.querySelector('#kpiPreviewSub');
    bodyEl = overlay.querySelector('#kpiPreviewBody');
    downloadBtn = overlay.querySelector('#kpiPreviewDownload');
    deleteBtn = overlay.querySelector('#kpiPreviewDelete');

    overlay.querySelector('#kpiPreviewClose').addEventListener('click', closeModal);
    overlay.querySelector('#kpiPreviewCloseX').addEventListener('click', closeModal);
    overlay.addEventListener('click', function (e) {
      if (e.target === overlay) closeModal();
    });
    deleteBtn.addEventListener('click', function () {
      openConfirm(currentDocId);
    });
  }

  // Registered once at module scope rather than inside buildModal/buildConfirm:
  // confirmDelete() can build and open the confirm modal directly (trash-can
  // click on a pill, with the main preview modal never having been opened),
  // so the Escape handler can't depend on buildModal() having run first.
  document.addEventListener('keydown', function (e) {
    if (e.key !== 'Escape') return;
    if (confirmOverlay && confirmOverlay.classList.contains('is-open')) closeConfirm();
    else if (overlay && overlay.classList.contains('is-open')) closeModal();
  });

  function buildFallbackLink(src) {
    var wrap = document.createElement('div');
    wrap.className = 'kpi-preview-fallback';
    var p = document.createElement('p');
    p.textContent = 'Pratinjau tidak tersedia di perangkat ini.';
    var a = document.createElement('a');
    a.href = src;
    a.target = '_blank';
    a.rel = 'noopener';
    a.className = 'btn-submit';
    a.textContent = 'Buka di tab baru';
    wrap.appendChild(p);
    wrap.appendChild(a);
    return wrap;
  }

  function showFallback(src) {
    bodyEl.innerHTML = '';
    bodyEl.appendChild(buildFallbackLink(src));
  }

  // Known limitation: an <iframe>'s 'load' event fires once the navigation
  // completes, not once a PDF has actually rendered inside it -- a blocked
  // or broken in-browser PDF viewer can still fire 'load'. Combined with a
  // simple mobile UA sniff (iOS/Android PDF-in-iframe is unreliable) this is
  // a pragmatic, not fully reliable, safety net; it's good enough to avoid
  // a blank modal on the platforms where inline preview is known to fail.
  function mountFrame(src) {
    bodyEl.innerHTML = '';
    clearTimeout(frameTimer);

    var loaded = false;
    var frame = document.createElement('iframe');
    frame.className = 'kpi-preview-frame';
    frame.title = 'Pratinjau dokumen';
    frame.addEventListener('load', function () { loaded = true; clearTimeout(frameTimer); });
    frame.addEventListener('error', function () { if (!loaded) showFallback(src); });
    frame.src = src;
    bodyEl.appendChild(frame);

    frameTimer = setTimeout(function () {
      if (!loaded) showFallback(src);
    }, IFRAME_LOAD_TIMEOUT);
  }

  function renderFrame(src) {
    bodyEl.innerHTML = '';
    clearTimeout(frameTimer);

    if (MOBILE_UA.test(navigator.userAgent)) {
      bodyEl.appendChild(buildFallbackLink(src));
      return;
    }

    // HEAD preflight before mounting the iframe. A blocked inline view (401
    // from session-required view-auth, or an HTML error page when WebLogic
    // emits X-Frame-Options/CSP) still fires the iframe 'load' event, which
    // would leave a blank modal body. Detect status + content-type here and
    // degrade to the "Buka di tab baru" link instead. On any fetch/parse
    // error the iframe path stays the fallback (never worse than before).
    try {
      fetch(src, { method: 'HEAD', cache: 'no-store' })
        .then(function (res) {
          if (!res.ok) { showFallback(src); return; }
          var ct = (res.headers.get('content-type') || '').toLowerCase();
          if (ct.indexOf('pdf') === -1) { showFallback(src); return; }
          mountFrame(src);
        })
        .catch(function () { mountFrame(src); });
    } catch (e) {
      mountFrame(src);
    }
  }

  function formatSize(bytes) {
    if (bytes === null || bytes === undefined) return '';
    if (bytes < 1024) return bytes + ' B';
    if (bytes < 1024 * 1024) return (bytes / 1024).toFixed(1) + ' KB';
    return (bytes / (1024 * 1024)).toFixed(1) + ' MB';
  }

  // Render the iframe body + show the modal. Shared by open() (DB-backed,
  // doc_id) and openFile() (static file, no doc_id -- delete is hidden and no
  // /docs metadata fetch happens).
  function showModal(docId, src, title) {
    if (!overlay) buildModal();
    currentDocId = docId;
    titleEl.textContent = title || 'Memuat...';
    subEl.textContent = '';
    deleteBtn.style.display = docId ? '' : 'none';
    downloadBtn.href = docId
      ? KPI_API_BASE + '/file?id=' + docId + '&dl=1'
      : src;
    renderFrame(src);
    overlay.classList.add('is-open');
  }

  function open(docId) {
    var src = KPI_API_BASE + '/file?id=' + docId;
    showModal(docId, src, 'Memuat...');
    fetch(KPI_API_BASE + '/docs?year=' + (window.KPI_YEAR || 2025), { cache: 'no-store' })
      .then(function (r) { return r.ok ? r.json() : null; })
      .then(function (data) {
        var item = null;
        if (data && Array.isArray(data.items)) {
          for (var i = 0; i < data.items.length; i++) {
            if (String(data.items[i].doc_id) === String(docId)) { item = data.items[i]; break; }
          }
        }
        if (!item) {
          titleEl.textContent = 'Dokumen #' + docId;
          return;
        }
        titleEl.textContent = item.doc_name || ('Dokumen #' + docId);
        var parts = [item.target_name, item.period_label, formatSize(item.doc_size)];
        if (item.updated_by) parts.push('diperbarui oleh ' + item.updated_by);
        subEl.textContent = parts.filter(Boolean).join(' — ');
      })
      .catch(function () {
        titleEl.textContent = 'Dokumen #' + docId;
      });
  }

  // Static-file preview: the pill pointed at a file served from the static
  // mirror rather than a DB row. Same overlay, but no delete and no /docs.
  function openFile(fileUrl, title) {
    showModal(null, fileUrl, title || 'Dokumen');
  }

  function closeModal() {
    if (overlay) overlay.classList.remove('is-open');
    clearTimeout(frameTimer);
  }

  // ---- Delete confirm (second small modal, same field names/autocomplete
  // as kpi-upload.js's modal) ----

  function buildConfirm() {
    confirmOverlay = document.createElement('div');
    confirmOverlay.className = 'kpi-preview-overlay kpi-preview-confirm-overlay';
    confirmOverlay.innerHTML =
        '<div class="kpi-upload-modal">' +
          '<h3>Hapus Dokumen</h3>' +
          '<div class="sub">Masukkan nomor badge untuk mengonfirmasi penghapusan.</div>' +
          '<div class="kpi-upload-err" id="kpiDelErr"></div>' +
          '<form id="kpiDelForm">' +
            '<label>Nomor Badge / ID</label>' +
            '<input type="text" name="username" autocomplete="username" inputmode="numeric" placeholder="Masukkan nomor badge" required>' +
            '<div class="kpi-upload-actions">' +
              '<button type="button" class="btn-cancel" id="kpiDelCancel">Batal</button>' +
              '<button type="submit" class="btn-danger" id="kpiDelSubmit">Hapus</button>' +
            '</div>' +
          '</form>' +
        '</div>';
    document.body.appendChild(confirmOverlay);

    confirmForm = confirmOverlay.querySelector('#kpiDelForm');
    confirmErr = confirmOverlay.querySelector('#kpiDelErr');
    confirmSubmitBtn = confirmOverlay.querySelector('#kpiDelSubmit');

    confirmOverlay.querySelector('#kpiDelCancel').addEventListener('click', closeConfirm);
    confirmOverlay.addEventListener('click', function (e) {
      if (e.target === confirmOverlay) closeConfirm();
    });
    confirmForm.addEventListener('submit', onConfirmSubmit);
  }

  function openConfirm(docId) {
    if (!confirmOverlay) buildConfirm();
    confirmForm.dataset.docId = docId;
    confirmErr.classList.remove('show');
    confirmErr.textContent = '';
    confirmForm.reset();
    confirmSubmitBtn.disabled = false;
    confirmSubmitBtn.textContent = 'Hapus';
    confirmOverlay.classList.add('is-open');
  }

  function closeConfirm() {
    if (confirmOverlay) confirmOverlay.classList.remove('is-open');
  }

  function onConfirmSubmit(e) {
    e.preventDefault();
    confirmErr.classList.remove('show');
    confirmSubmitBtn.disabled = true;
    confirmSubmitBtn.textContent = 'Menghapus...';

    var docId = confirmForm.dataset.docId;
    var fd = new FormData(confirmForm);
    var payload = {
      doc_id: Number(docId),
      username: fd.get('username')
    };

    fetch(KPI_API_BASE + '/delete', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload)
    })
      .then(function (res) {
        return res.json().then(function (data) { return { status: res.status, data: data }; });
      })
      .then(function (result) {
        if (result.data && result.data.ok) {
          closeConfirm();
          closeModal();
          if (typeof window.KpiPortal !== 'undefined') {
            window.KpiPortal.revertPill(docId);
          }
          return;
        }
        var msg = (result.data && result.data.message) || 'Gagal menghapus dokumen.';
        if (result.status === 503 && !/ldap/i.test(msg)) {
          msg = 'LDAP sedang tidak dapat dihubungi, coba lagi nanti.';
        }
        confirmErr.textContent = msg;
        confirmErr.classList.add('show');
        confirmSubmitBtn.disabled = false;
        confirmSubmitBtn.textContent = 'Hapus';
      })
      .catch(function () {
        confirmErr.textContent = 'Terjadi kesalahan jaringan, coba lagi.';
        confirmErr.classList.add('show');
        confirmSubmitBtn.disabled = false;
        confirmSubmitBtn.textContent = 'Hapus';
      });
  }

  window.KpiPreview = {
    open: open,
    openFile: openFile,
    confirmDelete: openConfirm
  };
})();
