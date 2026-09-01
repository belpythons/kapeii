package com.badaklng.platform.model.system;

import com.badaklng.platform.entity.system.AppUser;
import com.badaklng.platform.model.BaseForm;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;

@Getter
@Setter
@NoArgsConstructor
public class AppUserForm extends BaseForm {

    public static final String LIST_URL = "/admin/user";
    public static final String FORM_URL = "/admin/user/form";

    private String userId;
    private String username;
    private String password;
    private String fullName;
    private String email;
    private String authType = "LOCAL";
    private String activeFlag = "Y";
    private Set<Long> roleIds = new HashSet<>();

    public static AppUserForm from(AppUser user) {
        AppUserForm f = new AppUserForm();
        f.userId = user.getUserId();
        f.username = user.getUsername();
        f.fullName = user.getFullName();
        f.email = user.getEmail();
        f.authType = user.getAuthType();
        f.activeFlag = user.getActiveFlag();
        f.roleIds = user.getUserRoles().stream()
                .map(ur -> ur.getRole().getRoleId())
                .collect(Collectors.toSet());
        return f;
    }

    public AppUser toEntity() {
        AppUser u = new AppUser();
        // Canonicalize blank → null so Spring Data JPA's save() picks persist()
        // (triggering AppUser#@PrePersist generateId) instead of merge("") which
        // would overwrite an existing row that happens to have user_id="".
        u.setUserId(userId == null || userId.trim().isEmpty() ? null : userId);
        u.setUsername(username);
        u.setPassword(password);
        u.setFullName(fullName);
        u.setEmail(email);
        u.setAuthType(authType);
        u.setActiveFlag(activeFlag);
        return u;
    }
}
