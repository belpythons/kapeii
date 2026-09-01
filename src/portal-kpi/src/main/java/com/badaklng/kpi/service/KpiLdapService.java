package com.badaklng.kpi.service;

import com.badaklng.kpi.config.KpiProps;
import org.springframework.ldap.core.support.LdapContextSource;
import org.springframework.ldap.core.ContextSource;
import org.springframework.stereotype.Service;

import javax.naming.AuthenticationException;
import javax.naming.CommunicationException;
import javax.naming.NameNotFoundException;
import javax.naming.directory.Attribute;
import javax.naming.directory.Attributes;
import javax.naming.directory.DirContext;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;

/**
 * Port of kpi_ldap.py — LDAPv3 simple-bind client driven by the kpi.ldap.*
 * settings, using Spring LDAP {@link LdapContextSource} for the bind and a
 * plain TCP socket for probe(). Behavioural contract preserved exactly:
 *
 *  - kill-switch (enabled=false) -> DISABLED, no socket;
 *  - NULL/empty username or password rejected BEFORE any socket (RFC 4513
 *    unauthenticated/anonymous bind prevention — the most important line);
 *  - username must match ^[A-Za-z0-9._-]{1,32}$;
 *  - throttle: THROTTLE_MAX_FAILURES failures within THROTTLE_WINDOW -> THROTTLED;
 *  - per-server bind, short-circuit on OK; cross-server aggregation
 *    OK > INVALID_CREDENTIALS > MISCONFIGURED > (ALL UNREACHABLE) > NO_SUCH_USER —
 *    this is what keeps the BOTH break-glass rule safe (only a full directory
 *    outage may fall back to local password);
 *  - never throws (network/BER failures map to UNREACHABLE).
 */
@Service
public class KpiLdapService {

    public static final String STATUS_OK = "OK";
    public static final String STATUS_INVALID_CREDENTIALS = "INVALID_CREDENTIALS";
    public static final String STATUS_NO_SUCH_USER = "NO_SUCH_USER";
    public static final String STATUS_UNREACHABLE = "UNREACHABLE";
    public static final String STATUS_MISCONFIGURED = "MISCONFIGURED";
    public static final String STATUS_DISABLED = "DISABLED";
    public static final String STATUS_THROTTLED = "THROTTLED";

    private static final String USERNAME_ALLOWLIST_RE = "^[A-Za-z0-9._-]{1,32}$";
    private static final Set<Character> DN_SPECIAL = java.util.Collections.unmodifiableSet(
            new java.util.HashSet<>(java.util.Arrays.asList('\\', ',', '+', '"', '<', '>', ';', '=')));

    /** LdapResult(username normalized only when needed; mirrors namedtuple). */
    public static final class LdapResult {
        public final String status;
        public final String serverTried;
        public final String detail;
        public final long elapsedMs;

        public LdapResult(String status, String serverTried, String detail, long elapsedMs) {
            this.status = status;
            this.serverTried = serverTried;
            this.detail = detail;
            this.elapsedMs = elapsedMs;
        }
    }

    private final KpiProps props;
    private final Map<String, ConcurrentLinkedDeque<Long>> throttleFailures = new ConcurrentHashMap<>();

    public KpiLdapService(KpiProps props) {
        this.props = props;
    }

    // ── throttle ──────────────────────────────────────────────────────────────

    private boolean throttleIsBlocked(String username) {
        long now = System.currentTimeMillis();
        long cutoff = now - props.getLdap().getThrottleWindowSec() * 1000L;
        ConcurrentLinkedDeque<Long> list = throttleFailures.get(username);
        if (list == null) {
            return false;
        }
        synchronized (list) {
            list.removeIf(t -> t < cutoff);
            return list.size() >= props.getLdap().getThrottleMaxFailures();
        }
    }

    private void throttleRecordFailure(String username) {
        if (username == null) {
            return;
        }
        ConcurrentLinkedDeque<Long> list = throttleFailures.computeIfAbsent(username,
                k -> new ConcurrentLinkedDeque<>());
        synchronized (list) {
            list.addLast(System.currentTimeMillis());
        }
    }

    private void throttleClear(String username) {
        if (username == null) {
            return;
        }
        ConcurrentLinkedDeque<Long> list = throttleFailures.get(username);
        if (list != null) {
            synchronized (list) {
                list.clear();
            }
        }
    }

    // ── public API ────────────────────────────────────────────────────────────

    /**
     * authenticate(username, password). Mirrors kpi_ldap.authenticate() step for
     * step, including the pre-socket rejections and cross-server aggregation.
     */
    public LdapResult authenticate(String username, String password) {
        long start = System.currentTimeMillis();

        // 1) kill-switch
        if (!props.getLdap().isEnabled()) {
            return new LdapResult(STATUS_DISABLED, "", "LDAP dinonaktifkan via kpi.ldap.enabled=false",
                    System.currentTimeMillis() - start);
        }

        // 2) reject None/empty BEFORE socket — prevents unauthenticated/anonymous bind
        if (username == null || password == null) {
            return new LdapResult(STATUS_INVALID_CREDENTIALS, "",
                    "username/password None", System.currentTimeMillis() - start);
        }
        String un = username.trim();
        String pw = password;
        if (un.isEmpty() || pw.isEmpty() || pw.trim().isEmpty()) {
            // Matches kpi_ldap.py: username_norm is still None at this point,
            // so early empty-credential failures are throttled under the empty
            // key "" — never under a (valid-looking) username.
            throttleRecordFailure("");
            return new LdapResult(STATUS_INVALID_CREDENTIALS, "",
                    "username/password kosong atau hanya spasi — ditolak sebelum socket dibuka",
                    System.currentTimeMillis() - start);
        }

        // 3) username allowlist before assembling the DN
        if (!un.matches(USERNAME_ALLOWLIST_RE)) {
            throttleRecordFailure(un);
            return new LdapResult(STATUS_INVALID_CREDENTIALS, "",
                    "username tidak sesuai pola yang diizinkan (^[A-Za-z0-9._-]{1,32}$)",
                    System.currentTimeMillis() - start);
        }

        // throttle check (read-only, does not increment)
        if (throttleIsBlocked(un)) {
            return new LdapResult(STATUS_THROTTLED, "",
                    "terlalu banyak kegagalan dalam beberapa detik terakhir untuk username ini — coba lagi nanti",
                    System.currentTimeMillis() - start);
        }

        // 4) server list
        List<ServerSpec> servers = parseServers(props.getLdap().getServers());
        if (servers.isEmpty()) {
            throttleRecordFailure(un);
            return new LdapResult(STATUS_MISCONFIGURED, "",
                    "KPI_LDAP_SERVERS kosong/tidak valid", System.currentTimeMillis() - start);
        }

        List<ServerResult> results = new ArrayList<>();
        for (ServerSpec s : servers) {
            ServerResult r;
            try {
                r = tryOneServer(s, un, pw);
            } catch (Exception e) {
                r = new ServerResult(s.base, STATUS_UNREACHABLE,
                        "exception tak terduga: " + e);
            }
            results.add(r);
            if (STATUS_OK.equals(r.status)) {
                throttleClear(un);
                return new LdapResult(STATUS_OK, r.serverTried, r.detail,
                        System.currentTimeMillis() - start);
            }
        }

        String basesTried = joinBases(results);
        String allDetails = joinDetails(results);

        if (anyStatus(results, STATUS_INVALID_CREDENTIALS)) {
            throttleRecordFailure(un);
            return new LdapResult(STATUS_INVALID_CREDENTIALS, basesTried,
                    firstDetail(results, STATUS_INVALID_CREDENTIALS), System.currentTimeMillis() - start);
        }
        if (anyStatus(results, STATUS_MISCONFIGURED)) {
            throttleRecordFailure(un);
            return new LdapResult(STATUS_MISCONFIGURED, basesTried,
                    firstDetail(results, STATUS_MISCONFIGURED), System.currentTimeMillis() - start);
        }
        if (allStatus(results, STATUS_UNREACHABLE)) {
            throttleRecordFailure(un);
            return new LdapResult(STATUS_UNREACHABLE, basesTried, allDetails,
                    System.currentTimeMillis() - start);
        }
        // fallback: mixed UNREACHABLE + NO_SUCH_USER, or all NO_SUCH_USER
        throttleRecordFailure(un);
        return new LdapResult(STATUS_NO_SUCH_USER, basesTried, allDetails,
                System.currentTimeMillis() - start);
    }

    /**
     * probe(): TCP connect-and-close to the FIRST configured server — the same
     * choice as kpi_ldap.py. Does not touch the throttle or perform any bind.
     */
    public LdapResult probe() {
        long start = System.currentTimeMillis();
        List<ServerSpec> servers = parseServers(props.getLdap().getServers());
        if (servers.isEmpty()) {
            return new LdapResult(STATUS_UNREACHABLE, "",
                    "KPI_LDAP_SERVERS kosong/tidak valid", System.currentTimeMillis() - start);
        }
        ServerSpec first = servers.get(0);
        String[] hp = parseHostPort(first.url);
        if (hp == null) {
            return new LdapResult(STATUS_UNREACHABLE, "",
                    "URL LDAP tidak valid: " + first.url, System.currentTimeMillis() - start);
        }
        String host = hp[0];
        int port = Integer.parseInt(hp[1]);
        try (Socket sock = new Socket()) {
            sock.connect(new InetSocketAddress(host, port), (int) (props.getLdap().getConnectTimeout() * 1000));
            return new LdapResult(STATUS_OK, first.base,
                    "TCP connect ke " + host + ":" + port + " berhasil", System.currentTimeMillis() - start);
        } catch (IOException e) {
            return new LdapResult(STATUS_UNREACHABLE, first.base,
                    "TCP connect gagal: " + e.getClass().getSimpleName() + ": " + e.getMessage(),
                    System.currentTimeMillis() - start);
        } catch (Exception e) {
            return new LdapResult(STATUS_UNREACHABLE, first.base,
                    "exception tak terduga saat probe: " + e.getClass().getSimpleName() + ": " + e.getMessage(),
                    System.currentTimeMillis() - start);
        }
    }

    // ── internals ─────────────────────────────────────────────────────────────

    /**
     * Stage 9: resolve the org POSITION of a user for view gating.
     * Resolution order:
     *   1) static override map (kpi.view-access.positions / KPI_VIEW_POSITIONS,
     *      "username:position;...") — consulted even when LDAP is disabled, so
     *      an operator can bootstrap view gating without the directory and the
     *      H2 tests stay deterministic;
     *   2) LDAP attribute read of kpi.ldap.position-attribute on the user's
     *      entry (cn={uid},{base}) — anonymous lookup, never throwing.
     * Returns null when undefined (untracked user, disabled, bad input, or any
     *   directory failure). The caller treats null as "no position → no view
     *   access except admin bypass".
     */
    public String positionOf(String username) {
        if (username != null) {
            String override = props.getViewAccess().positionMap().get(username.trim());
            if (override != null) {
                return override;
            }
        }
        if (!props.getLdap().isEnabled() || username == null) {
            return null;
        }
        String attr = props.getLdap().getPositionAttribute();
        if (attr == null || attr.trim().isEmpty()) {
            return null;
        }
        String un = username.trim();
        if (!un.matches(USERNAME_ALLOWLIST_RE)) {
            return null;
        }
        List<ServerSpec> servers = parseServers(props.getLdap().getServers());
        for (ServerSpec s : servers) {
            String value = readPositionAttribute(s, un, attr.trim());
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    /** Anonymous attribute read of the user's entry. Never throws — returns null. */
    private String readPositionAttribute(ServerSpec s, String username, String attr) {
        if (parseHostPort(s.url) == null) {
            return null;
        }
        String dn = "cn=" + escapeDnValue(username) + "," + s.base;
        LdapContextSource cs = new LdapContextSource();
        cs.setUrl(s.url);
        cs.setBase("");
        cs.setCacheEnvironmentProperties(false);
        Hashtable<String, Object> env = new Hashtable<>();
        env.put("com.sun.jndi.ldap.connect.timeout",
                String.valueOf((long) (props.getLdap().getConnectTimeout() * 1000)));
        env.put("com.sun.jndi.ldap.read.timeout",
                String.valueOf((long) (props.getLdap().getReadTimeout() * 1000)));
        cs.setBaseEnvironmentProperties(env);
        try {
            cs.afterPropertiesSet();
            DirContext dc = cs.getReadOnlyContext();
            try {
                Attributes attrs = dc.getAttributes(dn, new String[]{attr});
                Attribute a = attrs == null ? null : attrs.get(attr);
                if (a != null) {
                    Object v = a.get();
                    if (v != null) {
                        String sval = String.valueOf(v).trim();
                        if (!sval.isEmpty()) {
                            return sval;
                        }
                    }
                }
            } finally {
                try {
                    dc.close();
                } catch (Exception ignored) {
                }
            }
        } catch (Exception e) {
            // never throw — a directory hiccup must not take the view path down
        }
        return null;
    }

    private ServerResult tryOneServer(ServerSpec s, String username, String password) {
        // kpi_ldap._try_one_server maps a malformed URL to UNREACHABLE, not
        // MISCONFIGURED (the ValueError is caught and reported as transport
        // failure).
        if (parseHostPort(s.url) == null) {
            return new ServerResult(s.base, STATUS_UNREACHABLE,
                    "konfigurasi URL salah: " + s.url);
        }
        String escaped = escapeDnValue(username);
        String dn = props.getLdap().getBindDnTpl().replace("{uid}", escaped).replace("{base}", s.base);

        LdapContextSource cs = new LdapContextSource();
        cs.setUrl(s.url);
        cs.setBase("");
        cs.setCacheEnvironmentProperties(false);
        Hashtable<String, Object> env = new Hashtable<>();
        env.put("com.sun.jndi.ldap.connect.timeout", String.valueOf((long) (props.getLdap().getConnectTimeout() * 1000)));
        env.put("com.sun.jndi.ldap.read.timeout", String.valueOf((long) (props.getLdap().getReadTimeout() * 1000)));
        cs.setBaseEnvironmentProperties(env);
        try {
            cs.afterPropertiesSet();
            ContextSource ctx = cs;
            ctx.getContext(dn, password); // perform the simple bind
            return new ServerResult(s.base, STATUS_OK, "bind OK ke " + dn);
        } catch (Exception e) {
            // Spring LDAP throws unchecked org.springframework.ldap.* wrappers
            // (AuthenticationException, NameNotFoundException, CommunicationException,
            // ...) around the javax.naming exceptions; walk the cause chain to find
            // the JDK exception that tells us what the directory actually said.
            Throwable t = e;
            while (t != null) {
                if (t instanceof NameNotFoundException) {
                    return new ServerResult(s.base, STATUS_NO_SUCH_USER, "rc=32 name=" + dn);
                }
                if (t instanceof AuthenticationException) {
                    return new ServerResult(s.base, STATUS_INVALID_CREDENTIALS, "rc=49 bind ditolak untuk " + dn);
                }
                if (t instanceof CommunicationException) {
                    return new ServerResult(s.base, STATUS_UNREACHABLE,
                            "gangguan komunikasi dgn " + s.url + " ("
                                    + t.getClass().getSimpleName() + ": " + t.getMessage() + ")");
                }
                t = t.getCause();
            }
            return new ServerResult(s.base, STATUS_MISCONFIGURED,
                    e.getClass().getSimpleName() + ": " + e.getMessage());
        }
    }

    private static final class ServerSpec {
        final String url;
        final String base;

        ServerSpec(String url, String base) {
            this.url = url;
            this.base = base;
        }
    }

    private static final class ServerResult {
        final String serverTried;
        final String status;
        final String detail;

        ServerResult(String serverTried, String status, String detail) {
            this.serverTried = serverTried;
            this.status = status;
            this.detail = detail;
        }
    }

    static List<ServerSpec> parseServers(String raw) {
        List<ServerSpec> out = new ArrayList<>();
        if (raw == null) {
            return out;
        }
        for (String pair : raw.split(";")) {
            String p = pair.trim();
            if (p.isEmpty() || !p.contains("|")) {
                continue;
            }
            int idx = p.indexOf('|');
            String url = p.substring(0, idx).trim();
            String base = p.substring(idx + 1).trim();
            if (!url.isEmpty() && !base.isEmpty()) {
                out.add(new ServerSpec(url, base));
            }
        }
        return out;
    }

    static String[] parseHostPort(String url) {
        if (url == null || !url.contains("//")) {
            return null;
        }
        String rest = url.substring(url.indexOf("//") + 2);
        if (rest.isEmpty()) {
            return null;
        }
        if (rest.contains(":")) {
            int idx = rest.lastIndexOf(':');
            return new String[]{rest.substring(0, idx), rest.substring(idx + 1)};
        }
        return new String[]{rest, url.startsWith("ldaps") ? "636" : "389"};
    }

    /** RFC 4514 §2.4 DN value escaping — second line of defense. */
    static String escapeDnValue(String value) {
        if (value == null || value.isEmpty()) {
            return value == null ? "" : value;
        }
        StringBuilder out = new StringBuilder();
        int last = value.length() - 1;
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            if (DN_SPECIAL.contains(ch)) {
                out.append('\\').append(ch);
            } else if (ch < 0x20) {
                out.append(String.format("\\%02X", (int) ch));
            } else if (ch == '#' && i == 0) {
                out.append("\\#");
            } else if (ch == ' ' && (i == 0 || i == last)) {
                out.append("\\ ");
            } else {
                out.append(ch);
            }
        }
        return out.toString();
    }

    private static boolean anyStatus(List<ServerResult> rs, String status) {
        for (ServerResult r : rs) {
            if (r.status.equals(status)) {
                return true;
            }
        }
        return false;
    }

    private static boolean allStatus(List<ServerResult> rs, String status) {
        for (ServerResult r : rs) {
            if (!r.status.equals(status)) {
                return false;
            }
        }
        return true;
    }

    private static String firstDetail(List<ServerResult> rs, String status) {
        for (ServerResult r : rs) {
            if (r.status.equals(status)) {
                return r.detail;
            }
        }
        return "";
    }

    private static String joinBases(List<ServerResult> rs) {
        StringBuilder sb = new StringBuilder();
        for (ServerResult r : rs) {
            if (sb.length() > 0) {
                sb.append(',');
            }
            sb.append(r.serverTried);
        }
        return sb.toString();
    }

    private static String joinDetails(List<ServerResult> rs) {
        StringBuilder sb = new StringBuilder();
        for (ServerResult r : rs) {
            if (sb.length() > 0) {
                sb.append("; ");
            }
            sb.append(r.detail);
        }
        return sb.toString();
    }
}