package com.badaklng.kpi.controller;

import com.badaklng.kpi.config.KpiProps;
import com.badaklng.kpi.model.KpiDoc;
import com.badaklng.kpi.model.KpiTarget;
import com.badaklng.kpi.repository.KpiDao;
import com.badaklng.kpi.service.KpiAccessService;
import com.badaklng.kpi.service.KpiAuditService;
import com.badaklng.kpi.service.KpiBusyError;
import com.badaklng.kpi.service.KpiDbError;
import com.badaklng.kpi.service.KpiDocCacheService;
import com.badaklng.kpi.service.KpiDocService;
import com.badaklng.platform.security.PageAccessGuard;
import com.badaklng.platform.service.system.AppLogService;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import jakarta.servlet.http.HttpServletRequest;
import java.util.regex.Pattern;

/**
 * Unggah dan hapus dokumen. Form HTML biasa yang mengembalikan redirect +
 * flash message, bukan API JSON — tidak ada klien lain yang memakainya, dan
 * form multipart bawaan browser sudah cukup.
 *
 * <p>Dua perbedaan penting dari portal 8117:
 * <ul>
 *   <li>Identitas dari SecurityContext, bukan dari field {@code username} di
 *       body ("badge-only auth"). Seorang PIC tidak bisa lagi mengunggah atas
 *       nama orang lain dengan mengganti satu field.</li>
 *   <li>{@code year} diambil dari request. Di 8117 semuanya dipaku ke
 *       {@code kpi.year}, sehingga menulis ke tahun lain praktis rusak.</li>
 * </ul>
 * Seluruh logika transaksi (history, APP_FILE, audit) tetap memakai
 * {@link KpiDocService} hasil port apa adanya.
 */
@Controller
@RequestMapping("/doc")
public class KpiDocActionController {

    private static final byte[] PDF_MAGIC = {'%', 'P', 'D', 'F', '-'};
    /** Nama simpan — mempertahankan spasi, &amp; dan () seperti portal lama. */
    private static final Pattern UPLOAD_NAME_SAFE = Pattern.compile("[^A-Za-z0-9._ &()\\-]");

    private final KpiProps props;
    private final KpiDao dao;
    private final KpiDocService docService;
    private final KpiDocCacheService cache;
    private final KpiAuditService audit;
    private final KpiAccessService access;
    private final PageAccessGuard guard;
    private final AppLogService logService;

    public KpiDocActionController(KpiProps props, KpiDao dao, KpiDocService docService,
                                  KpiDocCacheService cache, KpiAuditService audit,
                                  KpiAccessService access, PageAccessGuard guard,
                                  AppLogService logService) {
        this.props = props;
        this.dao = dao;
        this.docService = docService;
        this.cache = cache;
        this.audit = audit;
        this.access = access;
        this.guard = guard;
        this.logService = logService;
    }

    // ── unggah ───────────────────────────────────────────────────────────────

    @PostMapping("/upload")
    public String upload(@RequestParam("year") int year,
                         @RequestParam("target_name") String target,
                         @RequestParam("period_index") int periodIndex,
                         @RequestParam(value = "pdf_file", required = false) MultipartFile file,
                         @RequestParam(value = "back", defaultValue = "upload") String back,
                         HttpServletRequest req, RedirectAttributes ra) {
        guard.requireAction(KpiUploadController.FORM_URL, "SUBMIT");

        String ip = clientIp(req);
        String ua = req.getHeader("User-Agent");
        String principal = access.currentUsername();
        target = target == null ? "" : target.trim();

        // Cek ini yang menegakkan batas per department/section. Tombol yang
        // disembunyikan di template hanya kosmetik.
        if (target.isEmpty() || !access.canUpload(target, year)) {
            audit.log("UPLOAD", "DENIED", "NO_ACL", "SESSION", principal, ip,
                    year, target, null, null, null, null, null, ua);
            return fail(ra, back, year, "Akun ini tidak punya akses untuk bagian tersebut.");
        }
        if (periodIndex < 0 || periodIndex >= props.periodList().size()) {
            return fail(ra, back, year, "Slot tujuan tidak lengkap.");
        }
        if (!targetExists(year, target)) {
            return fail(ra, back, year, "Target tidak dikenal.");
        }
        if (file == null || file.isEmpty()) {
            return fail(ra, back, year, "File PDF wajib diunggah.");
        }

        byte[] content;
        try {
            content = file.getBytes();
        } catch (Exception e) {
            return fail(ra, back, year, "File PDF gagal dibaca.");
        }
        if (!startsWith(content, PDF_MAGIC)) {
            return fail(ra, back, year, "File harus berupa PDF.");
        }
        if (content.length > props.getMaxPdfBytes()) {
            return fail(ra, back, year, "File melebihi 30 MB.");
        }

        // Label periode SELALU diturunkan di server dari kpi.periods, tidak
        // pernah dari field kiriman klien. Slot 0 mengikuti tahun yang diminta.
        String periodLabel = periodIndex == 0 ? "KPI " + year : props.periodList().get(periodIndex);

        try {
            KpiDocService.UpsertResult r = docService.upsertDoc(
                    year, target, periodIndex, periodLabel,
                    safeUploadName(file.getOriginalFilename()), "application/pdf",
                    content, principal, ip, ua);
            cache.invalidate(year);
            logService.log("UPLOAD".equals(r.action) ? "UPLOAD" : "REPLACE", "KpiDoc",
                    target + " / " + periodLabel + " (" + year + ") doc_id=" + r.docId);
            ra.addFlashAttribute("successMsg",
                    ("REPLACE".equals(r.action) ? "Dokumen diganti: " : "Dokumen diunggah: ")
                            + target + " — " + periodLabel);
        } catch (KpiBusyError e) {
            return fail(ra, back, year, "Server sedang sibuk, coba lagi.");
        } catch (KpiDbError e) {
            return fail(ra, back, year, "Gagal menyimpan ke database.");
        }
        return redirect(back, year);
    }

    // ── hapus ────────────────────────────────────────────────────────────────

    @PostMapping("/delete")
    public String delete(@RequestParam("doc_id") long docId,
                         @RequestParam(value = "back", defaultValue = "dashboard") String back,
                         HttpServletRequest req, RedirectAttributes ra) {
        String ip = clientIp(req);
        String ua = req.getHeader("User-Agent");
        String principal = access.currentUsername();

        KpiDoc meta = dao.getDocMeta(docId);
        if (meta == null || "D".equals(meta.getStatus())) {
            return fail(ra, back, null, "Dokumen tidak ditemukan.");
        }
        int year = meta.getKpiYear();

        guard.requireAction("dashboard".equals(back)
                ? KpiDashboardController.FORM_URL : KpiUploadController.FORM_URL, "DELETE");

        if (!access.canDelete(meta.getTargetName(), year)) {
            audit.log("DELETE", "DENIED", "NO_ACL", "SESSION", principal, ip,
                    year, meta.getTargetName(), null, docId, meta.getDocName(), null, null, ua);
            return fail(ra, back, year, "Akun ini tidak punya akses untuk bagian tersebut.");
        }

        try {
            docService.softDeleteDoc(docId, principal, ip, ua);
            cache.invalidate(year);
            logService.log("DELETE", "KpiDoc",
                    meta.getTargetName() + " / " + meta.getPeriodLabel()
                            + " (" + year + ") doc_id=" + docId);
            ra.addFlashAttribute("successMsg", "Dokumen dihapus: " + meta.getDocName());
        } catch (KpiDbError e) {
            return fail(ra, back, year, "Gagal menghapus dari database.");
        }
        return redirect(back, year);
    }

    // ── helper ───────────────────────────────────────────────────────────────

    /**
     * Tujuan redirect dibatasi dua nilai yang dikenal, bukan dipakai apa adanya
     * dari request — parameter "back" yang bebas adalah open redirect.
     */
    private String redirect(String back, Integer year) {
        String path = "dashboard".equals(back) ? "/dashboard" : "/upload";
        return "redirect:" + path + (year == null ? "" : "?year=" + year);
    }

    private String fail(RedirectAttributes ra, String back, Integer year, String message) {
        ra.addFlashAttribute("errorMsg", message);
        return redirect(back, year);
    }

    private boolean targetExists(int year, String target) {
        for (KpiTarget t : dao.listTargets(year)) {
            if (target.equals(t.getTargetName())) {
                return true;
            }
        }
        return false;
    }

    /** Nama asli dipertahankan, hanya karakter ilegal jadi "_". */
    static String safeUploadName(String original) {
        String orig = original == null || original.isEmpty()
                ? "dokumen.pdf" : original.replace('\\', '/');
        orig = orig.substring(orig.lastIndexOf('/') + 1);
        String safe = UPLOAD_NAME_SAFE.matcher(orig).replaceAll("_").trim();
        if (safe.isEmpty()) {
            safe = "dokumen.pdf";
        }
        if (!safe.toLowerCase().endsWith(".pdf")) {
            safe += ".pdf";
        }
        return safe;
    }

    static boolean startsWith(byte[] data, byte[] prefix) {
        if (data == null || data.length < prefix.length) {
            return false;
        }
        for (int i = 0; i < prefix.length; i++) {
            if (data[i] != prefix[i]) {
                return false;
            }
        }
        return true;
    }

    private static String clientIp(HttpServletRequest req) {
        String xff = req.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isEmpty()) {
            return xff.split(",")[0].trim();
        }
        return req.getRemoteAddr();
    }
}
