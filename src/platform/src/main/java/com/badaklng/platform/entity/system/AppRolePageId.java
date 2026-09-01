package com.badaklng.platform.entity.system;

import java.io.Serializable;
import java.util.Objects;

public class AppRolePageId implements Serializable {

    private Long role;
    private Long page;

    public AppRolePageId() {}

    public AppRolePageId(Long role, Long page) {
        this.role = role;
        this.page = page;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof AppRolePageId)) return false;
        AppRolePageId that = (AppRolePageId) o;
        return Objects.equals(role, that.role) && Objects.equals(page, that.page);
    }

    @Override
    public int hashCode() {
        return Objects.hash(role, page);
    }
}
