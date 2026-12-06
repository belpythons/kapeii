package com.badaklng.kpi.controller;

import com.badaklng.kpi.config.KpiProps;
import com.badaklng.kpi.model.KpiDoc;
import com.badaklng.kpi.repository.KpiDao;
import com.badaklng.kpi.service.KpiAccessService;
import com.badaklng.kpi.service.KpiAuditService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;
import java.util.regex.Pattern;

/**
 * Penyajian berkas dokumen. URL-nya sengaja dipertahankan sama dengan portal
 * 8117 ({@code /api/kpi/file?id=..&dl=1}) karena {@code KpiGridHtmlRenderer}
 * hasil port menghasilkan tautan dengan bentuk itu.
 *
 * <p>Bedanya: di sini endpoint ini butuh sesi login. SecurityConfig mewajibkan
 * authenticated untuk semua URL selain /login dan aset statis, jadi catatan
 * audit memuat username sungguhan alih-alih "anonymous".
 */
@RestController
@RequestMapping("/api/kpi")
public class KpiFileController {

    /** Nama untuk header Content-Disposition — ASCII aman saja. */
    private static final Pattern FILE_NAME_SAFE = Pattern.compile("[^A-Za-z0-9._-]");

    private final KpiProps props;
    private final KpiDao dao;
    private final KpiAuditService audit;
    private final KpiAccessService access;

    public KpiFileController(KpiProps props, KpiDao dao, KpiAuditService audit,
                             KpiAccessService access) {
        this.props = props;
        this.dao = dao;
        this.audit = audit;
        this.access = access;
    }

    @GetMapping("/file")
    public ResponseEntity<?> file(@RequestParam(name = "id", required = false) String idRaw,
                                  @RequestParam(name = "dl", defaultValue = "0") String dl,
                                  HttpServletRequest req) {
        long docId;
        try {
            docId = Long.parseLong(idRaw);
        } catch (NumberFormatException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }

        KpiDoc meta = dao.getDocMeta(docId);
        if (meta == null || "D".equals(meta.getStatus())) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
        // Bytes-nya ada di APP_FILE (via APP_FILE_ID); DOC_FILE lama tetap
        // dilayani sebagai fallback untuk baris pra-migrasi.
        KpiDao.KpiBlob blob = dao.getDocBlob(docId);
        if (blob == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }

        boolean download = "1".equals(dl);
        String safeName = FILE_NAME_SAFE.matcher(
                blob.docName == null ? "dokumen.pdf" : blob.docName).replaceAll("_");
        String contentType = blob.contentType == null ? "application/pdf" : blob.contentType;

        // Unduhan SELALU dicatat; tampilan hanya bila kpi.log-views=true.
        if (download || props.isLogViews()) {
            audit.log(download ? "DOWNLOAD" : "VIEW", "OK", null, "SESSION",
                    access.currentUsername(), clientIp(req), meta.getKpiYear(),
                    meta.getTargetName(), null, docId, blob.docName,
                    (long) blob.content.length, null, req.getHeader("User-Agent"));
        }

        return ResponseEntity.status(HttpStatus.OK)
                .contentType(MediaType.parseMediaType(contentType))
                .header("Content-Disposition",
                        (download ? "attachment" : "inline") + "; filename=\"" + safeName + "\"")
                .header("Cache-Control", "no-store")
                .body(blob.content);
    }

    private static String clientIp(HttpServletRequest req) {
        String xff = req.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isEmpty()) {
            return xff.split(",")[0].trim();
        }
        return req.getRemoteAddr();
    }
}
