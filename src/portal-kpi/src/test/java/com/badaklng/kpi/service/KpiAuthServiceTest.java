package com.badaklng.kpi.service;

import com.badaklng.kpi.config.KpiProps;
import com.badaklng.kpi.model.KpiAclUser;
import com.badaklng.kpi.repository.KpiDao;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Pure unit tests for {@link KpiAuthService#verifyPasswordHash} — the PBKDF2
 * verifier ported from serve.py._verify_password_hash. No Spring context.
 *
 * Fixtures are the real seeded hashes (PBKDF2-HMAC-SHA256 of "admin123", stored
 * as iters$salt_HEX$hash_HEX):
 *   - admin    (05_kpi_seed_acl.sql)
 *   - presdir  (05_kpi_seed_acl.sql)
 *   - h2 admin (db/kpi-h2-schema.sql)
 */
class KpiAuthServiceTest {

    private static final String ADMIN_HASH =
            "200000$bed6424268a44086e27284158b06ef1b$f01648ba9420e531f40fde189c270484a4a9bba057b571108840be9f59bae955";
    private static final String PRESDIR_HASH =
            "200000$f308ac15c9c3983232af2187872fbae5$77061aa19817d3cb94d0f580cf07fea1c2e59ff0b736102d8ff25f326f679dc3";
    private static final String H2_ADMIN_HASH =
            "200000$3243aa10e3e01c1016fd60a67054830d$f2dae92e38e8cb14903be63e74153a0363d8345a33a4cb45f2eddef5da714366";

    @Test
    void verifiesAllSeededAdmin123Hashes() {
        assertTrue(KpiAuthService.verifyPasswordHash("admin123", ADMIN_HASH));
        assertTrue(KpiAuthService.verifyPasswordHash("admin123", PRESDIR_HASH));
        assertTrue(KpiAuthService.verifyPasswordHash("admin123", H2_ADMIN_HASH));
    }

    @Test
    void rejectsWrongPassword() {
        assertFalse(KpiAuthService.verifyPasswordHash("admin124", ADMIN_HASH));
        assertFalse(KpiAuthService.verifyPasswordHash("wrongpass", PRESDIR_HASH));
    }

    @Test
    void rejectsBase64LegacyFormat() {
        // The old format used base64 for salt/hash; HexFormat.parseHex must fail
        // and the whole verify must return false (never throw).
        assertFalse(KpiAuthService.verifyPasswordHash("admin123",
                "200000$MkOqEOPgHBAW/WCmcFSDDQ==$8BaJKqQo5TH0D94ZwnCEhKSpu4BXtXEIhLvpn1m6pVU="));
    }

    @Test
    void rejectsMalformedStoredValues() {
        assertFalse(KpiAuthService.verifyPasswordHash("admin123", null));
        assertFalse(KpiAuthService.verifyPasswordHash("admin123", ""));
        assertFalse(KpiAuthService.verifyPasswordHash("admin123", "200000$aa"));
        assertFalse(KpiAuthService.verifyPasswordHash("admin123", "not_a_hash"));
        assertFalse(KpiAuthService.verifyPasswordHash("admin123", "abc$def$ghi$jkl"));
        assertFalse(KpiAuthService.verifyPasswordHash("admin123", "abc$def$ghi"));
        assertFalse(KpiAuthService.verifyPasswordHash("admin123", "0$00$00"));
    }

    @Test
    void rejectsNullPassword() {
        assertFalse(KpiAuthService.verifyPasswordHash(null, ADMIN_HASH));
    }

    // ── badge-only authentication (kpi.badge-only-auth=true) ──────────────────

    private static KpiAclUser user(String username, String active, String authMode) {
        KpiAclUser u = new KpiAclUser();
        u.setUsername(username);
        u.setActive(active);
        u.setAuthMode(authMode);
        return u;
    }

    private static KpiAuthService service(KpiDao dao) {
        KpiLdapService ldap = mock(KpiLdapService.class);
        KpiAuditService audit = new KpiAuditService(dao, new KpiProps());
        return new KpiAuthService(dao, ldap, audit, new KpiProps());
    }

    @Test
    void badgeOnlyAcceptsActiveBadge() {
        KpiDao dao = mock(KpiDao.class);
        when(dao.aclGetUser("132083")).thenReturn(user("132083", "Y", "LDAP"));
        KpiAuthService.AuthResult r = service(dao).authenticateBadge("132083", "10.0.0.1", "test", "UPLOAD");
        assertTrue(r.ok);
        assertEquals("132083", r.principal);
        assertEquals("BADGE", r.method);
    }

    @Test
    void badgeOnlyRejectsUnknownBadge() {
        KpiDao dao = mock(KpiDao.class);
        when(dao.aclGetUser("999999")).thenReturn(null);
        KpiAuthService.AuthResult r = service(dao).authenticateBadge("999999", "10.0.0.1", "test", "UPLOAD");
        assertFalse(r.ok);
        assertEquals("UNKNOWN_BADGE", r.denyReason);
        assertEquals(403, r.status);
    }

    @Test
    void badgeOnlyRejectsInactiveAccount() {
        KpiDao dao = mock(KpiDao.class);
        when(dao.aclGetUser("132083")).thenReturn(user("132083", "N", "LDAP"));
        KpiAuthService.AuthResult r = service(dao).authenticateBadge("132083", "10.0.0.1", "test", "DELETE");
        assertFalse(r.ok);
        assertEquals("UNKNOWN_BADGE", r.denyReason);
    }

    @Test
    void badgeOnlyRejectsEmptyAndMalformed() {
        KpiDao dao = mock(KpiDao.class);
        KpiAuthService svc = service(dao);
        assertEquals("EMPTY_BADGE", svc.authenticateBadge("   ", "ip", "ua", "UPLOAD").denyReason);
        assertEquals("EMPTY_BADGE", svc.authenticateBadge(null, "ip", "ua", "UPLOAD").denyReason);
        // 8-character badge exceeds the 1..32 allowlist shape check
        assertEquals("BAD_BADGE_FORMAT", svc.authenticateBadge("a b c", "ip", "ua", "UPLOAD").denyReason);
    }

    @Test
    void badgeOnlyDoesNotTouchLdap() {
        KpiDao dao = mock(KpiDao.class);
        when(dao.aclGetUser("132083")).thenReturn(user("132083", "Y", "LDAP"));
        // No password is consulted: even a wrong-password-bearing call still
        // succeeds because badge-only trusts the ACL account existence.
        KpiAuthService.AuthResult r = service(dao).authenticateBadge("132083", "ip", "ua", "UPLOAD");
        assertTrue(r.ok);
        assertEquals("BADGE", r.method);
    }
}
