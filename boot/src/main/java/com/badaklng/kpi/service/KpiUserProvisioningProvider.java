package com.badaklng.kpi.service;

import com.badaklng.platform.auth.AppUserDetailsService;
import com.badaklng.platform.entity.system.AppRole;
import com.badaklng.platform.entity.system.AppUser;
import com.badaklng.platform.entity.system.AppUserRole;
import com.badaklng.platform.entity.system.AppUserRoleId;
import com.badaklng.platform.repository.system.AppRoleRepository;
import com.badaklng.platform.repository.system.AppUserRepository;
import com.badaklng.platform.repository.system.AppUserRoleRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.ldap.core.DirContextOperations;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.ldap.authentication.LdapAuthenticator;
import org.springframework.stereotype.Component;

/**
 * Authenticates KPI LDAP users and maps their directory login to the badge
 * stored in app_user.username. LOCAL users are left to the platform provider.
 */
@Component
public class KpiUserProvisioningProvider implements AuthenticationProvider {

    private static final Logger log = LoggerFactory.getLogger(KpiUserProvisioningProvider.class);
    private static final String GENERIC_ERROR = "Username or password is not valid";

    private final AppUserRepository userRepository;
    private final AppRoleRepository roleRepository;
    private final AppUserRoleRepository userRoleRepository;
    private final AppUserDetailsService userDetailsService;

    @Autowired(required = false)
    @Qualifier("primaryLdapAuthenticator")
    private LdapAuthenticator primaryLdapAuthenticator;

    @Autowired(required = false)
    @Qualifier("secondaryLdapAuthenticator")
    private LdapAuthenticator secondaryLdapAuthenticator;

    @Value("${app.ldap.enabled:false}")
    private boolean ldapEnabled;

    @Value("${app.ldap.identity-attribute:}")
    private String identityAttribute;

    @Value("${app.ldap.name-attributes:displayName,cn,sn}")
    private String nameAttributes;

    @Value("${app.ldap.auto-provision:false}")
    private boolean autoProvision;

    @Value("${app.ldap.default-role:USER}")
    private String defaultRole;

    public KpiUserProvisioningProvider(AppUserRepository userRepository,
                                       AppRoleRepository roleRepository,
                                       AppUserRoleRepository userRoleRepository,
                                       AppUserDetailsService userDetailsService) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.userRoleRepository = userRoleRepository;
        this.userDetailsService = userDetailsService;
    }

    @Override
    public Authentication authenticate(Authentication authentication) {
        if (!ldapEnabled || primaryLdapAuthenticator == null
                || identityAttribute == null || identityAttribute.trim().isEmpty()) {
            return null;
        }

        String typed = authentication.getName() == null ? null : authentication.getName().trim();
        Object credentials = authentication.getCredentials();
        if (typed == null || typed.isEmpty() || credentials == null
                || credentials.toString().isEmpty()) {
            return null;
        }

        AppUser typedUser = userRepository.findByUsername(typed).orElse(null);
        if (typedUser != null && !"LDAP".equalsIgnoreCase(typedUser.getAuthType())) {
            return null;
        }
        if (typedUser != null) {
            log.info("LDAP login must use the directory username, not badge {}", typed);
        }

        DirContextOperations ldapUser = authenticateLdap(typed, credentials.toString());
        String badge = attribute(ldapUser, identityAttribute);
        if (badge == null) {
            log.warn("LDAP user '{}' has no {} attribute", typed, identityAttribute);
            throw new BadCredentialsException(GENERIC_ERROR);
        }

        AppUser user = ensureUser(badge, firstNonNull(ldapUser, nameAttributes.split(",")), typed);
        if (!"Y".equals(user.getActiveFlag())) {
            throw new BadCredentialsException(GENERIC_ERROR);
        }

        UserDetails details = userDetailsService.loadUserByUsername(user.getUsername());
        log.info("LDAP user '{}' authenticated as badge {}", typed, badge);
        return new UsernamePasswordAuthenticationToken(details, null, details.getAuthorities());
    }

    private DirContextOperations authenticateLdap(String username, String password) {
        UsernamePasswordAuthenticationToken token =
                new UsernamePasswordAuthenticationToken(username, password);
        RuntimeException primaryFailure;
        try {
            return primaryLdapAuthenticator.authenticate(token);
        } catch (RuntimeException e) {
            primaryFailure = e;
            log.warn("LDAP o=users failed for '{}': {}", username, rootMessage(e));
        }

        if (secondaryLdapAuthenticator != null) {
            try {
                return secondaryLdapAuthenticator.authenticate(token);
            } catch (RuntimeException e) {
                log.warn("LDAP o=jkt failed for '{}': {}", username, rootMessage(e));
                BadCredentialsException failure = new BadCredentialsException(GENERIC_ERROR, e);
                failure.addSuppressed(primaryFailure);
                throw failure;
            }
        }

        throw new BadCredentialsException(GENERIC_ERROR, primaryFailure);
    }

    private AppUser ensureUser(String badge, String fullName, String typed) {
        AppUser user = userRepository.findByUsername(badge).orElse(null);
        boolean created = false;
        if (user == null && !autoProvision) {
            log.warn("LDAP user '{}' resolved to badge {}, but APP_USER is not provisioned",
                    typed, badge);
            throw new BadCredentialsException(GENERIC_ERROR);
        }

        if (user == null) {
            user = new AppUser();
            user.setUsername(badge);
            user.setFullName(fullName == null ? badge : fullName);
            user.setAuthType("LDAP");
            user.setActiveFlag("Y");
            user = userRepository.save(user);
            created = true;
        } else if (!"LDAP".equalsIgnoreCase(user.getAuthType())) {
            log.warn("LDAP badge {} collides with a LOCAL account", badge);
            throw new BadCredentialsException(GENERIC_ERROR);
        }

        AppRole role = null;
        for (AppRole candidate : roleRepository.findByActiveFlag("Y")) {
            if (defaultRole.equals(candidate.getRoleName())) {
                role = candidate;
                break;
            }
        }

        if (role == null) {
            log.warn("Role '{}' is missing; badge {} will have no default menu", defaultRole, badge);
        } else if (!userRoleRepository.existsById(new AppUserRoleId(user.getUserId(), role.getRoleId()))) {
            AppUserRole link = new AppUserRole();
            link.setUser(user);
            link.setRole(role);
            userRoleRepository.save(link);
            log.info("Role {} assigned to badge {}", defaultRole, badge);
        }

        if (created) {
            log.info("Provisioned app_user badge {} for LDAP username '{}'", badge, typed);
        }
        return user;
    }

    private static String firstNonNull(DirContextOperations user, String[] names) {
        for (String name : names) {
            String value = attribute(user, name.trim());
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    private static String attribute(DirContextOperations user, String name) {
        if (user == null || name == null || name.isEmpty()) {
            return null;
        }
        String value = user.getStringAttribute(name);
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }

    private static String rootMessage(Throwable error) {
        Throwable cause = error;
        while (cause.getCause() != null && cause.getCause() != cause) {
            cause = cause.getCause();
        }
        return cause.getClass().getSimpleName() + ": " + cause.getMessage();
    }

    @Override
    public boolean supports(Class<?> authentication) {
        return UsernamePasswordAuthenticationToken.class.isAssignableFrom(authentication);
    }
}
