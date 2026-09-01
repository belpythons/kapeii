package com.badaklng.kpi;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.web.server.LocalServerPort;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Stage 9 view-gating smoke test on the h2 profile. Uses a SEPARATE Spring
 * context with kpi.view-access.enabled=true and a static position map
 * (KPI_VIEW_POSITIONS override) so the viewer's position resolves without a
 * directory: 132083 → DIRECTOR (granted on IT Section in the h2 seed),
 * 132084 → MANAGER (granted nowhere). Verifies allow / deny / admin-bypass /
 * anonymous-sees-nothing, and that upload/delete still use KPI_ACL_TARGET_T
 * (view gating must NOT change the upload path).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("h2")
@TestPropertySource(properties = {
        "kpi.root=${user.dir}/kpi/2025",
        "kpi.docs-cache-ttl-sec=0",
        "kpi.view-access.enabled=true",
        "kpi.view-access.positions=132083:DIRECTOR;132084:MANAGER",
        // Distinct in-memory DB: this class boots its own Spring context while
        // KpiPortalSmokeTest's context is still alive in the same JVM, and both
        // would otherwise share jdbc:h2:mem:kport and collide on schema init.
        "spring.datasource.url=jdbc:h2:mem:kport_vg;MODE=Oracle;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE"
})
class KpiViewGateSmokeTest {

    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate rest;

    private String url(String path) {
        return "http://localhost:" + port + path;
    }

    private static final byte[] FAKE_PDF =
            ("%PDF-1.4\n" +
             "1 0 obj<</Type/Catalog/Pages 2 0 R>>endobj\n" +
             "2 0 obj<</Type/Pages/Kids[3 0 R]/Count 1>>endobj\n" +
             "3 0 obj<</Type/Page/Parent 2 0 R/MediaBox[0 0 612 792]>>endobj\n" +
             "trailer<</Root 1 0 R>>\n" +
             "%%EOF\n").getBytes(StandardCharsets.US_ASCII);

    /** Upload one PDF to the given slot with badge 132083 (ACL-granted). */
    private long upload(String filename, String periodIndex) {
        MultiValueMap<String, Object> parts = new LinkedMultiValueMap<>();
        parts.add("username", "132083");
        parts.add("target_name", "IT Section");
        parts.add("period_index", periodIndex);
        parts.add("pdf_file", new ByteArrayResource(FAKE_PDF) {
            @Override
            public String getFilename() {
                return filename;
            }
        });
        HttpHeaders h = new HttpHeaders();
        h.setContentType(MediaType.MULTIPART_FORM_DATA);
        @SuppressWarnings("unchecked")
        ResponseEntity<Map<String, Object>> up = (ResponseEntity<Map<String, Object>>) (ResponseEntity<?>)
                rest.postForEntity(url("/kpi/api/kpi/upload"),
                        new HttpEntity<>(parts, h), Map.class);
        assertEquals(HttpStatus.OK, up.getStatusCode(), "upload should succeed: " + up.getBody());
        assertNotNull(up.getBody());
        assertEquals(Boolean.TRUE, up.getBody().get("ok"));
        return ((Number) up.getBody().get("doc_id")).longValue();
    }

    @Test
    void contextLoads() {
        assertNotNull(rest);
    }

    @Test
    void allowedViewerSeesGrantedDoc() {
        long docId = upload("gate-allow.pdf", "0");
        // docs filtered for the DIRECTOR-position viewer includes IT Section
        ResponseEntity<Map> docs = rest.getForEntity(
                url("/kpi/api/kpi/docs?year=2025&username=132083"), Map.class);
        assertEquals(HttpStatus.OK, docs.getStatusCode());
        List<?> items = (List<?>) docs.getBody().get("items");
        assertTrue(items.size() >= 1, "DIRECTOR viewer should see the IT Section doc");
        // file serve allowed
        ResponseEntity<byte[]> file = rest.getForEntity(
                url("/kpi/api/kpi/file?id=" + docId + "&username=132083"), byte[].class);
        assertEquals(HttpStatus.OK, file.getStatusCode());
        assertNotNull(file.getBody());
        assertTrue(file.getBody().length > 0);
    }

    @Test
    void disallowedViewerIsForbiddenOnFile() {
        long docId = upload("gate-deny.pdf", "1");
        ResponseEntity<byte[]> file = rest.getForEntity(
                url("/kpi/api/kpi/file?id=" + docId + "&username=132084"), byte[].class);
        assertEquals(HttpStatus.FORBIDDEN, file.getStatusCode(),
                "MANAGER (not granted on IT Section) must be 403");
    }

    @Test
    void disallowedViewerDocsAreFilteredOut() {
        upload("gate-filtered.pdf", "2");
        ResponseEntity<Map> docs = rest.getForEntity(
                url("/kpi/api/kpi/docs?year=2025&username=132084"), Map.class);
        assertEquals(HttpStatus.OK, docs.getStatusCode());
        assertEquals(0, ((List<?>) docs.getBody().get("items")).size(),
                "MANAGER viewer must see no items (nothing granted)");
    }

    @Test
    void anonymousSeesNothingWhenGated() {
        ResponseEntity<Map> docs = rest.getForEntity(
                url("/kpi/api/kpi/docs?year=2025"), Map.class);
        assertEquals(HttpStatus.OK, docs.getStatusCode());
        assertEquals(0, ((List<?>) docs.getBody().get("items")).size(),
                "anonymous viewer must see no items under view gating");
    }

    @Test
    void adminBypassesViewGating() {
        long docId = upload("gate-admin.pdf", "3");
        // docs: admin sees everything
        ResponseEntity<Map> docs = rest.getForEntity(
                url("/kpi/api/kpi/docs?year=2025&username=admin"), Map.class);
        assertEquals(HttpStatus.OK, docs.getStatusCode());
        assertTrue(((List<?>) docs.getBody().get("items")).size() >= 1,
                "admin must see all docs regardless of position");
        // file: admin allowed even though 'admin' has no position
        ResponseEntity<byte[]> file = rest.getForEntity(
                url("/kpi/api/kpi/file?id=" + docId + "&username=admin"), byte[].class);
        assertEquals(HttpStatus.OK, file.getStatusCode());
    }

    @Test
    void uploadAclUnchangedUnderViewGating() {
        // Upload path is still ACL-only: a granted badge succeeds...
        long docId = upload("gate-acl.pdf", "4");
        assertTrue(docId > 0);
        // ...and an unknown badge still gets 403 (gating must not widen upload).
        MultiValueMap<String, Object> parts = new LinkedMultiValueMap<>();
        parts.add("username", "999999");
        parts.add("target_name", "IT Section");
        parts.add("period_index", "5");
        parts.add("pdf_file", new ByteArrayResource(FAKE_PDF) {
            @Override
            public String getFilename() {
                return "gate-unknown.pdf";
            }
        });
        HttpHeaders h = new HttpHeaders();
        h.setContentType(MediaType.MULTIPART_FORM_DATA);
        @SuppressWarnings("unchecked")
        ResponseEntity<Map<String, Object>> resp = (ResponseEntity<Map<String, Object>>) (ResponseEntity<?>)
                rest.postForEntity(url("/kpi/api/kpi/upload"),
                        new HttpEntity<>(parts, h), Map.class);
        assertEquals(HttpStatus.FORBIDDEN, resp.getStatusCode());
    }

    @Test
    void positionAclAdminCrud() {
        long docId = upload("gate-crud.pdf", "5");
        // …initially the MANAGER position is NOT granted on IT Section → 403.
        ResponseEntity<byte[]> before = rest.getForEntity(
                url("/kpi/api/kpi/file?id=" + docId + "&username=132084"), byte[].class);
        assertEquals(HttpStatus.FORBIDDEN, before.getStatusCode(),
                "MANAGER must be denied before the grant");
        // Admin credentials (LOCAL admin/admin123 from the h2 seed) can upsert…
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("year", 2025);
        body.put("target_name", "IT Section");
        body.put("position_id", "MANAGER");
        body.put("admin_user", "admin");
        body.put("admin_password", "admin123");
        HttpHeaders json = new HttpHeaders();
        json.setContentType(MediaType.APPLICATION_JSON);
        @SuppressWarnings("unchecked")
        ResponseEntity<Map<String, Object>> save = (ResponseEntity<Map<String, Object>>) (ResponseEntity<?>)
                rest.postForEntity(url("/kpi/api/kpi/positions"),
                        new HttpEntity<>(body, json), Map.class);
        assertEquals(HttpStatus.OK, save.getStatusCode(), "admin should upsert a position ACL");
        assertEquals(Boolean.TRUE, save.getBody().get("ok"));
        // …which immediately grants MANAGER view on IT Section.
        ResponseEntity<byte[]> file = rest.getForEntity(
                url("/kpi/api/kpi/file?id=" + docId + "&username=132084"), byte[].class);
        assertEquals(HttpStatus.OK, file.getStatusCode(),
                "after admin grants MANAGER on IT Section, 132084 may view");
        // And a non-admin password is rejected for the maintenance endpoint.
        body.put("admin_password", "wrong-password");
        @SuppressWarnings("unchecked")
        ResponseEntity<Map<String, Object>> bad = (ResponseEntity<Map<String, Object>>) (ResponseEntity<?>)
                rest.postForEntity(url("/kpi/api/kpi/positions"),
                        new HttpEntity<>(body, json), Map.class);
        assertEquals(HttpStatus.FORBIDDEN, bad.getStatusCode(),
                "wrong admin password must be denied");
    }
}
