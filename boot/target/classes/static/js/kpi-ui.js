/* =========================================================
   KpiUi — dialog konfirmasi dan aksi pill, dipakai bersama.

   Sebelumnya tiga blok Swal.fire yang hampir sama disalin ke
   upload.html, dashboard.html, dan admin/request.html, dengan
   confirmButtonColor di-hardcode; sementara pic-request.html
   tidak menyetelnya sama sekali sehingga memakai biru bawaan
   SweetAlert. Tiga warna tombol konfirmasi dalam satu aplikasi.

   Aksi pill juga dipasang di sini sebagai listener terdelegasi,
   bukan onclick inline: markup pill kini dihasilkan
   KpiGridHtmlRenderer di sisi server, yang tidak menulis onclick.
   ========================================================= */
(function () {
    'use strict';

    /* Diambil dari --red-600 milik kpi-grid.css. SweetAlert tidak bisa membaca
       custom property yang di-scope ke .kpi-grid, jadi nilainya dibaca dari
       :root saat tersedia dan jatuh ke literal yang sama bila tidak. */
    var DANGER = (getComputedStyle(document.documentElement)
        .getPropertyValue('--kpi-danger') || '').trim() || '#c81e2c';

    function confirm(opts) {
        return Swal.fire({
            title: opts.title,
            text: opts.text,
            icon: opts.icon || 'warning',
            showCancelButton: true,
            confirmButtonText: opts.confirmText || 'Hapus',
            cancelButtonText: 'Batal',
            confirmButtonColor: opts.danger === false ? undefined : DANGER
        }).then(function (r) {
            if (r.isConfirmed && typeof opts.onConfirm === 'function') {
                opts.onConfirm(r);
            }
            return r;
        });
    }

    function submitWith(formId, fields) {
        var form = document.getElementById(formId);
        if (!form) return;
        Object.keys(fields).forEach(function (id) {
            var el = document.getElementById(id);
            if (el) el.value = fields[id];
        });
        form.submit();
    }

    /* Jaring pengaman: buang backdrop yatim.

       Backdrop Bootstrap dipasang sebagai anak <body>, sedangkan modalnya bisa
       berada di dalam kontainer lain. Kalau show() gagal separuh jalan --
       misalnya dipanggil saat dokumen belum selesai di-parse -- backdrop-nya
       tertinggal tanpa modal yang terlihat, dan layar jadi gelap serta seluruh
       klik tertelan tanpa ada cara keluar.

       Ini terjadi sungguhan pada pop-up penolakan PIC. Penyebab utamanya sudah
       diperbaiki (modal dipindah ke level body dan ditampilkan setelah DOM
       siap), tapi pemeriksaan ini tetap ada supaya satu kegagalan tak terduga
       tidak pernah lagi mengunci halaman. */
    document.addEventListener('DOMContentLoaded', function () {
        setTimeout(function () {
            var backdrops = document.querySelectorAll('.modal-backdrop');
            if (!backdrops.length) return;
            var adaModalTerbuka = document.querySelector('.modal.show');
            if (adaModalTerbuka) return;
            backdrops.forEach(function (b) { b.remove(); });
            document.body.classList.remove('modal-open');
            document.body.style.removeProperty('overflow');
            document.body.style.removeProperty('padding-right');
        }, 400);   // beri waktu modal yang memang sedang dibuka untuk memasang .show
    });

    // ── Hapus dokumen ───────────────────────────────────────────────────────
    // Satu handler untuk Dashboard dan Upload: keduanya kini memakai markup
    // pill yang sama, jadi perilakunya tidak boleh berbeda.
    document.addEventListener('click', function (e) {
        var btn = e.target.closest('.kpi-del-btn');
        if (!btn) return;
        e.preventDefault();
        e.stopPropagation();

        var wrap = btn.closest('.kpi-pill-wrap');
        var pill = wrap ? wrap.querySelector('.kpi-pill') : null;
        var targetName = (pill && pill.getAttribute('data-target-name')) || '';
        confirm({
            title: 'Hapus dokumen?',
            text: (pill && pill.getAttribute('title')) || 'dokumen ini',
            onConfirm: function () {
                if (targetName) {
                    sessionStorage.setItem('kpi_last_upload_target', targetName);
                    var wrapper = document.getElementById('page-content-wrapper');
                    var scrollY = wrapper && wrapper.scrollTop ? wrapper.scrollTop : window.scrollY;
                    sessionStorage.setItem('kpi_last_scroll_y', String(scrollY));
                }
                submitWith('deleteForm', { delDocId: btn.getAttribute('data-doc-id') });
            }
        });
    });

    // ── Slot kosong ─────────────────────────────────────────────────────────
    // Di Upload membuka modal unggah; di Dashboard mengarahkan ke Upload
    // supaya unggah selalu lewat satu jalur. Yang ber-atribut disabled tidak
    // pernah sampai ke sini -- browser tidak mengirim event klik dari tombol
    // yang disabled.
    document.addEventListener('click', function (e) {
        var pill = e.target.closest('button.kpi-pill.is-empty');
        if (!pill || pill.disabled) return;
        e.preventDefault();
        e.stopPropagation();

        if (typeof window.kpiOpenUpload === 'function') {
            window.kpiOpenUpload(pill);
        } else if (window.KPI_UPLOAD_URL) {
            var y = document.getElementById('kpiYear');
            window.location.href = window.KPI_UPLOAD_URL + (y ? '?year=' + y.value : '');
        }
    });

    // ── Input persen Capaian ────────────────────────────────────────────────
    // "85" -> "85.00%", "105.5" -> "105.50%" saat blur jika angka valid.
    document.addEventListener('blur', function (e) {
        if (!e.target.classList || !e.target.classList.contains('kpi-percent-input')) return;
        var raw = e.target.value.trim();
        if (raw === '') return;
        var clean = raw.endsWith('%') ? raw.slice(0, -1).trim() : raw;
        var num = parseFloat(clean.replace(',', '.'));
        if (!isNaN(num) && num >= 0) {
            e.target.value = num.toFixed(2) + '%';
        } else if (!raw.endsWith('%')) {
            e.target.value = raw + '%';
        }
    }, true);

    window.KpiUi = { confirm: confirm, submitWith: submitWith };
})();
