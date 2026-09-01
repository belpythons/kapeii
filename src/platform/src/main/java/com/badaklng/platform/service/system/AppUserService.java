package com.badaklng.platform.service.system;

import com.badaklng.platform.entity.system.AppRole;
import com.badaklng.platform.entity.system.AppUser;
import com.badaklng.platform.entity.system.AppUserRole;
import com.badaklng.platform.entity.system.AppUserRoleId;
import com.badaklng.platform.repository.system.AppRoleRepository;
import com.badaklng.platform.repository.system.AppUserRepository;
import com.badaklng.platform.repository.system.AppUserRoleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AppUserService {

    private final AppUserRepository userRepository;
    private final AppRoleRepository roleRepository;
    private final AppUserRoleRepository userRoleRepository;
    private final PasswordEncoder passwordEncoder;

    public List<AppUser> findAll() {
        return userRepository.findAll();
    }

    public AppUser findById(String id) {
        return userRepository.findByIdWithRoles(id)
                .orElseThrow(() -> new IllegalArgumentException("User not found: " + id));
    }

    public AppUser findByUsername(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalArgumentException("User not found: " + username));
    }

    @Transactional
    public AppUser save(AppUser user, Set<Long> roleIds) {
        if ("LOCAL".equalsIgnoreCase(user.getAuthType()) && user.getPassword() != null
                && !user.getPassword().startsWith("$2")) {
            user.setPassword(passwordEncoder.encode(user.getPassword()));
        }
        AppUser saved = userRepository.save(user);
        if (roleIds != null) {
            userRoleRepository.deleteByUserId(saved.getUserId());
            for (Long roleId : roleIds) {
                AppRole role = roleRepository.findById(roleId)
                        .orElseThrow(() -> new IllegalArgumentException("Role not found: " + roleId));
                AppUserRole ur = new AppUserRole();
                ur.setUser(saved);
                ur.setRole(role);
                userRoleRepository.save(ur);
            }
        }
        return saved;
    }

    @Transactional
    public void addRole(String userId, Long roleId) {
        AppUser user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User not found: " + userId));
        AppRole role = roleRepository.findById(roleId)
                .orElseThrow(() -> new IllegalArgumentException("Role not found: " + roleId));
        AppUserRole ur = new AppUserRole();
        ur.setUser(user);
        ur.setRole(role);
        userRoleRepository.save(ur);
    }

    @Transactional
    public void removeRole(String userId, Long roleId) {
        userRoleRepository.deleteById(new AppUserRoleId(userId, roleId));
    }

    @Transactional
    public void delete(String id) {
        AppUser user = findById(id);
        user.setActiveFlag("N");
        userRepository.save(user);
    }

    public boolean existsByUsername(String username) {
        return userRepository.existsByUsername(username);
    }

    @Transactional
    public void changePassword(String username, String currentPassword, String newPassword) {
        AppUser user = findByUsername(username);
        if (!"LOCAL".equalsIgnoreCase(user.getAuthType())) {
            throw new IllegalStateException("Password change is only allowed for LOCAL accounts");
        }
        if (!passwordEncoder.matches(currentPassword, user.getPassword())) {
            throw new IllegalArgumentException("Current password is incorrect");
        }
        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);
    }
}
