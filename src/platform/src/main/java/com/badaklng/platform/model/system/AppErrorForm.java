package com.badaklng.platform.model.system;

import com.badaklng.platform.model.BaseForm;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public final class AppErrorForm extends BaseForm {

    public static final String LIST_URL = "/admin/error";

    private String errorId;
    private String errorType;
    private String errorLog;
    private String errorUrl;
    private String errorIp;
    private String addedBy;
    private String isSolved = "N";
    private String solvedBy;
    private String errorTimeFrom;
    private String errorTimeTo;
}
