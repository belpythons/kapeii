package com.badaklng.platform.entity.system;

import com.badaklng.platform.audit.SimpleAuditEntity;
import lombok.Getter;
import lombok.Setter;

import javax.persistence.*;
import java.util.UUID;

@Getter
@Setter
@Entity
@Table(name = "app_log")
public class AppLog extends SimpleAuditEntity {

    @Id
    @Column(name = "log_id", length = 36, updatable = false, nullable = false)
    private String logId;

    @Column(name = "log_action", length = 50, nullable = false)
    private String logAction;

    @Column(name = "log_module", length = 100)
    private String logModule;

    @Column(name = "log_detail", length = 4000)
    private String logDetail;

    @Column(name = "log_ip", length = 50)
    private String logIp;

    @Column(name = "ref_id")
    private Long refId;

    @Column(name = "ref_type", length = 50)
    private String refType;

    @PrePersist
    private void generateId() {
        if (logId == null) {
            logId = UUID.randomUUID().toString();
        }
    }
}
