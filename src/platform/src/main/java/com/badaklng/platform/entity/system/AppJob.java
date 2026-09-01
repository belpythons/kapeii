package com.badaklng.platform.entity.system;

import com.badaklng.platform.audit.FullAuditEntity;
import lombok.Getter;
import lombok.Setter;

import javax.persistence.*;

@Getter
@Setter
@Entity
@Table(name = "app_job")
public class AppJob extends FullAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "app_job_seq")
    @SequenceGenerator(name = "app_job_seq", sequenceName = "SEQ_APP_JOB", allocationSize = 1)
    @Column(name = "job_id")
    private Long jobId;

    @Column(name = "job_desc", length = 128, nullable = false)
    private String jobDesc;

    @Column(name = "job_syntax", length = 128, nullable = false)
    private String jobSyntax;

    /** One of MIN / HOUR / DAILY / WEEKLY / MONTHLY / YEARLY (cat_type = 'JOB_SCHEDULE'). */
    @Column(name = "job_schedule", length = 8, nullable = false)
    private String jobSchedule;
}
