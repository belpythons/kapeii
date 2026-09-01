package com.badaklng.platform.auth;

import com.badaklng.platform.entity.system.AppUser;
import com.badaklng.platform.repository.system.AppUserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class LocalAuthenticationService implements AuthenticationService {

    private final AppUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public AppUser authenticate(String username, String password) throws AuthenticationException {
        AppUser user = userRepository.findByUsername(username)
                .orElseThrow(() -> new AuthenticationException("User not found: " + username));

        if (!"Y".equals(user.getActiveFlag())) {
            throw new AuthenticationException("Account is disabled: " + username);
        }
        if (!"LOCAL".equalsIgnoreCase(user.getAuthType())) {
            throw new AuthenticationException("User is not configured for LOCAL auth: " + username);
        }
        if (!passwordEncoder.matches(password, user.getPassword())) {
            throw new AuthenticationException("Invalid password for user: " + username);
        }
        return user;
    }

    @Override
    public String getAuthType() {
        return "LOCAL";
    }
}
