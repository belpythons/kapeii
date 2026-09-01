package com.badaklng.platform.audit;

import lombok.Getter;
import lombok.Setter;

import javax.persistence.Column;
import javax.persistence.EntityListeners;
import javax.persistence.MappedSuperclass;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;
import java.io.Serializable;
import java.util.Date;

/**
 * Base class for entities that require full audit (created + updated).
 * Used by: app_user, app_page, app_role, app_menu
 */
@Getter
@Setter
@MappedSuperclass
@EntityListeners(AuditEntityListener.class)
public abstract class SimpleAuditEntity implements Serializable {

    @Column(name = "added_by", length = 50, updatable = false)
    private String addedBy;

    @Temporal(TemporalType.TIMESTAMP)
    @Column(name = "added_date", updatable = false)
    private Date addedDate;
}
