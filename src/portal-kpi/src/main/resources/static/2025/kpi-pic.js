(function () {
  var KPI_YEAR = window.KPI_YEAR || 2025;

  var picTargetEl = document.getElementById('picTarget');
  var picUserEl = document.getElementById('picUser');
  var picFormEl = document.getElementById('picForm');
  var picTbodyEl = document.getElementById('picTbody');
  var picStatusEl = document.getElementById('picStatus');
  var btnPicSaveEl = document.getElementById('btnPicSave');

  function showStatus(el, msg, isSuccess) {
    el.textContent = msg;
    el.className = 'status-msg ' + (isSuccess ? 'success' : 'error');
    setTimeout(function () {
      el.className = 'status-msg';
    }, 4000);
  }

  function fillTargets(selectEl) {
    fetch(KPI_API_BASE + '/targets?year=' + KPI_YEAR)
      .then(function (r) { return r.json(); })
      .then(function (data) {
        if (!data || !Array.isArray(data.items)) return;
        selectEl.innerHTML = '<option value="">-- Pilih Bagian / Department --</option>';
        data.items.forEach(function (t) {
          if (!t.target_name) return;
          var opt = document.createElement('option');
          opt.value = t.target_name;
          opt.textContent = t.target_name + (t.row_level ? ' (' + t.row_level + ')' : '');
          selectEl.appendChild(opt);
        });
      })
      .catch(function (err) {
        console.error('Gagal memuat target:', err);
      });
  }

  function loadUsers() {
    fetch(KPI_API_BASE + '/users')
      .then(function (r) { return r.json(); })
      .then(function (data) {
        if (!data || !Array.isArray(data.items)) return;
        picUserEl.innerHTML = '<option value="">-- Pilih Pengguna / Badge --</option>';
        data.items.forEach(function (u) {
          var opt = document.createElement('option');
          opt.value = u.username;
          opt.textContent = u.display_name + ' (' + u.username + ')';
          picUserEl.appendChild(opt);
        });
      })
      .catch(function (err) {
        console.error('Gagal memuat pengguna:', err);
      });
  }

  function loadPics() {
    fetch(KPI_API_BASE + '/pics?year=' + KPI_YEAR)
      .then(function (r) { return r.json(); })
      .then(function (data) {
        if (!data || !Array.isArray(data.items)) {
          picTbodyEl.innerHTML = '<tr><td colspan="5" style="text-align: center; color: var(--muted);">Belum ada PIC terdaftar.</td></tr>';
          return;
        }
        if (data.items.length === 0) {
          picTbodyEl.innerHTML = '<tr><td colspan="5" style="text-align: center; color: var(--muted);">Belum ada PIC terdaftar.</td></tr>';
          return;
        }
        picTbodyEl.innerHTML = '';
        data.items.forEach(function (p, index) {
          var tr = document.createElement('tr');
          tr.innerHTML =
            '<td>' + (index + 1) + '</td>' +
            '<td><strong>' + escapeHtml(p.target_name) + '</strong></td>' +
            '<td><code>' + escapeHtml(p.username) + '</code></td>' +
            '<td>' + escapeHtml(p.display_name || p.username) + '</td>' +
            '<td><button type="button" class="btn-pic-del" data-target="' + escapeHtml(p.target_name) + '" data-user="' + escapeHtml(p.username) + '">Hapus</button></td>';
          picTbodyEl.appendChild(tr);
        });
      })
      .catch(function (err) {
        picTbodyEl.innerHTML = '<tr><td colspan="5" style="text-align: center; color: var(--red-600);">Gagal memuat data PIC.</td></tr>';
      });
  }

  function escapeHtml(str) {
    if (!str) return '';
    return String(str).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
  }

  picFormEl.addEventListener('submit', function (e) {
    e.preventDefault();
    var targetName = picTargetEl.value;
    var username = picUserEl.value;
    if (!targetName || !username) {
      showStatus(picStatusEl, 'Pilih Bagian dan Pengguna terlebih dahulu.', false);
      return;
    }

    btnPicSaveEl.disabled = true;
    btnPicSaveEl.textContent = 'Menyimpan...';

    var payload = {
      year: KPI_YEAR,
      target_name: targetName,
      username: username,
      admin_user: 'admin'
    };

    fetch(KPI_API_BASE + '/pics', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload)
    })
      .then(function (r) { return r.json(); })
      .then(function (res) {
        btnPicSaveEl.disabled = false;
        btnPicSaveEl.textContent = 'Simpan PIC';
        if (res.ok) {
          showStatus(picStatusEl, 'PIC untuk ' + targetName + ' berhasil disimpan!', true);
          picFormEl.reset();
          loadPics();
        } else {
          showStatus(picStatusEl, res.message || 'Gagal menyimpan PIC.', false);
        }
      })
      .catch(function () {
        btnPicSaveEl.disabled = false;
        btnPicSaveEl.textContent = 'Simpan PIC';
        showStatus(picStatusEl, 'Terjadi kesalahan jaringan.', false);
      });
  });

  picTbodyEl.addEventListener('click', function (e) {
    var delBtn = e.target.closest('.btn-pic-del');
    if (!delBtn) return;
    var targetName = delBtn.getAttribute('data-target');
    var username = delBtn.getAttribute('data-user');
    if (!confirm('Hapus PIC ' + username + ' dari ' + targetName + '?')) return;

    var payload = {
      year: KPI_YEAR,
      target_name: targetName,
      username: username,
      admin_user: 'admin'
    };

    fetch(KPI_API_BASE + '/pics/delete', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload)
    })
      .then(function (r) { return r.json(); })
      .then(function (res) {
        if (res.ok) {
          showStatus(picStatusEl, 'PIC berhasil dihapus.', true);
          loadPics();
        } else {
          showStatus(picStatusEl, res.message || 'Gagal menghapus PIC.', false);
        }
      })
      .catch(function () {
        showStatus(picStatusEl, 'Terjadi kesalahan jaringan.', false);
      });
  });

  document.addEventListener('DOMContentLoaded', function () {
    fillTargets(picTargetEl);
    loadUsers();
    loadPics();
  });
})();
