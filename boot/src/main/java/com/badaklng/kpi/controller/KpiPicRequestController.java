package com.badaklng.kpi.controller;

import com.badaklng.kpi.model.KpiTarget;
import com.badaklng.kpi.service.KpiAccessService;
import com.badaklng.kpi.service.KpiPicRequestService;
import com.badaklng.platform.security.PageAccessGuard;
import com.badaklng.platform.service.system.AppLogService;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Halaman pengajuan PIC — daftar centang department &amp; section bergaya
 * "scopes" pada halaman personal access token GitHub: department sebagai induk
 * tebal, section-nya menjorok di bawahnya.
 *
 * <p>Mencentang department TIDAK otomatis mencentang section-nya: di sistem ini
 * dokumen department dan dokumen section adalah slot terpisah, jadi keduanya
 * memang penanggungan yang berbeda.
 */
@Controller
public class KpiPicRequestController {

    static final String PAGE_URL = "/pic-request";

    private final KpiPicRequestService requests;
    private final KpiAccessService access;
    private final PageAccessGuard guard;
    private final AppLogService logService;

    public KpiPicRequestController(KpiPicRequestService requests, KpiAccessService access,
                                   PageAccessGuard guard, AppLogService logService) {
        this.requests = requests;
        this.access = access;
        this.guard = guard;
        this.logService = logService;
    }

    @GetMapping("/pic-request")
    public String form(Model model) {
        model.addAttribute("pageTitle", guard.require(PAGE_URL));
        model.addAttribute("pending", requests.pendingOf(access.currentUsername()));
        model.addAttribute("groups", grouped());
        return "kpi/pic-request";
    }

    @PostMapping("/pic-request")
    public String submit(@RequestParam(name = "targets", required = false) List<String> targets,
                         RedirectAttributes ra) {
        guard.requireAction(PAGE_URL, "SUBMIT");
        String username = access.currentUsername();
        try {
            long reqId = requests.submit(username, targets, username);
            logService.log("SUBMIT", "KpiPicRequest",
                    "Pengajuan PIC #" + reqId + " oleh " + username
                            + " untuk " + (targets == null ? 0 : targets.size()) + " unit kerja");
            ra.addFlashAttribute("successMsg",
                    "Pengajuan terkirim. Menunggu persetujuan administrator.");
        } catch (IllegalArgumentException | IllegalStateException e) {
            ra.addFlashAttribute("errorMsg", e.getMessage());
            return "redirect:/pic-request";
        } catch (DataAccessException e) {
            ra.addFlashAttribute("errorMsg", "Gagal menyimpan pengajuan ke database. Coba lagi.");
            return "redirect:/pic-request";
        }
        return "redirect:/upload";
    }

    /** Menutup pop-up penolakan agar tidak muncul lagi di login berikutnya. */
    @PostMapping("/pic-request/ack")
    public String acknowledge(@RequestParam("reqId") long reqId) {
        requests.acknowledge(reqId, access.currentUsername());
        return "redirect:/upload";
    }

    /**
     * Department -> section-nya, dikelompokkan lagi per divisi supaya daftarnya
     * terbaca seperti struktur organisasi, bukan daftar datar 40-an baris.
     */
    private List<Group> grouped() {
        Map<String, Group> byDivision = new LinkedHashMap<String, Group>();
        List<KpiTarget> targets = requests.selectableTargets();

        for (KpiTarget t : targets) {
            if (!"MAIN".equals(t.getRowLevel())) {
                continue;
            }
            String div = t.getDivision() == null || t.getDivision().trim().isEmpty()
                    ? t.getTargetName()
                    : t.getDivision();
            Group g = byDivision.get(div);
            if (g == null) {
                g = new Group(div);
                byDivision.put(div, g);
            }
            g.departments.add(new Department(t));
        }
        for (KpiTarget t : targets) {
            if (!"SUB".equals(t.getRowLevel())) {
                continue;
            }
            String div = t.getDivision() == null || t.getDivision().trim().isEmpty()
                    ? (t.getParentTarget() != null ? t.getParentTarget() : "LAINNYA")
                    : t.getDivision();
            Group g = byDivision.get(div);
            if (g == null) {
                g = new Group(div);
                byDivision.put(div, g);
            }
            g.departments.add(new Department(t));
        }
        for (KpiTarget t : targets) {
            if (!"SECTION".equals(t.getRowLevel())) {
                continue;
            }
            boolean placed = false;
            for (Group g : byDivision.values()) {
                for (Department d : g.departments) {
                    if (d.target.getTargetName().equals(t.getParentTarget())) {
                        d.sections.add(t);
                        placed = true;
                        break;
                    }
                }
                if (placed) break;
            }
            if (!placed) {
                // Section yatim (parent tidak ada / bukan SUB). Tetap ditawarkan
                // sebagai department semu daripada hilang diam-diam dari daftar.
                String div = t.getDivision() == null || t.getDivision().trim().isEmpty() ? "LAINNYA" : t.getDivision();
                Group g = byDivision.get(div);
                if (g == null) {
                    g = new Group(div);
                    byDivision.put(div, g);
                }
                g.departments.add(new Department(t));
            }
        }
        for (KpiTarget t : targets) {
            if ("MAIN".equals(t.getRowLevel()) || "SUB".equals(t.getRowLevel()) || "SECTION".equals(t.getRowLevel())) {
                continue;
            }
            String div = t.getDivision() == null || t.getDivision().trim().isEmpty() ? "LAINNYA" : t.getDivision();
            Group g = byDivision.get(div);
            if (g == null) {
                g = new Group(div);
                byDivision.put(div, g);
            }
            g.departments.add(new Department(t));
        }
        return new ArrayList<Group>(byDivision.values());
    }

    public static class Group {
        private final String division;
        private final List<Department> departments = new ArrayList<Department>();

        Group(String division) { this.division = division; }

        public String getDivision() { return division; }
        public List<Department> getDepartments() { return departments; }
    }

    public static class Department {
        private final KpiTarget target;
        private final List<KpiTarget> sections = new ArrayList<KpiTarget>();

        Department(KpiTarget target) { this.target = target; }

        public KpiTarget getTarget() { return target; }
        public List<KpiTarget> getSections() { return sections; }
        public String getName() { return target.getTargetName(); }
    }
}
