package com.badaklng.platform.auth;

/**
 * Thrown when authentication fails (bad credentials, user not found, account disabled, etc.)
 */
public class AuthenticationException extends RuntimeException {

    public AuthenticationException(String message) {
        super(message);
    }

    public AuthenticationException(String message, Throwable cause) {
        super(message, cause);
    }
}
