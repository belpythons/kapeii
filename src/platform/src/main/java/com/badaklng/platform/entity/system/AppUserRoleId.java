package com.badaklng.platform.entity.system;

import java.io.Serializable;
import java.util.Objects;

public class AppUserRoleId implements Serializable {

    private String user;
    private Long role;

    public AppUserRoleId() {}

    public AppUserRoleId(String user, Long role) {
        this.user = user;
        this.role = role;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof AppUserRoleId)) return false;
        AppUserRoleId that = (AppUserRoleId) o;
        return Objects.equals(user, that.user) && Objects.equals(role, that.role);
    }

    @Override
    public int hashCode() {
        return Objects.hash(user, role);
    }
}
