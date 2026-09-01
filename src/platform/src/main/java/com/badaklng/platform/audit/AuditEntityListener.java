package com.badaklng.platform.audit;

import com.badaklng.platform.security.SecurityUtils;

import javax.persistence.PrePersist;
import javax.persistence.PreUpdate;
import java.util.Date;

/**
 * JPA EntityListener that auto-populates audit fields before persist/update.
 * Register on entities via: @EntityListeners(AuditEntityListener.class)
 */
public class AuditEntityListener {

    @PrePersist
    public void prePersist(Object entity) {
        String currentUser = SecurityUtils.getCurrentUsername();
        Date now = new Date();

        if (entity instanceof FullAuditEntity) {
            FullAuditEntity auditable = (FullAuditEntity) entity;
            if (auditable.getCreatedBy() == null) {
                auditable.setCreatedBy(currentUser);
            }
            if (auditable.getCreatedDate() == null) {
                auditable.setCreatedDate(now);
            }
        }

        // On first persist, also set updated fields for full-audit entities
        if (entity instanceof SimpleAuditEntity) {
            SimpleAuditEntity auditable = (SimpleAuditEntity) entity;
            if (auditable.getAddedBy() == null) {
                auditable.setAddedBy(currentUser);
            }
            if (auditable.getAddedDate() == null) {
                auditable.setAddedDate(now);
            }
        }
    }

    @PreUpdate
    public void preUpdate(Object entity) {
        if (entity instanceof FullAuditEntity) {
            FullAuditEntity auditable = (FullAuditEntity) entity;
            auditable.setUpdatedBy(SecurityUtils.getCurrentUsername());
            auditable.setUpdatedDate(new Date());
        }
    }
}
