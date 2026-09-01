package com.badaklng.platform.auth;

import com.badaklng.platform.entity.system.AppUser;
import com.badaklng.platform.repository.system.AppUserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.stream.Collectors;

/**
 * Spring Security UserDetailsService — loads user+roles from app_user for
 * session reconstruction after authentication. The actual credential check is
 * delegated to AuthenticationService implementations.
 */
@Service
@RequiredArgsConstructor
public class AppUserDetailsService implements UserDetailsService {

        private final AppUserRepository userRepository;

        @Override
        @Transactional(readOnly = true)
        public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
                AppUser appUser = userRepository.findByIdWithRoles(
                                userRepository.findByUsername(username)
                                                .orElseThrow(() -> new UsernameNotFoundException(
                                                                "User not found: " + username))
                                                .getUserId())
                                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + username));

                return User.builder()
                                .username(appUser.getUsername())
                                .password(appUser.getPassword() != null ? appUser.getPassword() : "")
                                .authorities(buildAuthorities(appUser))
                                .accountExpired(false)
                                .accountLocked(!"Y".equals(appUser.getActiveFlag()))
                                .credentialsExpired(false)
                                .disabled(!"Y".equals(appUser.getActiveFlag()))
                                .build();
        }

        private Collection<GrantedAuthority> buildAuthorities(AppUser user) {
                return user.getUserRoles().stream()
                                .map(ur -> ur.getRole().getRoleName())
                                .map(name -> new SimpleGrantedAuthority("ROLE_" + name))
                                .collect(Collectors.toList());
        }
}
