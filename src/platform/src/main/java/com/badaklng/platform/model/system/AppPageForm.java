package com.badaklng.platform.model.system;

import com.badaklng.platform.entity.system.AppPage;
import com.badaklng.platform.model.BaseForm;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class AppPageForm extends BaseForm {

    public static final String LIST_URL = "/admin/page";
    public static final String FORM_URL = "/admin/page/form";

    private Long pageId;
    private String pageName;
    private String pageUrl;
    private String pageDesc;
    private String activeFlag = "Y";

    public static AppPageForm from(AppPage page) {
        AppPageForm f = new AppPageForm();
        f.pageId = page.getPageId();
        f.pageName = page.getPageName();
        f.pageUrl = page.getPageUrl();
        f.pageDesc = page.getPageDesc();
        f.activeFlag = page.getActiveFlag();
        return f;
    }

    public AppPage toEntity() {
        AppPage p = new AppPage();
        p.setPageId(pageId);
        p.setPageName(pageName);
        p.setPageUrl(pageUrl);
        p.setPageDesc(pageDesc);
        p.setActiveFlag(activeFlag);
        return p;
    }
}
