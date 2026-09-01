package com.badaklng.platform.entity.system;

import com.badaklng.platform.audit.SimpleAuditEntity;
import lombok.Getter;
import lombok.Setter;

import javax.persistence.*;
import java.util.Objects;

@Getter
@Setter
@Entity
@Table(name = "app_role_menu")
@IdClass(AppRoleMenuId.class)
public class AppRoleMenu extends SimpleAuditEntity {

    @Id
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "role_id")
    private AppRole role;

    @Id
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "menu_id")
    private AppMenu menu;

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof AppRoleMenu)) return false;
        AppRoleMenu that = (AppRoleMenu) o;
        return Objects.equals(role != null ? role.getRoleId() : null,
                              that.role != null ? that.role.getRoleId() : null)
            && Objects.equals(menu != null ? menu.getMenuId() : null,
                              that.menu != null ? that.menu.getMenuId() : null);
    }

    @Override
    public int hashCode() {
        return Objects.hash(role != null ? role.getRoleId() : null,
                            menu != null ? menu.getMenuId() : null);
    }
}
