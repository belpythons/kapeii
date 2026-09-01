package com.badaklng.platform.entity.system;

import com.badaklng.platform.audit.FullAuditEntity;
import lombok.Getter;
import lombok.Setter;

import javax.persistence.*;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Getter
@Setter
@Entity
@Table(name = "app_user")
public class AppUser extends FullAuditEntity {

    @Id
    @Column(name = "user_id", length = 36, updatable = false, nullable = false)
    private String userId;

    @Column(name = "username", length = 50, nullable = false, unique = true)
    private String username;

    @Column(name = "password", length = 100)
    private String password;

    @Column(name = "full_name", length = 100)
    private String fullName;

    @Column(name = "email", length = 100)
    private String email;

    @Column(name = "auth_type", length = 10, nullable = false)
    private String authType; // LDAP or LOCAL

    @Column(name = "active_flag", length = 1, nullable = false)
    private String activeFlag = "Y";

    @OneToMany(mappedBy = "user", fetch = FetchType.LAZY)
    private Set<AppUserRole> userRoles = new HashSet<>();

    @PrePersist
    private void generateId() {
        if (userId == null) {
            userId = UUID.randomUUID().toString();
        }
    }
}
