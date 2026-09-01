package com.badaklng.platform.model.system;

import com.badaklng.platform.model.BaseForm;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public final class AppLogForm extends BaseForm {

    public static final String LIST_URL = "/admin/log";

    private String logAction;
    private String logModule;
    private String logDetail;
    private String logIp;
    private String addedBy;
    private String addedDateFrom;
    private String addedDateTo;
}
