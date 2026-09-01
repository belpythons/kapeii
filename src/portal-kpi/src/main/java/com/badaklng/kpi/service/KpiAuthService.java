package com.badaklng.kpi.service;

import com.badaklng.kpi.config.KpiProps;
import com.badaklng.kpi.model.KpiAclUser;
import com.badaklng.kpi.repository.KpiDao;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.MessageDigest;
import java.util.HexFormat;

/**
 * Port of serve.py._kpi_authenticate + _kpi_authorize. Decisions mirror the
 * python exactly, including the LDAP/BOTH/LOCAL AUTH_MODE matrix and the
 * LOCAL_FALLBACK break-glass rule (only when auth_mode == BOTH, a password
 * hash exists, and ALL LDAP servers are unreachable — never on an explicit
 * "wrong password" / misconfigured answer).
 */
@Service
public class KpiAuthService {

    private static final String USERNAME_RE = "^[A-Za-z0-9._-]{1,32}$";

    private final KpiDao dao;
    private final KpiLdapService ldap;
    private final KpiAuditService audit;
    private final KpiProps props;

    public KpiAuthService(KpiDao dao, KpiLdapService ldap, KpiAuditService audit, KpiProps props) {
        this.dao = dao;
        this.ldap = ldap;
        this.audit = audit;
        this.props = props;
    }

    /** Result of authentication: (ok, principal, authMethod, denyReason, httpStatus). */
    public static final class AuthResult {
        public final boolean ok;
        public final String principal;
        public final String method;
        public final String denyReason;
        public final int status;

        public AuthResult(boolean ok, String principal, String method, String denyReason, int status) {
            this.ok = ok;
            this.principal = principal;
            this.method = method;
            this.denyReason = denyReason;
            this.status = status;
        }
    }

    /**
     * Badge-only authentication (kpi.badge-only-auth=true). `badge` is the
     * employee's name-badge number (== the ACL USERNAME, == the LDAP cn). No
     * password is accepted — the identity is trusted from the intranet if the
     * account exists and is ACTIVE in KPI_ACL_USER_T.
     */
    public AuthResult authenticateBadge(String badge, String ip, String ua, String action) {
        if (badge == null || badge.trim().isEmpty()) {
            return deny(action, "EMPTY_BADGE", "BADGE", badge, ip, ua, 403);
        }
        String id = badge.trim();
        if (!id.matches(USERNAME_RE)) {
            return deny(action, "BAD_BADGE_FORMAT", "BADGE", id, ip, ua, 403);
        }
        KpiAclUser row = dao.aclGetUser(id);
        if (row == null || !"Y".equals(row.getActive())) {
            // generic — do not leak whether the badge number exists
            return deny(action, "UNKNOWN_BADGE", "BADGE", id, ip, ua, 403);
        }
        return new AuthResult(true, id, "BADGE", null, 200);
    }

    /**
     * Port of serve.py._kpi_authenticate. `action` ('UPLOAD'/'DELETE') is only
     * used for the audit log.
     */
    public AuthResult authenticate(String user, String pw, String ip, String ua, String action) {
        if (user == null || user.trim().isEmpty() || pw == null || pw.trim().isEmpty()) {
            return deny(action, "EMPTY_CREDENTIALS", null, user, ip, ua, 403);
        }
        if (!user.matches(USERNAME_RE)) {
            return deny(action, "BAD_USERNAME_FORMAT", null, user, ip, ua, 403);
        }

        KpiAclUser row = dao.aclGetUser(user);
        if (row == null || !"Y".equals(row.getActive())) {
            // keep the client message generic — do not leak whether the username exists
            return deny(action, "UNKNOWN_USER", null, user, ip, ua, 403);
        }

        String authMode = row.getAuthMode();
        if ("LDAP".equals(authMode) || "BOTH".equals(authMode)) {
            KpiLdapService.LdapResult r = ldap.authenticate(
                    row.getLdapUid() != null && !row.getLdapUid().isEmpty() ? row.getLdapUid() : user, pw);
            if (KpiLdapService.STATUS_OK.equals(r.status)) {
                return new AuthResult(true, user, "LDAP", null, 200);
            }
            if (KpiLdapService.STATUS_INVALID_CREDENTIALS.equals(r.status)
                    || KpiLdapService.STATUS_NO_SUCH_USER.equals(r.status)) {
                // NO local fallback in this branch, deliberately (see python).
                return deny(action, "BAD_PASSWORD", "LDAP", user, ip, ua, 403);
            }
            if (KpiLdapService.STATUS_THROTTLED.equals(r.status)) {
                return deny(action, "THROTTLED", "LDAP", user, ip, ua, 429);
            }
            if (KpiLdapService.STATUS_MISCONFIGURED.equals(r.status)) {
                return deny(action, "LDAP_MISCONFIGURED", "LDAP", user, ip, ua, 503);
            }
            if (KpiLdapService.STATUS_UNREACHABLE.equals(r.status)) {
                if ("BOTH".equals(authMode) && row.getPasswordHash() != null
                        && !row.getPasswordHash().isEmpty()) {
                    if (verifyPasswordHash(pw, row.getPasswordHash())) {
                        return new AuthResult(true, user, "LOCAL_FALLBACK", null, 200);
                    }
                    return deny(action, "BAD_PASSWORD", "LOCAL_FALLBACK", user, ip, ua, 403);
                }
                return deny(action, "LDAP_UNREACHABLE", "LDAP", user, ip, ua, 503);
            }
            // GROUP_DENIED / DISABLED / unknown -> deny safely
            return deny(action, "LDAP_" + r.status, "LDAP", user, ip, ua, 403);
        } else if ("LOCAL".equals(authMode)) {
            if (row.getPasswordHash() != null && !row.getPasswordHash().isEmpty()
                    && verifyPasswordHash(pw, row.getPasswordHash())) {
                return new AuthResult(true, user, "LOCAL", null, 200);
            }
            return deny(action, "BAD_PASSWORD", "LOCAL", user, ip, ua, 403);
        } else {
            return deny(action, "BAD_AUTH_MODE", null, user, ip, ua, 503);
        }
    }

    /**
     * Port of serve.py._kpi_authorize: admin session / is_admin='Y', else the
     * exact-match ACL grant for (year, target, verb).
     */
    public boolean authorize(String principal, String target, String verb, boolean isAdminSession) {
        if (isAdminSession) {
            return true;
        }
        KpiAclUser row = dao.aclGetUser(principal);
        if (row != null && "Y".equals(row.getIsAdmin())) {
            return true;
        }
        return dao.aclCan(principal, props.getYear(), target, verb);
    }

    /** serve.py._verify_password_hash — PBKDF2-HMAC-SHA256. The python stores
     *  "iters$salt_HEX$hash_HEX" (see serve.py:51) — both trailing parts are
     *  hex, NOT base64. Decoding them as base64 silently yields wrong-length
     *  salt/hash and every stored hash fails to verify. */
    public static boolean verifyPasswordHash(String pw, String stored) {
        if (pw == null || stored == null) {
            return false;
        }
        String[] parts = stored.split("\\$");
        if (parts.length != 3) {
            return false;
        }
        try {
            int iters = Integer.parseInt(parts[0]);
            byte[] salt = HexFormat.of().parseHex(parts[1]);
            byte[] expected = HexFormat.of().parseHex(parts[2]);
            byte[] actual = pbkdf2(pw, salt, iters, expected.length * 8);
            return MessageDigest.isEqual(expected, actual);
        } catch (Exception e) {
            return false;
        }
    }

    private static byte[] pbkdf2(String password, byte[] salt, int iterations, int bits) throws Exception {
        PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, iterations, bits);
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
    }

    private AuthResult deny(String action, String reason, String method, String user,
                            String ip, String ua, int status) {
        audit.deny(action, reason, method, user, ip, ua);
        return new AuthResult(false, null, method, reason, status);
    }
}