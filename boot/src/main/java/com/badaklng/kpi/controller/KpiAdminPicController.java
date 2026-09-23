package com.badaklng.kpi.controller;

import com.badaklng.kpi.model.KpiPicSearchResult;
import com.badaklng.kpi.model.KpiTarget;
import com.badaklng.kpi.service.KpiAccessService;
import com.badaklng.kpi.service.KpiAdminPicService;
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
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Halaman admin "PIC Management" — setara {@code pic.html} portal 8117:
 * cari orang langsung ke data HR ({@code APP_PERSON}, lihat
 * {@link KpiAdminPicService#search}), lalu tambah/cabut department atau
 * section yang jadi tanggung jawabnya secara langsung (tanpa alur
 * pengajuan-persetujuan milik {@link KpiAdminRequestController}).
 *
 * <p>Panel "tambah" memakai daftar SUB/SECTION yang sama persis dengan
 * halaman pengajuan PIC ({@code /pic-request}) — desain checklist
 * department/section disamakan dengan modul request sesuai permintaan.
 */
@Controller
@RequestMapping("/admin/pic")
public class KpiAdminPicController {

    static final String LIST_URL = "/admin/pic";
    static final String FORM_URL = "/admin/pic/form";

    private final KpiAdminPicService adminPic;
    private final KpiPicRequestService picRequests;
    private final KpiAccessService access;
    private final PageAccessGuard guard;
    private final AppLogService logService;

    public KpiAdminPicController(KpiAdminPicService adminPic,
                                 KpiPicRequestService picRequests, KpiAccessService access,
                                 PageAccessGuard guard, AppLogService logService) {
        this.adminPic = adminPic;
        this.picRequests = picRequests;
        this.access = access;
        this.guard = guard;
        this.logService = logService;
    }

    @GetMapping
    public String list(Model model) {
        model.addAttribute("pageTitle", guard.require(LIST_URL));
        model.addAttribute("roster", adminPic.roster());
        model.addAttribute("groups", grouped());
        return "kpi/admin/pic";
    }

    /**
     * Pencarian PIC real-time (typeahead), dipanggil AJAX dari {@code pic.html}
     * — samakan kontrak dengan {@code GET /kpi/api/kpi/user/search} portal
     * 8117: badge+nama+department+posisi langsung dari data HR.
     */
    @GetMapping("/search")
    @ResponseBody
    public Map<String, Object> search(@RequestParam("q") String q) {
        guard.require(LIST_URL);
        List<KpiPicSearchResult> hits = adminPic.search(q);
        Map<String, Object> body = new LinkedHashMap<String, Object>();
        body.put("ok", true);
        body.put("query", q);
        body.put("items", hits);
        return body;
    }

    @PostMapping("/assign")
    public String assign(@RequestParam("username") String username,
                         @RequestParam(name = "fullName", required = false) String fullName,
                         @RequestParam(name = "targets", required = false) List<String> targets,
                         RedirectAttributes ra) {
        guard.requireAction(FORM_URL, "SUBMIT");
        try {
            adminPic.assign(username, fullName, targets, access.currentUsername());
            logService.log("ASSIGN", "KpiAdminPic",
                    "Menambah penanggungan PIC " + username + " untuk "
                            + (targets == null ? 0 : targets.size()) + " unit kerja");
            ra.addFlashAttribute("successMsg", "Penanggungan disimpan. Berlaku untuk semua tahun.");
        } catch (IllegalArgumentException e) {
            ra.addFlashAttribute("errorMsg", e.getMessage());
        } catch (DataAccessException e) {
            ra.addFlashAttribute("errorMsg", "Gagal menyimpan ke database. Coba lagi.");
        }
        return "redirect:/admin/pic";
    }

    @PostMapping("/revoke")
    public String revoke(@RequestParam("username") String username,
                         @RequestParam("target") String target,
                         RedirectAttributes ra) {
        guard.requireAction(FORM_URL, "SUBMIT");
        try {
            adminPic.revoke(username, target, access.currentUsername());
            logService.log("REVOKE", "KpiAdminPic",
                    "Mencabut penanggungan " + target + " dari PIC " + username);
            ra.addFlashAttribute("successMsg", "Penanggungan dicabut.");
        } catch (DataAccessException e) {
            ra.addFlashAttribute("errorMsg", "Gagal menyimpan ke database. Coba lagi.");
        }
        return "redirect:/admin/pic";
    }

    /**
     * Cabut beberapa penanggungan sekaligus (bisa lintas PIC berbeda) — satu
     * checkbox per chip department/section di {@code pic.html}, dikumpulkan
     * jadi dua array sejajar-indeks sebelum submit.
     */
    @PostMapping("/revoke-bulk")
    public String revokeBulk(@RequestParam("usernames") List<String> usernames,
                             @RequestParam("targets") List<String> targets,
                             RedirectAttributes ra) {
        guard.requireAction(FORM_URL, "SUBMIT");
        try {
            adminPic.revokeMany(usernames, targets, access.currentUsername());
            logService.log("REVOKE", "KpiAdminPic",
                    "Mencabut " + targets.size() + " penanggungan sekaligus");
            ra.addFlashAttribute("successMsg", targets.size() + " penanggungan dicabut.");
        } catch (IllegalArgumentException e) {
            ra.addFlashAttribute("errorMsg", e.getMessage());
        } catch (DataAccessException e) {
            ra.addFlashAttribute("errorMsg", "Gagal menyimpan ke database. Coba lagi.");
        }
        return "redirect:/admin/pic";
    }

    /**
     * Department -> section-nya, dikelompokkan per divisi — SAMA PERSIS
     * dengan {@code KpiPicRequestController.grouped()} (duplikasi kecil murni
     * tampilan, bukan logika akses, jadi sengaja tidak diekstrak menjadi
     * dependensi bersama).
     */
    private List<Group> grouped() {
        Map<String, Group> byDivision = new LinkedHashMap<String, Group>();
        List<KpiTarget> targets = picRequests.selectableTargets();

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
