package com.badaklng.kpi.controller;

import com.badaklng.kpi.config.KpiProps;
import com.badaklng.kpi.model.KpiDoc;
import com.badaklng.kpi.repository.KpiDao;
import com.badaklng.kpi.service.KpiAccessService;
import com.badaklng.kpi.service.KpiDocCacheService;
import com.badaklng.kpi.service.KpiGridHtmlRenderer;
import com.badaklng.platform.security.PageAccessGuard;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import jakarta.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Halaman dokumen tersendiri — satu dokumen memenuhi halaman, dengan URL yang
 * bisa di-bookmark dan dibagikan.
 *
 * <p>Dipasang di bawah {@code /dashboard} dan memakai hak baca halaman itu:
 * ini memang tampilan dokumen milik Dashboard, jadi tidak perlu baris
 * {@code app_page} baru maupun perubahan database. Cakupan aksesnya sama
 * dengan {@code /api/kpi/file} yang sudah ada — setiap pengguna yang login
 * boleh membaca dokumen mana pun; batas per unit kerja hanya berlaku untuk
 * mengunggah dan menghapus.
 *
 * <p>Navigasi antar periode tidak ditulis ulang di sini. Halaman ini merender
 * blok {@code .kpi-links} yang sama dengan grid (tersembunyi) lewat
 * {@link KpiGridHtmlRenderer#renderLinks}, lalu {@code kpi-viewer.js} membaca
 * daftar periodenya dari DOM persis seperti di Dashboard.
 */
@Controller
public class KpiDocViewController {

    private final KpiDao dao;
    private final KpiProps props;
    private final KpiDocCacheService docCache;
    private final KpiGridHtmlRenderer renderer;
    private final KpiAccessService access;
    private final PageAccessGuard guard;

    public KpiDocViewController(KpiDao dao, KpiProps props, KpiDocCacheService docCache,
                                KpiGridHtmlRenderer renderer, KpiAccessService access,
                                PageAccessGuard guard) {
        this.dao = dao;
        this.props = props;
        this.docCache = docCache;
        this.renderer = renderer;
        this.access = access;
        this.guard = guard;
    }

    @GetMapping({"/dashboard/doc/{docId}", "/doc/{docId}"})
    public String view(@PathVariable("docId") String docIdRaw, HttpServletRequest req,
                       Model model, RedirectAttributes ra) {
        // /dashboard/doc/{id} kini publik juga (lihat SecurityConfig); guard.require()
        // hanya bermakna untuk sesi yang login -- lihat komentar sama di
        // KpiDashboardController.dashboard().
        boolean authenticated = req.getUserPrincipal() != null;
        if (authenticated) {
            guard.require(KpiDashboardController.LIST_URL);
        }

        long docId;
        try {
            docId = Long.parseLong(docIdRaw);
        } catch (NumberFormatException e) {
            ra.addFlashAttribute("errorMsg", "Dokumen tidak ditemukan atau sudah dihapus.");
            return "redirect:/dashboard";
        }

        KpiDoc meta = dao.getDocMeta(docId);
        if (meta == null || "D".equals(meta.getStatus())) {
            // Kembali ke Dashboard dengan penjelasan, bukan halaman 404 buntu:
            // URL halaman ini bisa di-bookmark dan dibagikan, jadi penyebab
            // paling lazim adalah dokumennya sudah dihapus -- dan yang dibutuhkan
            // pengguna saat itu adalah kembali ke daftarnya.
            // (ResponseStatusException tidak dipakai: GlobalExceptionHandler
            // platform menangkapnya lebih dulu dan mengubahnya jadi 500.)
            ra.addFlashAttribute("errorMsg",
                    "Dokumen tidak ditemukan atau sudah dihapus.");
            return "redirect:/dashboard";
        }

        int year = meta.getKpiYear();
        String target = meta.getTargetName();
        List<String> periods = periodsFor(year);

        model.addAttribute("pageTitle", target);
        model.addAttribute("doc", meta);
        model.addAttribute("year", year);
        model.addAttribute("targetName", target);
        model.addAttribute("periodLabel", labelFor(periods, meta));
        model.addAttribute("authenticated", authenticated);
        // Blok pill yang sama dengan grid, dirender tersembunyi: sumber daftar
        // periode untuk tombol navigasi di dalam viewer.
        model.addAttribute("linksHtml", renderer.renderLinks(
                target, periods, docsFor(year, target),
                req.getContextPath() + "/api/kpi",
                access.canDelete(target, year)));
        return "kpi/doc";
    }

    // ── helper ───────────────────────────────────────────────────────────────

    /** Slot 0 diturunkan ulang jadi "KPI &lt;tahun&gt;", seperti di Dashboard. */
    private List<String> periodsFor(int year) {
        List<String> periods = new ArrayList<String>(props.periodList());
        if (!periods.isEmpty()) {
            periods.set(0, "KPI " + year);
        }
        return periods;
    }

    /**
     * Label periode diambil dari daftar terkonfigurasi, bukan dari
     * {@code PERIOD_LABEL} di baris dokumen: baris lama bisa menyimpan label
     * tahun yang berbeda, dan yang ditampilkan harus konsisten dengan grid.
     */
    private String labelFor(List<String> periods, KpiDoc meta) {
        int i = meta.getPeriodIndex();
        if (i >= 0 && i < periods.size()) {
            return periods.get(i);
        }
        return meta.getPeriodLabel();
    }

    /** periodIndex -> item dokumen, hanya untuk satu unit kerja. */
    @SuppressWarnings("unchecked")
    private Map<Integer, Map<String, Object>> docsFor(int year, String target) {
        Map<String, Object> body = docCache.getDocs(year);
        List<Map<String, Object>> items =
                (List<Map<String, Object>>) body.getOrDefault("items", Collections.emptyList());
        Map<Integer, Map<String, Object>> out = new HashMap<Integer, Map<String, Object>>();
        for (Map<String, Object> it : items) {
            Object tn = it.get("target_name");
            Object pi = it.get("period_index");
            if (tn != null && pi != null && target.equals(String.valueOf(tn))) {
                out.put(((Number) pi).intValue(), it);
            }
        }
        return out;
    }
}
