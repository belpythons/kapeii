package com.badaklng.platform.entity.system;

import java.io.Serializable;
import java.util.Objects;

public class AppCatId implements Serializable {

    private String catType;
    private String catValue;

    public AppCatId() {}

    public AppCatId(String catType, String catValue) {
        this.catType  = catType;
        this.catValue = catValue;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof AppCatId)) return false;
        AppCatId that = (AppCatId) o;
        return Objects.equals(catType, that.catType) && Objects.equals(catValue, that.catValue);
    }

    @Override
    public int hashCode() {
        return Objects.hash(catType, catValue);
    }
}
