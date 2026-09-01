package com.badaklng.platform.entity.system;

import java.io.Serializable;
import java.util.Objects;

public class AppRoleMenuId implements Serializable {

    private Long role;
    private Long menu;

    public AppRoleMenuId() {}

    public AppRoleMenuId(Long role, Long menu) {
        this.role = role;
        this.menu = menu;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof AppRoleMenuId)) return false;
        AppRoleMenuId that = (AppRoleMenuId) o;
        return Objects.equals(role, that.role) && Objects.equals(menu, that.menu);
    }

    @Override
    public int hashCode() {
        return Objects.hash(role, menu);
    }
}
