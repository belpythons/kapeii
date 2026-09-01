package com.badaklng.platform.model.system;

import com.badaklng.platform.entity.system.AppMenu;
import com.badaklng.platform.model.BaseForm;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class AppMenuForm extends BaseForm {

    public static final String LIST_URL = "/admin/menu";
    public static final String FORM_URL = "/admin/menu/form";

    private Long menuId;
    private String menuName;
    private Long pageId;
    private String menuIcon;
    private Integer menuOrder = 0;
    private String activeFlag = "Y";
    private Long parentMenuId;

    public static AppMenuForm from(AppMenu menu) {
        AppMenuForm f = new AppMenuForm();
        f.menuId = menu.getMenuId();
        f.menuName = menu.getMenuName();
        f.pageId = menu.getPage() != null ? menu.getPage().getPageId() : null;
        f.menuIcon = menu.getMenuIcon();
        f.menuOrder = menu.getMenuOrder();
        f.activeFlag = menu.getActiveFlag();
        f.parentMenuId = menu.getParent() != null ? menu.getParent().getMenuId() : null;
        return f;
    }

    public AppMenu toEntity() {
        AppMenu m = new AppMenu();
        m.setMenuId(menuId);
        m.setMenuName(menuName);
        m.setMenuIcon(menuIcon);
        m.setMenuOrder(menuOrder);
        m.setActiveFlag(activeFlag);
        return m;
    }
}
