package com.badaklng.kpi.controller;

import com.badaklng.kpi.config.KpiProps;
import com.badaklng.kpi.model.KpiPicRequest;
import com.badaklng.kpi.repository.KpiDao;
import com.badaklng.kpi.service.KpiAccessService;
import com.badaklng.kpi.service.KpiAuditService;
import com.badaklng.kpi.service.KpiCapaianService;
import com.badaklng.kpi.service.KpiPicRequestService;
import com.badaklng.platform.security.PageAccessGuard;
import com.badaklng.platform.service.system.AppLogService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import jakarta.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Halaman Capaian KPI — pelaporan capaian TW &amp; tanggal Performance
 * Dialogue per unit kerja, dibatasi ke unit kerja yang menjadi tanggungan
 * user (KPI_ACL_TARGET_T, CAN_UPLOAD -- tidak ada kolom ACL baru), persis
 * mekanisme halaman Upload File.
 *
 * <p>List (GET /capaian) dan aksi tulis (POST /capaian/save) sengaja
 * digabung satu kelas -- pola gabungan KpiUploadController +
 * KpiDocActionController, bukan dua kelas terpisah seperti aslinya: modul ini
 * hanya punya satu aksi tulis (simpan), tidak ada berkas/riwayat/kuota
 * konkurensi yang butuh service transaksi terpisah seperti dokumen.
 */
@Controller
public class KpiCapaianController {

    static final String LIST_URL = "/capaian";
    static final String FORM_URL = "/capaian/form";

    private final KpiDao dao;
    private final KpiProps props;
    private final KpiAccessService access;
    private final KpiCapaianService capaianService;
    private final KpiPicRequestService requests;
    private final KpiAuditService audit;
    private final PageAccessGuard guard;
    private final AppLogService logService;

    public KpiCapaianController(KpiDao dao, KpiProps props, KpiAccessService access,
                               KpiCapaianService capaianService, KpiPicRequestService requests,
                               KpiAuditService audit, PageAccessGuard guard, AppLogService logService) {
        this.dao = dao;
        this.props = props;
        this.access = access;
        this.capaianService = capaianService;
        this.requests = requests;
        this.audit = audit;
        this.guard = guard;
        this.logService = logService;
    }

    @GetMapping("/capaian")
    public String page(@RequestParam(name = "year", required = false) Integer yearParam, Model model) {
        model.addAttribute("pageTitle", guard.require(LIST_URL));

        String username = access.currentUsername();
        List<Integer> years = years();
        int year = yearParam != null && years.contains(yearParam) ? yearParam : years.get(0);

        model.addAttribute("year", year);
        model.addAttribute("years", years);
        model.addAttribute("isAdmin", access.isAdmin());

        // Pop-up penolakan: satu alur "Request PIC" dipakai bersama Upload,
        // jangan diduplikasi -- lihat KpiPicRequestService.
        model.addAttribute("rejection", requests.unseenRejection(username));

        List<KpiCapaianService.Row> rows = capaianService.myRows(year);
        model.addAttribute("rows", rows);

        if (rows.isEmpty()) {
            KpiPicRequest pending = requests.pendingOf(username);
            model.addAttribute("pending", pending);
        }
        return "kpi/capaian";
    }

    @PostMapping("/capaian/save")
    public String save(@RequestParam("year") int year,
                       @RequestParam("target_name") String target,
                       @RequestParam(value = "capaian_tw1", required = false) String tw1,
                       @RequestParam(value = "capaian_tw2", required = false) String tw2,
                       @RequestParam(value = "capaian_tw3", required = false) String tw3,
                       @RequestParam(value = "capaian_tw4", required = false) String tw4,
                       @RequestParam(value = "dialog_tw1_date", required = false) String dialogTw1,
                       @RequestParam(value = "dialog_tw2_date", required = false) String dialogTw2,
                       @RequestParam(value = "dialog_tw3_date", required = false) String dialogTw3,
                       @RequestParam(value = "dialog_tw4_date", required = false) String dialogTw4,
                       HttpServletRequest req, RedirectAttributes ra) {
        guard.requireAction(FORM_URL, "SUBMIT");

        String ip = clientIp(req);
        String ua = req.getHeader("User-Agent");
        String principal = access.currentUsername();
        target = target == null ? "" : target.trim();

        // Cek ini yang menegakkan batas per unit kerja. Tombol yang
        // disembunyikan di template hanya kosmetik -- lihat
        // KpiDocActionController.upload untuk pola yang sama persis.
        if (target.isEmpty() || !access.canUpload(target, year)) {
            audit.log("UPDATE", "DENIED", "NO_ACL", "SESSION", principal, ip,
                    year, target, null, null, null, null, null, ua);
            return fail(ra, year, "Akun ini tidak punya akses untuk bagian tersebut.");
        }

        try {
            capaianService.save(year, target, tw1, tw2, tw3, tw4, dialogTw1, dialogTw2, dialogTw3, dialogTw4, principal);
        } catch (IllegalArgumentException e) {
            return fail(ra, year, e.getMessage());
        } catch (Exception e) {
            audit.log("UPDATE", "ERROR", null, null, principal, ip, year, target,
                    null, null, null, null, String.valueOf(e), ua);
            return fail(ra, year, "Gagal menyimpan ke database.");
        }

        audit.log("UPDATE", "OK", null, null, principal, ip, year, target, null, null, null, null, null, ua);
        logService.log("UPDATE", "KpiCapaian", target + " (" + year + ")");
        ra.addFlashAttribute("successMsg", "Capaian disimpan: " + target);
        return "redirect:/capaian?year=" + year;
    }

    // ── helper ───────────────────────────────────────────────────────────────

    private String fail(RedirectAttributes ra, int year, String message) {
        ra.addFlashAttribute("errorMsg", message);
        return "redirect:/capaian?year=" + year;
    }

    private List<Integer> years() {
        List<Integer> years = dao.listYears();
        if (years.isEmpty()) {
            years = new ArrayList<>(Collections.singletonList(props.getYear()));
        }
        return years;
    }

    private static String clientIp(HttpServletRequest req) {
        String xff = req.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isEmpty()) {
            return xff.split(",")[0].trim();
        }
        return req.getRemoteAddr();
    }
}
