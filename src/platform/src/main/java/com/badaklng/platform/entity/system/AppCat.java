package com.badaklng.platform.entity.system;

import lombok.Getter;
import lombok.Setter;

import javax.persistence.*;

@Getter
@Setter
@Entity
@Table(name = "app_cat")
@IdClass(AppCatId.class)
public class AppCat {

    @Id
    @Column(name = "cat_type", length = 50, updatable = false)
    private String catType;

    @Id
    @Column(name = "cat_value", length = 50, updatable = false)
    private String catValue;

    @Column(name = "cat_label", length = 200, nullable = false)
    private String catLabel;

    @Column(name = "cat_other1", length = 200)
    private String catOther1;

    @Column(name = "cat_other2", length = 200)
    private String catOther2;

    @Column(name = "cat_other3", length = 200)
    private String catOther3;

    @Column(name = "cat_other4", length = 200)
    private String catOther4;

    @Column(name = "cat_other5", length = 200)
    private String catOther5;

    @Column(name = "is_active", length = 1, nullable = false)
    private String isActive = "Y";

    @Column(name = "order_by")
    private Integer orderBy = 0;
}
