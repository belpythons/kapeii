/* =========================================================
   KpiViewer — membaca dokumen KPI tanpa meninggalkan halaman.
Ada dua wadah, MODAL dan DRAWER, tapi hanya satu subtree DOM: kelas
   .is-modal / .is-drawer yang mengubah tata letaknya. Dua wadah terpisah
   berarti dua salinan header, iframe, dan penanganan error -- semuanya
   berlipat tanpa alasan.

   Dokumen dimuat sebagai blob lebih dulu, baru diserahkan ke PDF.js:
     fetch -> cek status -> createObjectURL -> viewer.html?file=<blob>
   Portal 8117 memasang <iframe src="/api/kpi/file?id=N"> langsung dan
   harus melakukan HEAD preflight untuk menebak apakah iframe-nya akan
   kosong, karena error apa pun tetap memicu event 'load'. Dengan blob,
   statusnya sudah pasti sebelum apa pun dipasang.
   ========================================================= */
(function () {
    'use strict';

    var MODE_KEY = 'kpiViewerMode';
    var WIDTH_KEY = 'kpiViewerWidth';        // lebar panel samping (vw)
    var MODAL_KEY = 'kpiModalWidth';         // lebar jendela tengah (persen)
    /* Tiga langkah saja: lebih dari itu menuntut pengguna mengingat berapa
       kali harus menekan untuk sampai ke ukuran yang diinginkan. */
    var MODAL_STEPS = [70, 90, 100];
    var DEFAULT_WIDTH = 46;   // persen lebar viewport
    var MIN_WIDTH = 24;
    var MAX_WIDTH = 80;

    var FRAME_TIMEOUT_MS = 8000;

    var el = {};              // dikumpulkan saat DOMContentLoaded
    var objectUrl = null;     // blob aktif; wajib di-revoke
    var slots = [];           // seluruh periode unit kerja yang sedang dibuka
    var cursor = -1;          // indeks di dalam slots
    var pdfBase = '';         // path ke vendor/pdfjs, diisi dari data-pdfjs-base
    var frameTimer = null;    // pengaman kalau viewer tidak pernah selesai memuat

    // ── util ────────────────────────────────────────────────────────────────

    function releaseObjectUrl() {
        if (objectUrl) {
            URL.revokeObjectURL(objectUrl);
            objectUrl = null;
        }
    }

    function mode() {
        var m = localStorage.getItem(MODE_KEY);
        return m === 'drawer' ? 'drawer' : 'modal';
    }

    function drawerWidth() {
        var w = parseFloat(localStorage.getItem(WIDTH_KEY));
        if (!w || w < MIN_WIDTH || w > MAX_WIDTH) {
            w = DEFAULT_WIDTH;
        }
        return w;
    }

    function modalWidth() {
        var w = parseInt(localStorage.getItem(MODAL_KEY), 10);
        return MODAL_STEPS.indexOf(w) >= 0 ? w : 90;
    }

    /** Label periode: pill terisi memakai data-period, yang kosong data-period-label. */
    function labelOf(node) {
        return node.getAttribute('data-period')
            || node.getAttribute('data-period-label')
            || '';
    }

    // ── isi viewer ──────────────────────────────────────────────────────────

    function setBody(html) {
        el.body.innerHTML = html;
    }

    function showLoading() {
        setBody(
            '<div class="kpi-viewer-msg">' +
            '<div class="spinner-border text-primary" role="status"></div>' +
            '<p class="mt-3 mb-0 text-muted">Memuat dokumen&hellip;</p>' +
            '</div>');
    }

    function showError(message) {
        var p = document.createElement('p');
        p.textContent = message;          // pesan bisa memuat nama berkas
        setBody(
            '<div class="kpi-viewer-msg">' +
            '<i class="bi bi-exclamation-triangle-fill text-danger fs-1"></i>' +
            '<div class="alert alert-danger mt-3 mb-0">' + p.innerHTML + '</div>' +
            '</div>');
    }

    function mountPdf(blobUrl, slot) {
        var frame = document.createElement('iframe');
        frame.className = 'kpi-viewer-frame';
        frame.title = 'Pratinjau dokumen';
        // Skala awal mengikuti ruang yang tersedia.
        //   panel samping : page-width -- panel sempit, teks perlu selebar mungkin
        //   jendela lebar : auto -- skala bawaan PDF.js, yaitu lebar-halaman yang
        //                   dibatasi 125% supaya tidak berlebihan di layar besar
        // page-fit sengaja TIDAK dipakai untuk jendela lebar: dokumen KPI
        // berorientasi potret sedangkan jendelanya lanskap, sehingga
        // memuat-satu-halaman selalu menyisakan pita kosong kiri-kanan dan
        // membuat teksnya terlalu kecil untuk dibaca.
        frame.src = pdfBase + 'web/viewer.html?file=' + encodeURIComponent(blobUrl);
        var narrow = mode() === 'drawer' && el.root.dataset.standalone === undefined;
        frame.src += narrow ? '#zoom=page-width' : '#zoom=auto';

        clearTimeout(frameTimer);
        var clearTimer = function () { clearTimeout(frameTimer); };
        frame.addEventListener('load', clearTimer);
        document.addEventListener('webviewerloaded', clearTimer, { once: true });
        frameTimer = setTimeout(function () {
            showFallback(slot);
        }, 15000);

        setBody('');
        el.body.appendChild(frame);
    }

    /** Pesan + tautan buka di tab baru, saat pratinjau di halaman gagal. */
    function showFallback(slot) {
        var a = document.createElement('a');
        a.className = 'btn btn-primary btn-sm mt-3';
        a.target = '_blank';
        a.rel = 'noopener';
        a.href = slot.href + (slot.href.indexOf('?') < 0 ? '?' : '&') + 'dl=1';
        a.textContent = 'Buka di tab baru';

        setBody(
            '<div class="kpi-viewer-msg">' +
            '<i class="bi bi-file-earmark-pdf text-secondary fs-1"></i>' +
            '<p class="mt-3 mb-0 text-muted">Pratinjau tidak dapat ditampilkan di halaman ini.</p>' +
            '</div>');
        el.body.querySelector('.kpi-viewer-msg').appendChild(a);
    }

    function load(slot) {
        clearTimeout(frameTimer);
        releaseObjectUrl();
        showLoading();
        el.title.textContent = slot.target;
        el.subtitle.textContent = slot.label;
        el.download.href = slot.href + (slot.href.indexOf('?') < 0 ? '?' : '&') + 'dl=1';
        if (el.standalone && el.root.dataset.docUrl) {
            // <a href> sungguhan, bukan handler klik: bisa dibuka di tab baru
            // dengan klik tengah dan bisa di-bookmark.
            var baseDocUrl = el.root.dataset.docUrl;
            if (baseDocUrl.indexOf('__ID__') >= 0) {
                el.standalone.href = baseDocUrl.replace('__ID__', slot.docId);
            } else if (baseDocUrl.endsWith('/ID')) {
                el.standalone.href = baseDocUrl.substring(0, baseDocUrl.length - 2) + slot.docId;
            } else {
                el.standalone.href = baseDocUrl.replace(/\/?$/, '/') + slot.docId;
            }
        }
        renderDots();

        fetch(slot.href, { credentials: 'same-origin' })
            .then(function (res) {
                if (!res.ok) {
                    if (res.status === 403) {
                        throw new Error('Anda tidak punya akses ke dokumen ini.');
                    }
                    if (res.status === 404) {
                        throw new Error('Dokumen tidak ditemukan (mungkin sudah dihapus).');
                    }
                    throw new Error('Dokumen gagal dimuat (HTTP ' + res.status + ').');
                }
                return res.blob();
            })
            .then(function (blob) {
                objectUrl = URL.createObjectURL(blob);
                mountPdf(objectUrl, slot);
            })
            .catch(function (err) {
                showError(err.message || 'Dokumen gagal dimuat.');
            });
    }

    // ── navigasi antar periode ──────────────────────────────────────────────

    /**
     * Seluruh periode unit kerja yang sama dibaca dari DOM, bukan dari data
     * tambahan: .kpi-links sudah memuat 6 pill terurut, dan strukturnya identik
     * di grid dashboard maupun kartu halaman upload.
     */
    function collectSlots(pill) {
        var box = pill.closest('.kpi-links');
        var nodes = box ? box.querySelectorAll('[data-period-index]') : [pill];
        var out = [];
        Array.prototype.forEach.call(nodes, function (n) {
            out.push({
                index: parseInt(n.getAttribute('data-period-index'), 10) || 0,
                label: labelOf(n),
                target: n.getAttribute('data-target-name') || '',
                docId: n.getAttribute('data-doc-id'),
                href: n.getAttribute('href'),
                filled: !!n.getAttribute('data-doc-id')
            });
        });
        out.sort(function (a, b) { return a.index - b.index; });
        return out;
    }

    function renderDots() {
        el.dots.innerHTML = '';
        slots.forEach(function (s, i) {
            var b = document.createElement('button');
            b.type = 'button';
            b.className = 'kpi-viewer-dot'
                + (s.filled ? '' : ' is-empty')
                + (i === cursor ? ' is-active' : '');
            b.textContent = s.label;
            b.title = s.filled ? s.label : s.label + ' — belum ada dokumen';
            b.disabled = !s.filled;
            b.addEventListener('click', function () { goTo(i); });
            el.dots.appendChild(b);
        });
        el.prev.disabled = findNeighbour(-1) < 0;
        el.next.disabled = findNeighbour(1) < 0;
    }

    /** Indeks periode terisi berikutnya ke arah step; -1 kalau tidak ada. */
    function findNeighbour(step) {
        for (var i = cursor + step; i >= 0 && i < slots.length; i += step) {
            if (slots[i].filled) {
                return i;
            }
        }
        return -1;
    }

    function goTo(i) {
        if (i < 0 || i >= slots.length || !slots[i].filled || i === cursor) {
            return;
        }
        cursor = i;
        load(slots[cursor]);
    }

    // ── buka / tutup ────────────────────────────────────────────────────────

    function applyMode() {
        // Halaman dokumen tersendiri bukan overlay: ia MENGISI area konten.
        // Kelas mode tidak dipasang sama sekali di sana, karena
        // .is-modal.is-full lebih spesifik (0,4,0) daripada .is-standalone
        // (0,3,0) dan akan menang -- persis jebakan yang membuat panel menutupi
        // navbar dan tombol kembali.
        if (el.root.dataset.standalone !== undefined) {
            el.root.classList.remove('is-modal', 'is-drawer', 'is-full');
            el.root.classList.add('is-standalone');
            document.body.classList.remove('kpi-viewer-drawer-open');
            // Tombol lebar, ubah-tata-letak, dan "buka di halaman sendiri"
            // tidak berarti apa-apa di halaman yang MEMANG halaman sendiri.
            if (el.widthBtn) el.widthBtn.hidden = true;
            if (el.modeBtn) el.modeBtn.hidden = true;
            if (el.standalone) el.standalone.hidden = true;
            return;
        }

        var m = mode();
        el.root.classList.toggle('is-modal', m === 'modal');
        el.root.classList.toggle('is-drawer', m === 'drawer');
        document.body.classList.toggle('kpi-viewer-drawer-open',
            m === 'drawer' && !el.root.hidden);

        var modeLabel = m === 'drawer'
            ? 'Tampilkan sebagai jendela tengah'
            : 'Tampilkan sebagai panel samping';
        el.modeBtn.innerHTML = m === 'drawer'
            ? '<i class="bi bi-window-fullscreen"></i>'
            : '<i class="bi bi-layout-sidebar-reverse"></i>';
        el.modeBtn.title = modeLabel;
        el.modeBtn.setAttribute('aria-label', modeLabel);

        document.documentElement.style.setProperty('--kpi-drawer-w', drawerWidth() + 'vw');
        applyModalWidth();
        // Tombol lebar hanya relevan pada jendela tengah.
        if (el.widthBtn) {
            el.widthBtn.hidden = m !== 'modal';
        }
    }

    /** Terapkan lebar jendela tengah + perbarui label tombolnya. */
    function applyModalWidth() {
        var w = modalWidth();
        document.documentElement.style.setProperty('--kpi-modal-w', w + 'vw');
        // Tinggi mengikuti lebar supaya proporsinya wajar; pada 100% memenuhi layar.
        document.documentElement.style.setProperty('--kpi-modal-h',
            w === 100 ? '100vh' : (w === 90 ? '92vh' : '86vh'));
        el.root.classList.toggle('is-full', w === 100);
        if (el.widthBtn) {
            el.widthBtn.textContent = w + '%';
            var label = 'Lebar jendela: ' + w + '% (klik untuk mengubah)';
            el.widthBtn.title = label;
            el.widthBtn.setAttribute('aria-label', label);
        }
    }

    function initElements() {
        if (el.root) return el.root;
        el.root = document.getElementById('kpiViewer');
        if (!el.root) return null;

        pdfBase = el.root.getAttribute('data-pdfjs-base') || '';
        el.panel = el.root.querySelector('.kpi-viewer-panel');
        el.body = el.root.querySelector('.kpi-viewer-body');
        el.title = el.root.querySelector('.kpi-viewer-title');
        el.subtitle = el.root.querySelector('.kpi-viewer-subtitle');
        el.dots = el.root.querySelector('.kpi-viewer-dots');
        el.prev = el.root.querySelector('[data-viewer="prev"]');
        el.next = el.root.querySelector('[data-viewer="next"]');
        el.modeBtn = el.root.querySelector('[data-viewer="mode"]');
        el.download = el.root.querySelector('[data-viewer="download"]');
        el.grip = el.root.querySelector('.kpi-viewer-grip');
        el.widthBtn = el.root.querySelector('[data-viewer="width"]');
        el.standalone = el.root.querySelector('[data-viewer="standalone"]');

        if (el.prev) el.prev.addEventListener('click', function () { goTo(findNeighbour(-1)); });
        if (el.next) el.next.addEventListener('click', function () { goTo(findNeighbour(1)); });
        if (el.modeBtn) {
            el.modeBtn.addEventListener('click', function () {
                localStorage.setItem(MODE_KEY, mode() === 'drawer' ? 'modal' : 'drawer');
                applyMode();
                if (cursor >= 0) load(slots[cursor]);
            });
        }

        if (el.widthBtn) {
            el.widthBtn.addEventListener('click', function () {
                var next = MODAL_STEPS[(MODAL_STEPS.indexOf(modalWidth()) + 1) % MODAL_STEPS.length];
                localStorage.setItem(MODAL_KEY, next);
                applyModalWidth();
            });
        }
        var closeBtn = el.root.querySelector('[data-viewer="close"]');
        if (closeBtn) closeBtn.addEventListener('click', close);
        var backdrop = el.root.querySelector('.kpi-viewer-backdrop');
        if (backdrop) backdrop.addEventListener('click', close);

        initResize();
        applyMode();
        return el.root;
    }

    function open(pill) {
        if (!initElements()) return;
        slots = collectSlots(pill);
        var wanted = parseInt(pill.getAttribute('data-period-index'), 10) || 0;
        cursor = 0;
        for (var i = 0; i < slots.length; i++) {
            if (slots[i].index === wanted) { cursor = i; break; }
        }
        el.root.hidden = false;
        applyMode();
        load(slots[cursor]);
    }

    function close() {
        clearTimeout(frameTimer);
        if (el.root) el.root.hidden = true;
        document.body.classList.remove('kpi-viewer-drawer-open');
        setBody('');            // lepas iframe sebelum blob-nya dicabut
        releaseObjectUrl();
        slots = [];
        cursor = -1;
    }

    // ── tarik lebar drawer ──────────────────────────────────────────────────

    function initResize() {
        if (!el.grip) return;
        var dragging = false;
        el.grip.addEventListener('mousedown', function (e) {
            if (mode() !== 'drawer') return;
            dragging = true;
            e.preventDefault();
            // iframe menelan mousemove; matikan pointer-nya selama menarik.
            el.root.classList.add('is-resizing');
        });
        document.addEventListener('mousemove', function (e) {
            if (!dragging) return;
            var w = (window.innerWidth - e.clientX) / window.innerWidth * 100;
            w = Math.min(MAX_WIDTH, Math.max(MIN_WIDTH, w));
            document.documentElement.style.setProperty('--kpi-drawer-w', w + 'vw');
        });
        document.addEventListener('mouseup', function () {
            if (!dragging) return;
            dragging = false;
            el.root.classList.remove('is-resizing');
            var w = parseFloat(
                getComputedStyle(document.documentElement).getPropertyValue('--kpi-drawer-w'));
            if (w) localStorage.setItem(WIDTH_KEY, w);
        });
    }

    // ── pasang ──────────────────────────────────────────────────────────────

    document.addEventListener('DOMContentLoaded', function () {
        initElements();
    });

    // Delegasi: pill dirender server (grid) maupun template (upload) sama-sama
    // tertangani, termasuk yang muncul setelah halaman dimuat.
    document.addEventListener('click', function (e) {
        var pill = e.target.closest('[data-kpi-preview]');
        if (!pill || e.target.closest('.kpi-del-btn')) return;
        e.preventDefault();
        open(pill);
    });

    document.addEventListener('keydown', function (e) {
        if (!el.root || el.root.hidden) return;
        // Saat fokus ada di dalam iframe PDF.js, panah dipakai viewer-nya
        // sendiri untuk menggulir -- jangan direbut.
        if (document.activeElement && document.activeElement.tagName === 'IFRAME') {
            return;
        }
        if (e.key === 'Escape') {
            close();
        } else if (e.key === 'ArrowRight') {
            goTo(findNeighbour(1));
        } else if (e.key === 'ArrowLeft') {
            goTo(findNeighbour(-1));
        }
    });

    window.KpiViewer = { open: open, close: close };
})();
