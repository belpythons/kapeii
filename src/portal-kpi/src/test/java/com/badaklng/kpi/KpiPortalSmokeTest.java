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
 * Full-context smoke test on the h2 profile (no Oracle / no office network).
 * Verifies the whole request path end to end through the real servlet chain:
 * root redirect -> static grid, health, docs, upload -> file -> delete.
 *
 * kpi.root is pinned to the project's real static mirror so the redirect
 * actually serves the grid page.
 *
 * kpi.docs-cache-ttl-sec is set to 0 for determinism: the production behaviour
 * is a 30s in-process cache (parity with serve.py's _kpi_docs_cache, which is
 * also NOT invalidated on upload/delete), but a test must not wait 30s between
 * steps, so every /docs read here hits the DB.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("h2")
@TestPropertySource(properties = {
        "kpi.root=${user.dir}/kpi/2025",
        "kpi.docs-cache-ttl-sec=0"
})
class KpiPortalSmokeTest {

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

    @Test
    void contextLoads() {
        assertNotNull(rest);
    }

    @Test
    void rootRedirectsToGrid() {
        ResponseEntity<String> resp = rest.getForEntity(url("/kpi/"), String.class);
        assertTrue(resp.getStatusCode().is2xxSuccessful(),
                "GET /kpi/ should follow the / -> /2025/index.html redirect and land on the grid, got "
                        + resp.getStatusCode());
        assertNotNull(resp.getBody());
        assertTrue(resp.getBody().contains("Key Performance Indicator"),
                "landing body should be the KPI grid page");
    }

    @Test
    void healthReportsDbOk() {
        ResponseEntity<Map> resp = rest.getForEntity(url("/kpi/api/kpi/health"), Map.class);
        assertEquals(HttpStatus.OK, resp.getStatusCode());
        Map<?, ?> body = resp.getBody();
        assertNotNull(body);
        Map<?, ?> db = (Map<?, ?>) body.get("db");
        assertNotNull(db);
        assertEquals(Boolean.TRUE, db.get("ok"));
    }

    @Test
    void docsListStartsEmpty() {
        ResponseEntity<Map> resp = rest.getForEntity(url("/kpi/api/kpi/docs?year=2025"), Map.class);
        assertEquals(HttpStatus.OK, resp.getStatusCode());
        Map<?, ?> body = resp.getBody();
        assertNotNull(body);
        assertEquals(2025, body.get("year"));
        assertTrue(body.get("items") instanceof List);
        assertEquals(0, ((List<?>) body.get("items")).size());
    }

    @Test
    void uploadRoundtripThenDelete() {
        String target = "IT Section";
        // Badge-only auth: identity is the employee badge number, no password.
        String badge = "132083";

        // ── upload ──────────────────────────────────────────────────────────
        MultiValueMap<String, Object> parts = new LinkedMultiValueMap<>();
        parts.add("username", badge);
        parts.add("target_name", target);
        parts.add("period_index", "0");
        parts.add("pdf_file", new ByteArrayResource(FAKE_PDF) {
            @Override
            public String getFilename() {
                return "smoke-sampel.pdf";
            }
        });
        HttpHeaders multipartHeaders = new HttpHeaders();
        multipartHeaders.setContentType(MediaType.MULTIPART_FORM_DATA);

        @SuppressWarnings("unchecked")
        ResponseEntity<Map<String, Object>> up = (ResponseEntity<Map<String, Object>>) (ResponseEntity<?>)
                rest.postForEntity(url("/kpi/api/kpi/upload"),
                        new HttpEntity<>(parts, multipartHeaders), Map.class);
        assertEquals(HttpStatus.OK, up.getStatusCode(), "upload should succeed: " + up.getBody());
        Map<String, Object> upBody = up.getBody();
        assertNotNull(upBody);
        assertEquals(Boolean.TRUE, upBody.get("ok"));
        Object docId = upBody.get("doc_id");
        assertNotNull(docId);

        // ── docs now has 1 item ─────────────────────────────────────────────
        ResponseEntity<Map> docs = rest.getForEntity(url("/kpi/api/kpi/docs?year=2025"), Map.class);
        assertEquals(HttpStatus.OK, docs.getStatusCode());
        List<?> items = (List<?>) docs.getBody().get("items");
        assertEquals(1, items.size(), "docs should list the uploaded document");

        // ── fetch the stored file inline ────────────────────────────────────
        ResponseEntity<byte[]> file = rest.getForEntity(
                url("/kpi/api/kpi/file?id=" + docId + "&dl=0"), byte[].class);
        assertEquals(HttpStatus.OK, file.getStatusCode());
        assertNotNull(file.getBody());
        assertTrue(file.getBody().length > 0, "file body should not be empty");

        // ── delete ──────────────────────────────────────────────────────────
        Map<String, Object> delBody = new LinkedHashMap<>();
        delBody.put("username", badge);
        delBody.put("doc_id", docId);
        HttpHeaders jsonHeaders = new HttpHeaders();
        jsonHeaders.setContentType(MediaType.APPLICATION_JSON);
        @SuppressWarnings("unchecked")
        ResponseEntity<Map<String, Object>> del = (ResponseEntity<Map<String, Object>>) (ResponseEntity<?>)
                rest.postForEntity(url("/kpi/api/kpi/delete"),
                        new HttpEntity<>(delBody, jsonHeaders), Map.class);
        assertEquals(HttpStatus.OK, del.getStatusCode(), "delete should succeed: " + del.getBody());
        assertEquals(Boolean.TRUE, del.getBody().get("ok"));

        // ── docs back to empty ──────────────────────────────────────────────
        ResponseEntity<Map> docsAfter = rest.getForEntity(url("/kpi/api/kpi/docs?year=2025"), Map.class);
        assertEquals(0, ((List<?>) docsAfter.getBody().get("items")).size(),
                "docs should be empty again after delete");
    }

    @Test
    void deleteUnknownDocReturnsNotFound() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("username", "132083");
        body.put("doc_id", 999999L);
        HttpHeaders jsonHeaders = new HttpHeaders();
        jsonHeaders.setContentType(MediaType.APPLICATION_JSON);
        @SuppressWarnings("unchecked")
        ResponseEntity<Map<String, Object>> resp = (ResponseEntity<Map<String, Object>>) (ResponseEntity<?>)
                rest.postForEntity(url("/kpi/api/kpi/delete"),
                        new HttpEntity<>(body, jsonHeaders), Map.class);
        assertEquals(HttpStatus.NOT_FOUND, resp.getStatusCode());
    }

    @Test
    void uploadRejectsUnknownBadge() {
        MultiValueMap<String, Object> parts = new LinkedMultiValueMap<>();
        parts.add("username", "999999");
        parts.add("target_name", "IT Section");
        parts.add("period_index", "0");
        parts.add("pdf_file", new ByteArrayResource(FAKE_PDF) {
            @Override
            public String getFilename() {
                return "smoke-unknown.pdf";
            }
        });
        HttpHeaders multipartHeaders = new HttpHeaders();
        multipartHeaders.setContentType(MediaType.MULTIPART_FORM_DATA);
        @SuppressWarnings("unchecked")
        ResponseEntity<Map<String, Object>> resp = (ResponseEntity<Map<String, Object>>) (ResponseEntity<?>)
                rest.postForEntity(url("/kpi/api/kpi/upload"),
                        new HttpEntity<>(parts, multipartHeaders), Map.class);
        assertEquals(HttpStatus.FORBIDDEN, resp.getStatusCode(), "unknown badge must be 403");
        assertEquals(Boolean.FALSE, resp.getBody().get("ok"));
    }

    @Test
    void picsEndpointReturnsSectionPics() {
        ResponseEntity<Map> resp = rest.getForEntity(
                url("/kpi/api/kpi/pics?target=IT Section&year=2025"), Map.class);
        assertEquals(HttpStatus.OK, resp.getStatusCode());
        Map<?, ?> body = resp.getBody();
        assertNotNull(body);
        assertEquals(Boolean.TRUE, body.get("ok"));
        assertEquals(2025, body.get("year"));
        List<?> items = (List<?>) body.get("items");
        assertEquals(1, items.size(), "IT Section has exactly one non-admin PIC in the h2 seed");
        Map<?, ?> pic = (Map<?, ?>) items.get(0);
        assertEquals("IT Section", pic.get("target_name"));
        assertEquals("132083", pic.get("username"));
        assertEquals("Randy Aria", pic.get("display_name"));
    }

    @Test
    void picsUnknownTargetReturnsEmpty() {
        ResponseEntity<Map> resp = rest.getForEntity(
                url("/kpi/api/kpi/pics?target=Ghost&year=2025"), Map.class);
        assertEquals(HttpStatus.OK, resp.getStatusCode());
        Map<?, ?> body = resp.getBody();
        assertNotNull(body);
        assertEquals(Boolean.TRUE, body.get("ok"));
        assertEquals(0, ((List<?>) body.get("items")).size());
    }
}
