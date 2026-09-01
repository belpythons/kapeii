(function () {
  var overlay, form, errBox, submitBtn;
  var ldapInfoEl;

  function buildModal() {
    overlay = document.createElement('div');
    overlay.className = 'kpi-upload-overlay';
    overlay.innerHTML =
      '<div class="kpi-upload-modal">' +
        '<h3>Upload Dokumen</h3>' +
        '<div class="sub" id="kpiUploadSub"></div>' +
        '<div class="kpi-upload-err" id="kpiUploadErr"></div>' +
        '<form id="kpiUploadForm">' +
          '<label>File PDF</label>' +
          '<input type="file" name="pdf_file" accept="application/pdf" required>' +
          '<label>Nomor Badge / ID</label>' +
          '<input type="text" name="username" autocomplete="username" inputmode="numeric" placeholder="Masukkan nomor badge" required>' +
          '<div class="kpi-upload-ldap-info" id="kpiUploadLdapInfo" style="display:none;"></div>' +
          '<div class="kpi-upload-actions">' +
            '<button type="button" class="btn-cancel" id="kpiUploadCancel">Batal</button>' +
            '<button type="button" class="btn-danger" id="kpiUploadDelete" style="display:none; margin-right: auto;">Hapus Dokumen</button>' +
            '<button type="submit" class="btn-submit" id="kpiUploadSubmit">Upload</button>' +
          '</div>' +
        '</form>' +
      '</div>';
    document.body.appendChild(overlay);

    form = overlay.querySelector('#kpiUploadForm');
    errBox = overlay.querySelector('#kpiUploadErr');
    submitBtn = overlay.querySelector('#kpiUploadSubmit');
    ldapInfoEl = overlay.querySelector('#kpiUploadLdapInfo');

    overlay.querySelector('#kpiUploadCancel').addEventListener('click', closeModal);
    overlay.addEventListener('click', function (e) {
      if (e.target === overlay) closeModal();
    });
    document.addEventListener('keydown', function (e) {
      if (e.key === 'Escape') closeModal();
    });
    form.addEventListener('submit', onSubmit);

    // LDAP lookup on badge input change (debounced)
    var badgeInput = form.querySelector('input[name="username"]');
    var debounceTimer = null;
    badgeInput.addEventListener('input', function () {
      clearTimeout(debounceTimer);
      var badge = badgeInput.value.trim();
      if (!badge || badge.length < 3) {
        hideLdapInfo();
        return;
      }
      debounceTimer = setTimeout(function () {
        lookupLdapInfo(badge);
      }, 400);
    });
  }

  function lookupLdapInfo(badge) {
    if (!ldapInfoEl) return;
    // Fetch user details from the /api/kpi/users endpoint and match
    fetch(KPI_API_BASE + '/users', { cache: 'no-store' })
      .then(function (r) { return r.ok ? r.json() : null; })
      .then(function (data) {
        if (!data || !Array.isArray(data.items)) {
          hideLdapInfo();
          return;
        }
        var found = null;
        for (var i = 0; i < data.items.length; i++) {
          if (data.items[i].username === badge) {
            found = data.items[i];
            break;
          }
        }
        if (found) {
          showLdapInfo(found);
        } else {
          hideLdapInfo();
        }
      })
      .catch(function () {
        hideLdapInfo();
      });

    // Also try to get PIC assignments for context
    var targetName = form.dataset.targetName || '';
    if (targetName) {
      fetch(KPI_API_BASE + '/pics?year=' + (window.KPI_YEAR || 2025) + '&target=' + encodeURIComponent(targetName), { cache: 'no-store' })
        .then(function (r) { return r.ok ? r.json() : null; })
        .then(function (data) {
          if (!data || !Array.isArray(data.items)) return;
          var picInfo = null;
          for (var i = 0; i < data.items.length; i++) {
            if (data.items[i].username === badge) {
              picInfo = data.items[i];
              break;
            }
          }
          if (picInfo && ldapInfoEl.style.display !== 'none') {
            var deptEl = ldapInfoEl.querySelector('.ldap-dept');
            if (deptEl) {
              deptEl.textContent = 'Departemen: ' + (picInfo.target_name || '-');
            }
          }
        })
        .catch(function () {});
    }
  }

  function showLdapInfo(user) {
    if (!ldapInfoEl) return;
    ldapInfoEl.innerHTML =
      '<div class="ldap-card">' +
        '<div class="ldap-row"><span class="ldap-label">Nama PIC</span><span class="ldap-value">' + escapeHtml(user.display_name || user.username) + '</span></div>' +
        '<div class="ldap-row"><span class="ldap-label">Badge / LDAP</span><span class="ldap-value"><code>' + escapeHtml(user.username) + '</code></span></div>' +
        '<div class="ldap-row ldap-dept"><span class="ldap-label">Departemen</span><span class="ldap-value">' + escapeHtml(user.department || '-') + '</span></div>' +
        '<div class="ldap-row"><span class="ldap-label">Jabatan / Position</span><span class="ldap-value">' + escapeHtml(user.position || user.auth_mode || '-') + '</span></div>' +
      '</div>';
    ldapInfoEl.style.display = 'block';
  }

  function hideLdapInfo() {
    if (!ldapInfoEl) return;
    ldapInfoEl.innerHTML = '';
    ldapInfoEl.style.display = 'none';
  }

  function escapeHtml(str) {
    if (!str) return '';
    return String(str).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
  }

  function openModal(targetName, periodIndex, periodLabel) {
    if (!overlay) buildModal();
    errBox.classList.remove('show');
    errBox.textContent = '';
    form.reset();
    hideLdapInfo();
    submitBtn.disabled = false;
    submitBtn.textContent = 'Upload';
    overlay.querySelector('#kpiUploadSub').textContent = targetName + ' \u2014 ' + periodLabel;
    form.dataset.targetName = targetName;
    form.dataset.periodIndex = periodIndex;
    form.dataset.periodLabel = periodLabel;

    var delBtn = overlay.querySelector('#kpiUploadDelete');
    var existingPill = document.querySelector('.kpi-pill[data-target-name="' + CSS.escape(targetName) + '"][data-period-index="' + CSS.escape(String(periodIndex)) + '"][data-doc-id]');
    if (existingPill && existingPill.getAttribute('data-doc-id')) {
      var docId = existingPill.getAttribute('data-doc-id');
      delBtn.style.display = '';
      delBtn.onclick = function () {
        closeModal();
        if (window.KpiPreview) {
          window.KpiPreview.confirmDelete(docId);
        }
      };
    } else {
      delBtn.style.display = 'none';
      delBtn.onclick = null;
    }

    overlay.classList.add('is-open');
  }

  function closeModal() {
    if (overlay) overlay.classList.remove('is-open');
  }

  function onSubmit(e) {
    e.preventDefault();
    errBox.classList.remove('show');
    submitBtn.disabled = true;
    submitBtn.textContent = 'Mengupload...';

    var fd = new FormData(form);
    fd.append('target_name', form.dataset.targetName);
    fd.append('period_index', form.dataset.periodIndex);
    fd.append('period_label', form.dataset.periodLabel);

    var targetName = form.dataset.targetName;
    var periodIndex = form.dataset.periodIndex;

    fetch(KPI_API_BASE + '/upload', { method: 'POST', body: fd })
      .then(function (res) { return res.json(); })
      .then(function (data) {
        if (data.ok) {
          closeModal();
          // Update the pill in place instead of reloading, so a successful
          // upload doesn't collapse the accordion section the user was in.
          if (typeof window.KpiPortal !== 'undefined') {
            window.KpiPortal.refreshPill(targetName, periodIndex, data.doc_id);
          } else {
            window.location.reload();
          }
        } else {
          errBox.textContent = data.message || 'Upload gagal.';
          errBox.classList.add('show');
          submitBtn.disabled = false;
          submitBtn.textContent = 'Upload';
        }
      })
      .catch(function () {
        errBox.textContent = 'Terjadi kesalahan jaringan, coba lagi.';
        errBox.classList.add('show');
        submitBtn.disabled = false;
        submitBtn.textContent = 'Upload';
      });
  }

  document.addEventListener('click', function (e) {
    var btn = e.target.closest('.kpi-pill.is-empty');
    if (!btn) return;
    openModal(
      btn.getAttribute('data-target-name'),
      btn.getAttribute('data-period-index'),
      btn.getAttribute('data-period-label')
    );
  });
})();
