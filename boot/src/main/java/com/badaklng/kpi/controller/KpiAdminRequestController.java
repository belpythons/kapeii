package com.badaklng.kpi.controller;

import com.badaklng.kpi.service.KpiAccessService;
import com.badaklng.kpi.service.KpiPicRequestService;
import com.badaklng.platform.security.PageAccessGuard;
import com.badaklng.platform.service.system.AppLogService;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

/**
 * Halaman "Requested" — daftar pengajuan PIC untuk disetujui atau ditolak.
 *
 * <p>Hanya admin: {@code /admin/**} sudah dibatasi ROLE_ADMIN/ROLE_SYSADM di
 * SecurityConfig, dan {@link PageAccessGuard} mengecek ulang lewat app_role_page.
 */
@Controller
@RequestMapping("/admin/request")
public class KpiAdminRequestController {

    static final String LIST_URL = "/admin/request";
    static final String FORM_URL = "/admin/request/form";

    private final KpiPicRequestService requests;
    private final KpiAccessService access;
    private final PageAccessGuard guard;
    private final AppLogService logService;

    public KpiAdminRequestController(KpiPicRequestService requests, KpiAccessService access,
                                     PageAccessGuard guard, AppLogService logService) {
        this.requests = requests;
        this.access = access;
        this.guard = guard;
        this.logService = logService;
    }

    @GetMapping
    public String list(@RequestParam(name = "status", required = false) String status, Model model) {
        model.addAttribute("pageTitle", guard.require(LIST_URL));
        model.addAttribute("status", status == null ? "" : status);
        model.addAttribute("requests", requests.list(status));
        return "kpi/admin/request";
    }

    @PostMapping("/approve")
    public String approve(@RequestParam("reqId") long reqId,
                          @RequestParam(name = "targets", required = false) List<String> targets,
                          RedirectAttributes ra) {
        guard.requireAction(FORM_URL, "SUBMIT");
        try {
            requests.approve(reqId, targets, access.currentUsername());
            logService.log("APPROVE", "KpiPicRequest",
                    "Menyetujui pengajuan PIC #" + reqId
                            + " untuk " + (targets == null ? 0 : targets.size()) + " unit kerja");
            ra.addFlashAttribute("successMsg",
                    "Pengajuan disetujui. Hak akses berlaku untuk semua tahun.");
        } catch (IllegalArgumentException e) {
            ra.addFlashAttribute("errorMsg", e.getMessage());
        } catch (DataAccessException e) {
            // Kegagalan DB dikembalikan sebagai pesan di halaman ini. Membiarkannya
            // naik jadi 500 tidak membantu: template error platform sendiri ikut
            // gagal karena appParams tidak tersedia di jalur exception handler.
            ra.addFlashAttribute("errorMsg",
                    "Gagal menyimpan persetujuan ke database. Pengajuan tetap berstatus menunggu.");
        }
        return "redirect:/admin/request";
    }

    @PostMapping("/reject")
    public String reject(@RequestParam("reqId") long reqId,
                         @RequestParam(name = "reason", required = false) String reason,
                         RedirectAttributes ra) {
        guard.requireAction(FORM_URL, "SUBMIT");
        try {
            requests.reject(reqId, reason, access.currentUsername());
            logService.log("REJECT", "KpiPicRequest", "Menolak pengajuan PIC #" + reqId);
            ra.addFlashAttribute("successMsg",
                    "Pengajuan ditolak. Alasannya akan muncul di akun pengaju saat login.");
        } catch (IllegalArgumentException e) {
            ra.addFlashAttribute("errorMsg", e.getMessage());
        } catch (DataAccessException e) {
            ra.addFlashAttribute("errorMsg", "Gagal menyimpan penolakan ke database.");
        }
        return "redirect:/admin/request";
    }
}
