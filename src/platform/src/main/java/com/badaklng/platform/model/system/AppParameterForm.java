package com.badaklng.platform.model.system;

import com.badaklng.platform.entity.system.AppParameter;
import com.badaklng.platform.model.BaseForm;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class AppParameterForm extends BaseForm {

    public static final String LIST_URL = "/admin/parameter";
    public static final String FORM_URL  = "/admin/parameter/form";

    private String paramId;
    private String paramValue;
    private String paramDesc;

    public static AppParameterForm from(AppParameter param) {
        AppParameterForm f = new AppParameterForm();
        f.paramId    = param.getParamId();
        f.paramValue = param.getParamValue();
        f.paramDesc  = param.getParamDesc();
        return f;
    }

    public AppParameter toEntity() {
        AppParameter p = new AppParameter();
        p.setParamId(paramId != null ? paramId.toUpperCase().trim() : null);
        p.setParamValue(paramValue);
        p.setParamDesc(paramDesc);
        return p;
    }
}
