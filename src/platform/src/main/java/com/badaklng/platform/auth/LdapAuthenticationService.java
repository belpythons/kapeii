package com.badaklng.platform.auth;

import com.badaklng.platform.entity.system.AppUser;
import com.badaklng.platform.repository.system.AppUserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.ldap.core.LdapTemplate;
import org.springframework.ldap.support.LdapUtils;
import org.springframework.stereotype.Component;

import javax.naming.directory.Attribute;
import javax.naming.directory.Attributes;
import javax.naming.directory.DirContext;

/**
 * Direct-bind LDAP authentication — no manager credentials required.
 *
 * Configuration:
 *   spring.ldap.urls               — e.g. ldap://rldapbtg.badaklng.com:389
 *   app.ldap.user-dn-pattern       — DN template with {0} placeholder for the
 *                                    typed username, e.g. "cn={0},o=users"
 *   app.ldap.identity-attribute    — (optional) name of an LDAP attribute
 *                                    whose value identifies the user in
 *                                    app_user.username, e.g. "badgeNumber".
 *                                    When set, the typed value is treated as
 *                                    the LDAP login key only (used to build
 *                                    the bind DN); after a successful bind,
 *                                    this attribute is read from the LDAP
 *                                    entry and used to look up the local
 *                                    app_user row. When unset (default), the
 *                                    typed value is also used for the local
 *                                    lookup.
 *   app.ldap.enabled               — set to true to register LdapTemplate
 */
@Component
public class LdapAuthenticationService implements AuthenticationService {

    @Autowired
    private AppUserRepository userRepository;

    @Autowired(required = false)
    private LdapTemplate ldapTemplate;

    @Value("${app.ldap.user-dn-pattern:cn={0},o=users}")
    private String userDnPattern;

    @Value("${app.ldap.identity-attribute:}")
    private String identityAttribute;

    public boolean isAvailable() {
        return ldapTemplate != null;
    }

    /** True when the typed value is only an LDAP login key and the local
     *  app_user lookup uses an attribute read post-bind. */
    public boolean isAttributeBased() {
        return identityAttribute != null && !identityAttribute.trim().isEmpty();
    }

    @Override
    public AppUser authenticate(String username, String password) throws AuthenticationException {
        if (ldapTemplate == null) {
            throw new AuthenticationException("LDAP is not configured");
        }
        if (username == null || username.isEmpty() || password == null || password.isEmpty()) {
            throw new AuthenticationException("Username and password are required");
        }

        String userDn = userDnPattern.replace("{0}", username);
        String localKey = username;

        DirContext ctx = null;
        try {
            ctx = ldapTemplate.getContextSource().getContext(userDn, password);

            if (isAttributeBased()) {
                Attributes attrs = ctx.getAttributes(userDn, new String[] { identityAttribute });
                Attribute attr = attrs == null ? null : attrs.get(identityAttribute);
                if (attr == null || attr.get() == null) {
                    throw new AuthenticationException(
                            "LDAP entry " + userDn + " has no " + identityAttribute + " attribute");
                }
                localKey = attr.get().toString();
            }
        } catch (org.springframework.ldap.AuthenticationException badCreds) {
            throw new AuthenticationException("Invalid LDAP credentials");
        } catch (org.springframework.ldap.NamingException e) {
            throw new AuthenticationException("LDAP server error: " + e.getMessage(), e);
        } catch (javax.naming.NamingException e) {
            throw new AuthenticationException("LDAP attribute read error: " + e.getMessage(), e);
        } finally {
            LdapUtils.closeContext(ctx);
        }

        final String key = localKey;
        AppUser user = userRepository.findByUsername(key)
                .orElseThrow(() -> new AuthenticationException(
                        "LDAP user '" + key + "' is not provisioned in app_user"));

        if (!"Y".equals(user.getActiveFlag())) {
            throw new AuthenticationException("User disabled");
        }

        return user;
    }

    @Override
    public String getAuthType() {
        return "LDAP";
    }
}
