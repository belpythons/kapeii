package com.badaklng.platform.model.system;

import com.badaklng.platform.entity.system.AppCat;
import com.badaklng.platform.model.BaseForm;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class AppCatForm extends BaseForm {

    public static final String LIST_URL = "/admin/cat";
    public static final String FORM_URL = "/admin/cat/form";

    private String catType;
    private String catValue;
    private String catLabel;
    private String catOther1;
    private String catOther2;
    private String catOther3;
    private String catOther4;
    private String catOther5;
    private String isActive = "Y";
    private Integer orderBy = 0;

    public static AppCatForm from(AppCat cat) {
        AppCatForm f = new AppCatForm();
        f.catType = cat.getCatType();
        f.catValue = cat.getCatValue();
        f.catLabel = cat.getCatLabel();
        f.catOther1 = cat.getCatOther1();
        f.catOther2 = cat.getCatOther2();
        f.catOther3 = cat.getCatOther3();
        f.catOther4 = cat.getCatOther4();
        f.catOther5 = cat.getCatOther5();
        f.isActive = cat.getIsActive();
        f.orderBy = cat.getOrderBy();
        return f;
    }

    public AppCat toEntity() {
        AppCat c = new AppCat();
        c.setCatType(catType != null ? catType.toUpperCase().trim() : null);
        c.setCatValue(catValue != null ? catValue.trim() : null);
        c.setCatLabel(catLabel);
        c.setCatOther1(catOther1);
        c.setCatOther2(catOther2);
        c.setCatOther3(catOther3);
        c.setCatOther4(catOther4);
        c.setCatOther5(catOther5);
        c.setIsActive(isActive);
        c.setOrderBy(orderBy != null ? orderBy : 0);
        return c;
    }
}
