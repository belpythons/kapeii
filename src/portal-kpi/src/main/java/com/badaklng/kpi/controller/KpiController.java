package com.badaklng.kpi.controller;

import com.badaklng.kpi.config.KpiProps;
import com.badaklng.kpi.model.KpiAclUser;
import com.badaklng.kpi.model.KpiAuditRow;
import com.badaklng.kpi.model.KpiDoc;
import com.badaklng.kpi.model.KpiPic;
import com.badaklng.kpi.model.KpiPositionAcl;
import com.badaklng.kpi.repository.KpiDao;
import com.badaklng.kpi.service.KpiAuditService;
import com.badaklng.kpi.service.KpiAuthService;
import com.badaklng.kpi.service.KpiDbError;
import com.badaklng.kpi.service.KpiBusyError;
import com.badaklng.kpi.service.KpiDocCacheService;
import com.badaklng.kpi.service.KpiDocService;
import com.badaklng.kpi.service.KpiLdapService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.bind.MissingServletRequestParameterException;

import javax.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Port of the hybrid serve.py KPI handlers (do_GET/do_POST 940–1500). External
 * routing notes:
 *  - Spring context-path=/kpi so handler paths here are the INTERNAL ones; the
 *    external URLs are /kpi/api/kpi/** (same numbers as serve.py's /api/kpi/**).
 *  - Static mirror is /2025/** mapped to ${kpi.root} (see WebConfig).
 *
 * HTTP behaviour (status + full body incl. deny messages) must stay identical
 * to serve.py so the kpi/2025 frontend keeps working unchanged except
 * base-path.
 */
@RestController
@RequestMapping("/api/kpi")
public class KpiController {

    private static final Map<String, String> DENY_MESSAGES = new LinkedHashMap<>();

    static {
        DENY_MESSAGES.put("THROTTLED", "Terlalu banyak percobaan, coba lagi nanti");
        DENY_MESSAGES.put("LDAP_MISCONFIGURED", "Layanan autentikasi sedang bermasalah");
        DENY_MESSAGES.put("LDAP_UNREACHABLE", "Layanan autentikasi sedang tidak dapat dihubungi");
        DENY_MESSAGES.put("UNKNOWN_BADGE", "Nomor badge tidak dikenal atau tidak aktif");
        DENY_MESSAGES.put("EMPTY_BADGE", "Nomor badge wajib diisi");
        DENY_MESSAGES.put("BAD_BADGE_FORMAT", "Nomor badge tidak valid");
    }

    private static final Pattern FILE_NAME_SAFE = Pattern.compile("[^A-Za-z0-9._-]");
    private static final Pattern UPLOAD_NAME_SAFE = Pattern.compile("[^A-Za-z0-9._ &()\\-]");
    private static final byte[] PDF_MAGIC = {'%', 'P', 'D', 'F', '-'};

    private final KpiProps props;
    private final KpiDao dao;
    private final KpiDocCacheService cache;
    private final KpiDocService docService;
    private final KpiAuditService audit;
    private final KpiAuthService auth;
    private final KpiLdapService ldap;

    public KpiController(KpiProps props, KpiDao dao, KpiDocCacheService cache,
                         KpiDocService docService, KpiAuditService audit,
                         KpiAuthService auth, KpiLdapService ldap) {
        this.props = props;
        this.dao = dao;
        this.cache = cache;
        this.docService = docService;
        this.audit = audit;
        this.auth = auth;
        this.ldap = ldap;
    }

    // ── GET /api/kpi/docs ─────────────────────────────────────────────────────
    @GetMapping("/docs")
    public Map<String, Object> docs(@RequestParam(name = "year", required = false) String yearRaw,
                                    @RequestParam(name = "username", required = false) String username,
                                    HttpServletRequest req) {
        int year = props.getYear();
        if (yearRaw != null) {
            try {
                year = Integer.parseInt(yearRaw);
            } catch (NumberFormatException ignored) {
                // fall back to KPI_YEAR, exactly like serve.py
            }
        }
        Map<String, Object> body = cache.getDocs(year); // 200 incl. degraded:true on DB failure
        if (!props.getViewAccess().isEnabled()) {
            return body;
        }
        // Stage 9 view gating: filter the (cached) item list down to the
        // targets the viewer's position may view. Admin sees everything.
        Viewer v = resolveViewer(username, req);
        List<Map<String, Object>> all = (List<Map<String, Object>>) body.get("items");
        List<Map<String, Object>> filtered = new ArrayList<>();
        if (v != null && v.isAdmin) {
            filtered = all;
        } else if (v != null && v.position != null && !v.position.isEmpty()) {
            Set<String> allowed = new HashSet<>(dao.positionTargets(year, v.position));
            for (Map<String, Object> it : all) {
                Object t = it.get("target_name");
                if (t != null && allowed.contains(String.valueOf(t))) {
                    filtered.add(it);
                }
            }
        }
        Map<String, Object> out = new LinkedHashMap<>(body);
        out.put("items", filtered);
        return out;
    }

    // ── GET /api/kpi/file ─────────────────────────────────────────────────────
    @GetMapping("/file")
    public ResponseEntity<?> file(@RequestParam(name = "id", required = false) String idRaw,
                                  @RequestParam(name = "dl", defaultValue = "0") String dl,
                                  @RequestParam(name = "username", required = false) String username,
                                  HttpServletRequest req) {
        // Escape hatch mirroring serve.py KPI_REQUIRE_VIEW_AUTH=1: lock the
        // view (and download) behind a logged-in platform session. Checked
        // before id parsing, exactly like the python.
        if (props.isRequireViewAuth() && req.getSession(false) == null) {
            return json(HttpStatus.UNAUTHORIZED, "Tidak terautentikasi");
        }
        long docId;
        try {
            docId = Long.parseLong(idRaw);
        } catch (NumberFormatException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
        boolean download = "1".equals(dl);

        KpiDoc meta = dao.getDocMeta(docId);
        if (meta == null || "D".equals(meta.getStatus())) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }

        // Stage 9 view gating: the viewer's position (resolved server-side from
        // the username/badge) must be granted on this document's target, unless
        // the viewer is admin. Fail CLOSED — a broken position resolution denies.
        if (props.getViewAccess().isEnabled()) {
            Viewer v = resolveViewer(username, req);
            if (!viewAllowed(v, meta.getKpiYear(), meta.getTargetName())) {
                audit.log("VIEW", "DENIED", "POSITION_GATE", null,
                        v == null ? null : v.username, clientIp(req),
                        meta.getKpiYear(), meta.getTargetName(), null, docId,
                        meta.getDocName(), meta.getDocSize(), null, ua(req));
                return json(HttpStatus.FORBIDDEN,
                        "Akun/posisi ini tidak berhak melihat dokumen bagian ini.");
            }
        }

        KpiDao.KpiBlob blob = dao.getDocBlob(docId);
        if (blob == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }

        String safeName = FILE_NAME_SAFE.matcher(
                blob.docName == null ? "dokumen.pdf" : blob.docName).replaceAll("_");
        String disp = download ? "attachment" : "inline";
        String contentType = blob.contentType == null ? "application/pdf" : blob.contentType;

        // Downwards (download) is ALWAYS audited; VIEW only when KPI_LOG_VIEWS.
        if (download || props.isLogViews()) {
            String actor = "anonymous";
            audit.log(download ? "DOWNLOAD" : "VIEW", "OK", null, null, actor,
                    clientIp(req), meta.getKpiYear(), meta.getTargetName(), null, docId,
                    blob.docName, (long) blob.content.length, null, ua(req));
        }

        return ResponseEntity.status(HttpStatus.OK)
                .contentType(MediaType.parseMediaType(contentType))
                .header("Content-Disposition", disp + "; filename=\"" + safeName + "\"")
                .header("Cache-Control", "no-store")
                .body(blob.content);
    }

    // ── GET /api/kpi/targets ──────────────────────────────────────────────────
    @GetMapping("/targets")
    public Map<String, Object> targets(@RequestParam(name = "year", required = false) String yearRaw) {
        int year = props.getYear();
        if (yearRaw != null) {
            try {
                year = Integer.parseInt(yearRaw);
            } catch (NumberFormatException ignored) {
            }
        }
        List<Map<String, Object>> items = new ArrayList<>();
        try {
            for (com.badaklng.kpi.model.KpiTarget t : dao.listTargets(year)) {
                items.add(t.toMap());
            }
        } catch (Exception e) {
            items = new ArrayList<>();
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("year", year);
        body.put("items", items);
        return body;
    }

    // ── GET /api/kpi/pics ─────────────────────────────────────────────────────
    @GetMapping("/pics")
    public Map<String, Object> pics(@RequestParam(name = "year", required = false) String yearRaw,
                                    @RequestParam(name = "target", required = false) String target) {
        int year = props.getYear();
        if (yearRaw != null) {
            try {
                year = Integer.parseInt(yearRaw);
            } catch (NumberFormatException ignored) {
            }
        }
        String t = target == null || target.trim().isEmpty() ? null : target.trim();
        List<Map<String, Object>> items = new ArrayList<>();
        try {
            for (KpiPic p : dao.listPics(year, t)) {
                items.add(p.toMap());
            }
        } catch (Exception e) {
            items = new ArrayList<>();
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("ok", true);
        body.put("year", year);
        body.put("items", items);
        return body;
    }

    // ── POST /api/kpi/pics (assign PIC per department/section) ───────────────
    @PostMapping("/pics")
    public ResponseEntity<Map<String, Object>> savePic(@RequestBody Map<String, Object> body, HttpServletRequest req) {
        int year = props.getYear();
        if (body.get("year") != null) {
            try {
                year = Integer.parseInt(String.valueOf(body.get("year")));
            } catch (NumberFormatException ignored) {}
        }
        String targetName = body.get("target_name") == null ? null : String.valueOf(body.get("target_name")).trim();
        String username = body.get("username") == null ? null : String.valueOf(body.get("username")).trim();
        String adminUser = body.get("admin_user") == null ? null : String.valueOf(body.get("admin_user")).trim();
        String adminPw = body.get("admin_password") == null ? "" : String.valueOf(body.get("admin_password"));

        if (targetName == null || targetName.isEmpty() || username == null || username.isEmpty()) {
            return json(HttpStatus.BAD_REQUEST, "Target dan Username wajib diisi");
        }

        String actor = "admin";
        if (adminUser != null && !adminUser.isEmpty()) {
            KpiAuthService.AuthResult authRes = auth.authenticate(adminUser, adminPw, clientIp(req), ua(req), "SAVE_PIC");
            if (!authRes.ok) {
                return json(HttpStatus.valueOf(authRes.status), denyMessage(authRes.denyReason));
            }
            actor = authRes.principal;
        }

        boolean ok = dao.upsertPic(year, targetName, username, actor);
        Map<String, Object> b = new LinkedHashMap<>();
        b.put("ok", ok);
        b.put("message", ok ? "PIC berhasil disimpan" : "Gagal menyimpan PIC");
        return ResponseEntity.ok(b);
    }

    // ── POST /api/kpi/pics/delete (remove PIC assignment) ────────────────────
    @PostMapping("/pics/delete")
    public ResponseEntity<Map<String, Object>> deletePic(@RequestBody Map<String, Object> body, HttpServletRequest req) {
        int year = props.getYear();
        if (body.get("year") != null) {
            try {
                year = Integer.parseInt(String.valueOf(body.get("year")));
            } catch (NumberFormatException ignored) {}
        }
        String targetName = body.get("target_name") == null ? null : String.valueOf(body.get("target_name")).trim();
        String username = body.get("username") == null ? null : String.valueOf(body.get("username")).trim();
        String adminUser = body.get("admin_user") == null ? null : String.valueOf(body.get("admin_user")).trim();
        String adminPw = body.get("admin_password") == null ? "" : String.valueOf(body.get("admin_password"));

        if (targetName == null || targetName.isEmpty() || username == null || username.isEmpty()) {
            return json(HttpStatus.BAD_REQUEST, "Target dan Username wajib diisi");
        }

        String actor = "admin";
        if (adminUser != null && !adminUser.isEmpty()) {
            KpiAuthService.AuthResult authRes = auth.authenticate(adminUser, adminPw, clientIp(req), ua(req), "DELETE_PIC");
            if (!authRes.ok) {
                return json(HttpStatus.valueOf(authRes.status), denyMessage(authRes.denyReason));
            }
            actor = authRes.principal;
        }

        boolean ok = dao.deletePic(year, targetName, username, actor);
        Map<String, Object> b = new LinkedHashMap<>();
        b.put("ok", ok);
        b.put("message", ok ? "PIC berhasil dihapus" : "Gagal menghapus PIC");
        return ResponseEntity.ok(b);
    }

    // ── GET /api/kpi/positions ───────────────────────────────────────────────
    // Stage 9: list the position→target VIEW grants (active only). Admin-only —
    // the same gate as /audit (isKpiAdmin session).
    @GetMapping("/positions")
    public ResponseEntity<Map<String, Object>> positions(
            @RequestParam(name = "year", required = false) String yearRaw,
            @RequestParam(name = "target", required = false) String target,
            HttpServletRequest req) {
        if (!isKpiAdmin()) {
            return json(HttpStatus.UNAUTHORIZED, "Tidak terautentikasi");
        }
        int year = props.getYear();
        if (yearRaw != null) {
            try {
                year = Integer.parseInt(yearRaw);
            } catch (NumberFormatException ignored) {}
        }
        String t = target == null || target.trim().isEmpty() ? null : target.trim();
        List<Map<String, Object>> items = new ArrayList<>();
        try {
            for (KpiPositionAcl a : dao.listPositionAcls(year, t)) {
                items.add(a.toMap());
            }
        } catch (Exception e) {
            items = new ArrayList<>();
        }
        Map<String, Object> b = new LinkedHashMap<>();
        b.put("ok", true);
        b.put("year", year);
        b.put("items", items);
        return ResponseEntity.ok(b);
    }

    // ── POST /api/kpi/positions (upsert one position→target VIEW grant) ─────
    @PostMapping("/positions")
    public ResponseEntity<Map<String, Object>> savePosition(@RequestBody Map<String, Object> body,
                                                            HttpServletRequest req) {
        int year = props.getYear();
        if (body.get("year") != null) {
            try {
                year = Integer.parseInt(String.valueOf(body.get("year")));
            } catch (NumberFormatException ignored) {}
        }
        String positionId = body.get("position_id") == null ? null : String.valueOf(body.get("position_id")).trim();
        String targetName = body.get("target_name") == null ? null : String.valueOf(body.get("target_name")).trim();
        if (positionId == null || positionId.isEmpty() || targetName == null || targetName.isEmpty()) {
            return json(HttpStatus.BAD_REQUEST, "Position ID dan Target wajib diisi");
        }

        String actor = positionAdmin(req, body, "SAVE_POSITION_ACL");
        if (actor == null) {
            return json(HttpStatus.FORBIDDEN, "Perlu sesi admin atau kredensial admin yang valid");
        }

        boolean ok = dao.upsertPositionAcl(year, positionId, targetName, actor);
        Map<String, Object> b = new LinkedHashMap<>();
        b.put("ok", ok);
        b.put("message", ok ? "Akses posisi berhasil disimpan" : "Gagal menyimpan akses posisi");
        return ResponseEntity.ok(b);
    }

    // ── DELETE /api/kpi/positions (soft-deactivate one position→target) ─────
    @PostMapping("/positions/delete")
    public ResponseEntity<Map<String, Object>> deletePosition(@RequestBody Map<String, Object> body,
                                                              HttpServletRequest req) {
        int year = props.getYear();
        if (body.get("year") != null) {
            try {
                year = Integer.parseInt(String.valueOf(body.get("year")));
            } catch (NumberFormatException ignored) {}
        }
        String positionId = body.get("position_id") == null ? null : String.valueOf(body.get("position_id")).trim();
        String targetName = body.get("target_name") == null ? null : String.valueOf(body.get("target_name")).trim();
        if (positionId == null || positionId.isEmpty() || targetName == null || targetName.isEmpty()) {
            return json(HttpStatus.BAD_REQUEST, "Position ID dan Target wajib diisi");
        }

        String actor = positionAdmin(req, body, "DELETE_POSITION_ACL");
        if (actor == null) {
            return json(HttpStatus.FORBIDDEN, "Perlu sesi admin atau kredensial admin yang valid");
        }

        boolean ok = dao.deactivatePositionAcl(year, positionId, targetName, actor);
        Map<String, Object> b = new LinkedHashMap<>();
        b.put("ok", ok);
        b.put("message", ok ? "Akses posisi berhasil dihapus" : "Gagal menghapus akses posisi");
        return ResponseEntity.ok(b);
    }

    // ── GET /api/kpi/users ────────────────────────────────────────────────────
    @GetMapping("/users")
    public Map<String, Object> users() {
        List<Map<String, Object>> items = dao.listUsers();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("ok", true);
        body.put("items", items);
        return body;
    }

    // ── GET /api/kpi/audit (admin only) ───────────────────────────────────────
    @GetMapping("/audit")
    public ResponseEntity<Map<String, Object>> audit(
            @RequestParam(name = "from", required = false) String from,
            @RequestParam(name = "to", required = false) String to,
            @RequestParam(name = "user", required = false) String user,
            @RequestParam(name = "target", required = false) String target,
            @RequestParam(name = "result", required = false) String result,
            @RequestParam(name = "limit", required = false) String limitRaw) {
        if (!isKpiAdmin()) {
            Map<String, Object> b = new LinkedHashMap<>();
            b.put("ok", false);
            b.put("error", "Tidak terautentikasi");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(b);
        }
        Map<String, String> filters = new LinkedHashMap<>();
        if (from != null && !from.isEmpty()) {
            filters.put("from_date", from);
        }
        if (to != null && !to.isEmpty()) {
            filters.put("to_date", to);
        }
        if (user != null && !user.isEmpty()) {
            filters.put("user", user);
        }
        if (target != null && !target.isEmpty()) {
            filters.put("target", target);
        }
        if (result != null && !result.isEmpty()) {
            filters.put("result", result);
        }
        int limit = 200;
        if (limitRaw != null) {
            try {
                limit = Integer.parseInt(limitRaw);
            } catch (NumberFormatException ignored) {
            }
        }
        try {
            List<Map<String, Object>> items = new ArrayList<>();
            for (KpiAuditRow r : audit.listAudit(filters, limit)) {
                items.add(r.toMap());
            }
            Map<String, Object> b = new LinkedHashMap<>();
            b.put("ok", true);
            b.put("items", items);
            return ResponseEntity.ok(b);
        } catch (Exception e) {
            Map<String, Object> b = new LinkedHashMap<>();
            b.put("ok", false);
            b.put("message", "Gagal membaca audit log");
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(b);
        }
    }

    // ── GET /api/kpi/health ───────────────────────────────────────────────────
    @GetMapping("/health")
    public Map<String, Object> health() {
        Map<String, Object> dbStatus;
        try {
            String[] r = dao.healthcheck();
            dbStatus = new LinkedHashMap<>();
            dbStatus.put("ok", Boolean.parseBoolean(r[0]));
            dbStatus.put("msg", r[1]);
        } catch (Exception e) {
            dbStatus = new LinkedHashMap<>();
            dbStatus.put("ok", false);
            dbStatus.put("msg", String.valueOf(e));
        }

        Map<String, Object> ldapStatus;
        try {
            KpiLdapService.LdapResult r = ldap.probe();
            ldapStatus = new LinkedHashMap<>();
            ldapStatus.put("ok", KpiLdapService.STATUS_OK.equals(r.status));
            ldapStatus.put("msg", r.detail);
        } catch (Exception e) {
            ldapStatus = new LinkedHashMap<>();
            ldapStatus.put("ok", false);
            ldapStatus.put("msg", String.valueOf(e));
        }

        int docsCount = 0;
        try {
            docsCount = dao.listDocs(props.getYear()).size();
        } catch (Exception e) {
            docsCount = 0;
        }

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("db", dbStatus);
        body.put("ldap", ldapStatus);
        body.put("docs", docsCount);
        return body;
    }

    // ── POST /api/kpi/upload ──────────────────────────────────────────────────
    @PostMapping("/upload")
    public ResponseEntity<Map<String, Object>> upload(
            @RequestParam(value = "username", required = false) String username,
            @RequestParam(value = "password", required = false) String password,
            @RequestParam(value = "target_name", required = false) String target,
            @RequestParam(value = "period_index", required = false) String pidxRaw,
            @RequestParam(value = "pdf_file", required = false) MultipartFile file,
            HttpServletRequest req) {
        String ip = clientIp(req);
        String ua = ua(req);

        // Missing/blank parts flow into authenticate/authorize exactly like
        // serve.py (EMPTY_CREDENTIALS → 403 / empty target → NO_ACL → 403),
        // never a 400 "Format tidak valid".
        username = username == null ? null : username.trim();
        target = target == null ? null : target.trim();

        // admin session shortcut mirrors _kpi_upload; KPI has no cms_session so
        // this always authenticates via credentials (or badge-only when enabled).
        KpiAuthService.AuthResult authRes = props.isBadgeOnlyAuth()
                ? auth.authenticateBadge(username, ip, ua, "UPLOAD")
                : auth.authenticate(username, password, ip, ua, "UPLOAD");
        if (!authRes.ok) {
            return json(HttpStatus.valueOf(authRes.status), denyMessage(authRes.denyReason));
        }
        String principal = authRes.principal;

        if (!auth.authorize(principal, target, "UPLOAD", false)) {
            audit.log("UPLOAD", "DENIED", "NO_ACL", null, principal, ip,
                    props.getYear(), target, null, null, null, null, null, ua);
            return json(HttpStatus.FORBIDDEN, "Akun ini tidak punya akses untuk bagian tersebut.");
        }

        int pidx;
        try {
            pidx = pidxRaw == null ? -1 : Integer.parseInt(pidxRaw.trim());
        } catch (NumberFormatException e) {
            pidx = -1;
        }
        if (pidx < 0 || pidx >= props.periodList().size()) {
            return json(HttpStatus.BAD_REQUEST, "Slot tujuan tidak lengkap");
        }

        List<Map<String, Object>> targets = new ArrayList<>();
        for (com.badaklng.kpi.model.KpiTarget t : dao.listTargets(props.getYear())) {
            targets.add(t.toMap());
        }
        boolean known = false;
        for (Map<String, Object> t : targets) {
            if (target.equals(t.get("target_name"))) {
                known = true;
                break;
            }
        }
        if (!known) {
            return json(HttpStatus.BAD_REQUEST, "Target tidak dikenal");
        }

        if (file == null || file.isEmpty()) {
            return json(HttpStatus.BAD_REQUEST, "File PDF wajib diunggah");
        }
        byte[] content;
        try {
            content = file.getBytes();
        } catch (Exception e) {
            return json(HttpStatus.BAD_REQUEST, "File PDF wajib diunggah");
        }
        if (!startsWith(content, PDF_MAGIC)) {
            return json(HttpStatus.BAD_REQUEST, "File harus berupa PDF");
        }
        if (content.length > props.getMaxPdfBytes()) {
            return json(HttpStatus.PAYLOAD_TOO_LARGE, "File melebihi 30 MB");
        }

        String orig = file.getOriginalFilename() == null || file.getOriginalFilename().isEmpty()
                ? "dokumen.pdf"
                : file.getOriginalFilename().replace('\\', '/');
        orig = orig.substring(orig.lastIndexOf('/') + 1);
        String safe = UPLOAD_NAME_SAFE.matcher(orig).replaceAll("_").trim();
        if (safe.isEmpty()) {
            safe = "dokumen.pdf";
        }
        if (!safe.toLowerCase().endsWith(".pdf")) {
            safe += ".pdf";
        }

        // period_label is ALWAYS derived server-side (kpi.periods), never from
        // the client-supplied field — closes the old kpi-upload.js bug.
        String periodLabel = props.periodList().get(pidx);

        try {
            KpiDocService.UpsertResult r = docService.upsertDoc(
                    props.getYear(), target, pidx, periodLabel, safe, "application/pdf",
                    content, principal, ip, ua);
            Map<String, Object> b = new LinkedHashMap<>();
            b.put("ok", true);
            b.put("doc_id", r.docId);
            b.put("action", r.action);
            return ResponseEntity.ok(b);
        } catch (KpiBusyError e) {
            return json(HttpStatus.SERVICE_UNAVAILABLE, "Server sedang sibuk, coba lagi");
        } catch (KpiDbError e) {
            return json(HttpStatus.INTERNAL_SERVER_ERROR, "Gagal menyimpan ke database");
        }
    }

    // ── POST /api/kpi/delete ──────────────────────────────────────────────────
    @PostMapping("/delete")
    public ResponseEntity<Map<String, Object>> delete(@RequestBody Map<String, Object> body,
                                                      HttpServletRequest req) {
        String ip = clientIp(req);
        String ua = ua(req);

        String username = body.get("username") == null ? null : String.valueOf(body.get("username")).trim();
        String password = body.get("password") == null ? "" : String.valueOf(body.get("password"));
        KpiAuthService.AuthResult authRes = props.isBadgeOnlyAuth()
                ? auth.authenticateBadge(username, ip, ua, "DELETE")
                : auth.authenticate(username, password, ip, ua, "DELETE");
        if (!authRes.ok) {
            return json(HttpStatus.valueOf(authRes.status), denyMessage(authRes.denyReason));
        }
        String principal = authRes.principal;

        long docId;
        try {
            docId = Long.parseLong(String.valueOf(body.get("doc_id")));
        } catch (Exception e) {
            return json(HttpStatus.BAD_REQUEST, "doc_id tidak valid");
        }

        KpiDoc meta = dao.getDocMeta(docId);
        if (meta == null) {
            return json(HttpStatus.NOT_FOUND, "Dokumen tidak ditemukan");
        }

        if (!auth.authorize(principal, meta.getTargetName(), "DELETE", false)) {
            audit.log("DELETE", "DENIED", "NO_ACL", null, principal, ip,
                    props.getYear(), meta.getTargetName(), null, docId, null, null, null, ua);
            return json(HttpStatus.FORBIDDEN, "Akun ini tidak punya akses untuk bagian tersebut.");
        }

        try {
            boolean ok = docService.softDeleteDoc(docId, principal, ip, ua);
            Map<String, Object> b = new LinkedHashMap<>();
            b.put("ok", ok);
            return ResponseEntity.ok(b);
        } catch (KpiDbError e) {
            return json(HttpStatus.INTERNAL_SERVER_ERROR, "Gagal menghapus dari database");
        }
    }

    // ── helpers ───────────────────────────────────────────────────────────────

    /** Missing username/password/target_name/period_index/pdf_file multipart parts. */
    @ExceptionHandler({MissingServletRequestParameterException.class, MissingServletRequestPartException.class})
    public ResponseEntity<Map<String, Object>> onMissingPart(Exception e) {
        return json(HttpStatus.BAD_REQUEST, "Format tidak valid");
    }

    private String denyMessage(String denyReason) {
        return DENY_MESSAGES.getOrDefault(denyReason, "Username atau password salah");
    }

    /** serve.py._require_admin: platform session with an admin role, else an
     *  ACL account flagged is_admin='Y'. No session / no admin -> 401. */
    private boolean isKpiAdmin() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getPrincipal())) {
            return false;
        }
        for (GrantedAuthority ga : auth.getAuthorities()) {
            String role = ga.getAuthority();
            if ("ROLE_ADMIN".equals(role) || "ROLE_SYSADM".equals(role)) {
                return true;
            }
        }
        KpiAclUser u = dao.aclGetUser(auth.getName());
        return u != null && "Y".equals(u.getIsAdmin());
    }

    private ResponseEntity<Map<String, Object>> json(HttpStatus status, String message) {
        Map<String, Object> b = new LinkedHashMap<>();
        b.put("ok", false);
        b.put("message", message);
        return ResponseEntity.status(status).body(b);
    }

    // ── Stage 9 view gating ───────────────────────────────────────────────────

    private static final class Viewer {
        final String username;
        final boolean isAdmin;
        final String position;

        Viewer(String username, boolean isAdmin, String position) {
            this.username = username;
            this.isAdmin = isAdmin;
            this.position = position;
        }
    }

    /** Resolve who is asking to view and (when non-admin) their org position.
     *  Identity: the platform session principal when kpi.require-view-auth is on,
     *  else the `username` request param (badge-only flow). The position is ALWAYS
     *  resolved server-side (LDAP attribute / static map) — never from the client.
     *  Returns null when the viewer is anonymous and unidentifiable. */
    private Viewer resolveViewer(String usernameParam, HttpServletRequest req) {
        String un = null;
        boolean isAdmin = false;
        if (props.isRequireViewAuth()) {
            Authentication a = SecurityContextHolder.getContext().getAuthentication();
            if (a != null && a.isAuthenticated() && !"anonymousUser".equals(a.getPrincipal())) {
                un = a.getName();
                isAdmin = isKpiAdmin();
            }
        }
        if (un == null && usernameParam != null && !usernameParam.trim().isEmpty()) {
            String u = usernameParam.trim();
            if (u.matches("^[A-Za-z0-9._-]{1,32}$")) {
                un = u;
                KpiAclUser row = dao.aclGetUser(u);
                isAdmin = row != null && "Y".equals(row.getIsAdmin());
            }
        }
        if (un == null) {
            return null;
        }
        String position = isAdmin ? null : ldap.positionOf(un);
        return new Viewer(un, isAdmin, position);
    }

    /** Admin bypass, else position must have an active grant on the target. */
    private boolean viewAllowed(Viewer v, int year, String target) {
        if (v == null) {
            return false;
        }
        if (v.isAdmin) {
            return true;
        }
        return v.position != null && !v.position.isEmpty()
                && dao.positionCanView(year, v.position, target);
    }

    /** Admin gate for the position-ACL maintenance endpoints: a platform admin
     *  session, or admin credentials in the body that authenticate to an
     *  IS_ADMIN='Y' account. Returns the acting username, or null → deny. */
    private String positionAdmin(HttpServletRequest req, Map<String, Object> body, String action) {
        if (isKpiAdmin()) {
            Authentication a = SecurityContextHolder.getContext().getAuthentication();
            return a.getName();
        }
        String adminUser = body.get("admin_user") == null ? null : String.valueOf(body.get("admin_user")).trim();
        String adminPw = body.get("admin_password") == null ? "" : String.valueOf(body.get("admin_password"));
        if (adminUser != null && !adminUser.isEmpty()) {
            KpiAuthService.AuthResult authRes = auth.authenticate(adminUser, adminPw, clientIp(req), ua(req), action);
            if (authRes.ok) {
                KpiAclUser u = dao.aclGetUser(authRes.principal);
                if (u != null && "Y".equals(u.getIsAdmin())) {
                    return authRes.principal;
                }
            }
        }
        return null;
    }

    private static boolean startsWith(byte[] data, byte[] prefix) {
        if (data.length < prefix.length) {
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
        String xri = req.getHeader("X-Real-IP");
        if (xri != null && !xri.isEmpty()) {
            return xri.trim();
        }
        String r = req.getRemoteAddr();
        return r == null ? "" : r;
    }

    private static String ua(HttpServletRequest req) {
        String u = req.getHeader("User-Agent");
        return u == null ? "" : u;
    }
}