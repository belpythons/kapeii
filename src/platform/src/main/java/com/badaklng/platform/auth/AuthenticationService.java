package com.badaklng.platform.auth;

import com.badaklng.platform.entity.system.AppUser;

/**
 * Pluggable authentication strategy.
 * Implement for LDAP or LOCAL authentication modes.
 */
public interface AuthenticationService {

    /**
     * Authenticate the user with the given credentials.
     *
     * @param username the login username
     * @param password the raw password
     * @return the authenticated AppUser
     * @throws AuthenticationException if credentials are invalid
     */
    AppUser authenticate(String username, String password) throws AuthenticationException;

    /**
     * Returns the auth type handled by this implementation (e.g. "LDAP", "LOCAL").
     */
    String getAuthType();
}
