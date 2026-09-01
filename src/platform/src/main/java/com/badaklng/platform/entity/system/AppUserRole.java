package com.badaklng.platform.entity.system;

import com.badaklng.platform.audit.SimpleAuditEntity;
import lombok.Getter;
import lombok.Setter;

import javax.persistence.*;
import java.util.Objects;

@Getter
@Setter
@Entity
@Table(name = "app_user_role")
@IdClass(AppUserRoleId.class)
public class AppUserRole extends SimpleAuditEntity {

    @Id
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private AppUser user;

    @Id
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "role_id")
    private AppRole role;

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof AppUserRole)) return false;
        AppUserRole that = (AppUserRole) o;
        return Objects.equals(user != null ? user.getUserId() : null,
                              that.user != null ? that.user.getUserId() : null)
            && Objects.equals(role != null ? role.getRoleId() : null,
                              that.role != null ? that.role.getRoleId() : null);
    }

    @Override
    public int hashCode() {
        return Objects.hash(user != null ? user.getUserId() : null,
                            role != null ? role.getRoleId() : null);
    }
}
