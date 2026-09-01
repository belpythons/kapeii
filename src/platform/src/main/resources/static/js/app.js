/* ============================================
   MyApps — Application JavaScript
   ============================================ */

// Attach CSRF token to every non-GET jQuery AJAX request
(function () {
    var token  = document.querySelector('meta[name="_csrf"]');
    var header = document.querySelector('meta[name="_csrf_header"]');
    if (token && header) {
        $.ajaxSetup({
            beforeSend: function (xhr, settings) {
                if (!/^(GET|HEAD|OPTIONS|TRACE)$/i.test(settings.type)) {
                    xhr.setRequestHeader(header.getAttribute('content'), token.getAttribute('content'));
                }
            }
        });
    }
}());

document.addEventListener('DOMContentLoaded', function () {

    // ---- Sidebar toggle ----
    const toggleBtn = document.getElementById('sidebarToggle');
    if (toggleBtn) {
        toggleBtn.addEventListener('click', function () {
            document.body.classList.toggle('sidebar-collapsed');
        });
    }

    // ---- DataTables: enable responsive by default ----
    if (typeof $.fn !== 'undefined' && $.fn.dataTable) {
        $.fn.dataTable.defaults.responsive = true;
    }

    // ---- Auto-dismiss alerts after 4s ----
    document.querySelectorAll('.alert.alert-dismissible').forEach(function (alert) {
        setTimeout(function () {
            const bsAlert = bootstrap.Alert.getOrCreateInstance(alert);
            if (bsAlert) bsAlert.close();
        }, 4000);
    });

    // ---- Flatpickr: replace native date/time inputs with localized picker ----
    if (typeof flatpickr !== 'undefined') {
        // Set Indonesian as the default locale (loaded via /vendor/flatpickr/l10n/id.js)
        if (flatpickr.l10ns && flatpickr.l10ns.id) {
            flatpickr.localize(flatpickr.l10ns.id);
        }

        // ISO format on the wire (matches backend SimpleDateFormat("yyyy-MM-dd")),
        // friendly format on screen.
        const fpDateOpts = {
            dateFormat: 'Y-m-d',
            altInput:   true,
            altFormat:  'd M Y',
            allowInput: true
        };
        const fpDateTimeOpts = {
            enableTime: true,
            time_24hr:  true,
            dateFormat: 'Y-m-d H:i',
            altInput:   true,
            altFormat:  'd M Y H:i',
            allowInput: true
        };
        const fpTimeOpts = {
            enableTime: true,
            noCalendar: true,
            time_24hr:  true,
            dateFormat: 'H:i'
        };

        // Convert any explicit native pickers to text + flatpickr
        document.querySelectorAll(
            'input[type="date"], input[type="datetime-local"], input[type="time"]'
        ).forEach(function (el) {
            var t = el.getAttribute('type');
            el.setAttribute('type', 'text');
            if (t === 'date')             flatpickr(el, fpDateOpts);
            else if (t === 'datetime-local') flatpickr(el, fpDateTimeOpts);
            else if (t === 'time')        flatpickr(el, fpTimeOpts);
        });

        // data-flatpickr="date|datetime|time" opt-in for text inputs
        document.querySelectorAll('input[data-flatpickr]').forEach(function (el) {
            switch (el.getAttribute('data-flatpickr')) {
                case 'date':     flatpickr(el, fpDateOpts);     break;
                case 'datetime': flatpickr(el, fpDateTimeOpts); break;
                case 'time':     flatpickr(el, fpTimeOpts);     break;
            }
        });
    }

    // ---- Active sidebar link highlighting ----
    const currentPath = window.location.pathname;
    document.querySelectorAll('.sidebar-leaf').forEach(function (link) {
        if (link.getAttribute('href') && currentPath.startsWith(link.getAttribute('href'))) {
            link.classList.add('text-white', 'fw-semibold');
            link.style.background = 'rgba(255,255,255,0.15)';
            // expand parent collapse if inside one
            let parent = link.closest('.collapse');
            while (parent) {
                parent.classList.add('show');
                const trigger = document.querySelector('[href="#' + parent.id + '"]');
                if (trigger) trigger.setAttribute('aria-expanded', 'true');
                parent = parent.parentElement.closest('.collapse');
            }
        }
    });

});
