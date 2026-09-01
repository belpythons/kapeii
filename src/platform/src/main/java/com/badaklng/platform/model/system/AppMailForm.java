package com.badaklng.platform.model.system;

import com.badaklng.platform.model.BaseForm;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public final class AppMailForm extends BaseForm {

    public static final String LIST_URL = "/admin/mail";

    private String mailId;
    private String mailTo;
    private String mailSubject;
    private String mailKey;
    private String status; // PENDING / SENT / FAILED
    private String createdFrom;
    private String createdTo;
}
