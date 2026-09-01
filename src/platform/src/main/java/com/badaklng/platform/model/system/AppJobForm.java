package com.badaklng.platform.model.system;

import com.badaklng.platform.entity.system.AppJob;
import com.badaklng.platform.model.BaseForm;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class AppJobForm extends BaseForm {

    public static final String LIST_URL = "/admin/job";
    public static final String FORM_URL = "/admin/job/form";

    private Long jobId;
    private String jobDesc;
    private String jobSyntax;
    private String jobSchedule;

    public static AppJobForm from(AppJob job) {
        AppJobForm f = new AppJobForm();
        f.jobId       = job.getJobId();
        f.jobDesc     = job.getJobDesc();
        f.jobSyntax   = job.getJobSyntax();
        f.jobSchedule = job.getJobSchedule();
        return f;
    }

    public AppJob toEntity() {
        AppJob j = new AppJob();
        j.setJobId(jobId);
        j.setJobDesc(jobDesc);
        j.setJobSyntax(jobSyntax);
        j.setJobSchedule(jobSchedule);
        return j;
    }
}
