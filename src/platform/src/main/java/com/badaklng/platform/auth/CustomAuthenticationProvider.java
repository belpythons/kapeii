package com.badaklng.platform.auth;

import com.badaklng.platform.entity.system.AppUser;
import com.badaklng.platform.repository.system.AppUserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;

/**
 * Authentication routing.
 *
 * Two modes — both flatten failures to {@link BadCredentialsException} with a
 * generic message so usernames can't be probed:
 *
 *  1. Attribute-based LDAP (when app.ldap.identity-attribute is set):
 *     - The typed value is treated as the LDAP login key (e.g. cn).
 *     - Tries LDAP bind first. On success, the platform reads the configured
 *       attribute (e.g. badgeNumber) from the LDAP entry and uses that to
 *       look up the local app_user row.
 *     - On bad credentials → reject. On LDAP server unreachable → fall
 *       through to LOCAL using the typed value (so a known-LOCAL user with
 *       the same typed value still works during an LDAP outage).
 *
 *  2. auth_type-driven (default, when identity-attribute is not set):
 *     - Pre-lookup app_user by typed username; route by app_user.auth_type.
 *     - LDAP users bind with cn={typed-value},o=users; the same typed value
 *       must also match app_user.username.
 */
@Component
public class CustomAuthenticationProvider implements AuthenticationProvider {

    @Autowired
    private LdapAuthenticationService ldapAuthService;

    @Autowired
    private LocalAuthenticationService localAuthService;

    @Autowired
    private AppUserDetailsService userDetailsService;

    @Autowired
    private AppUserRepository userRepository;

    private static final String GENERIC_ERROR = "Username or password is not valid";

    @Override
    public Authentication authenticate(Authentication authentication)
            throws org.springframework.security.core.AuthenticationException {
        String username = authentication.getName();
        String password = authentication.getCredentials().toString();

        try {
            AppUser user = resolveUser(username, password);
            UserDetails details = userDetailsService.loadUserByUsername(user.getUsername());
            return new UsernamePasswordAuthenticationToken(details, null, details.getAuthorities());
        } catch (AuthenticationException e) {
            throw new BadCredentialsException(GENERIC_ERROR);
        }
    }

    private AppUser resolveUser(String username, String password) throws AuthenticationException {
        // Try app_user lookup by the typed value first. This is the canonical
        // path for LOCAL users (admin/sysadm) and for LDAP users whose
        // app_user.username matches what they type at the login form.
        AppUser stored = userRepository.findByUsername(username).orElse(null);
        if (stored != null) {
            if (!"Y".equals(stored.getActiveFlag())) {
                throw new AuthenticationException("User disabled");
            }
            if ("LDAP".equalsIgnoreCase(stored.getAuthType())) {
                if (!ldapAuthService.isAvailable()) {
                    throw new AuthenticationException("LDAP is not configured");
                }
                return ldapAuthService.authenticate(username, password);
            }
            return localAuthService.authenticate(username, password);
        }

        // No app_user row matches the typed value. If attribute-based LDAP is
        // configured, the typed value might be the LDAP login key (e.g. cn);
        // try the bind, then look up the local user by the resolved attribute
        // (e.g. badgeNumber) inside LdapAuthenticationService.
        if (ldapAuthService.isAvailable() && ldapAuthService.isAttributeBased()) {
            return ldapAuthService.authenticate(username, password);
        }

        throw new AuthenticationException("User not found");
    }

    @Override
    public boolean supports(Class<?> authentication) {
        return UsernamePasswordAuthenticationToken.class.isAssignableFrom(authentication);
    }
}
