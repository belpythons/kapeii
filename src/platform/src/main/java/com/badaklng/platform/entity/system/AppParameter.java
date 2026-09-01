package com.badaklng.platform.entity.system;

import com.badaklng.platform.security.SecurityUtils;
import lombok.Getter;
import lombok.Setter;

import javax.persistence.*;
import java.util.Date;

@Getter
@Setter
@Entity
@Table(name = "app_parameter")
public class AppParameter {

    @Id
    @Column(name = "param_id", length = 50, updatable = false)
    private String paramId;

    @Column(name = "param_value", length = 500)
    private String paramValue;

    @Column(name = "param_desc", length = 200)
    private String paramDesc;

    @Column(name = "updated_by", length = 50)
    private String updatedBy;

    @Temporal(TemporalType.TIMESTAMP)
    @Column(name = "updated_date")
    private Date updatedDate;

    @PrePersist
    @PreUpdate
    private void audit() {
        updatedBy = SecurityUtils.getCurrentUsername();
        updatedDate = new Date();
    }
}
