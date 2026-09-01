package com.badaklng.platform.entity.system;

import lombok.Getter;
import lombok.Setter;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.Id;
import javax.persistence.PrePersist;
import javax.persistence.Table;
import javax.persistence.Temporal;
import javax.persistence.TemporalType;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Random;

@Getter
@Setter
@Entity
@Table(name = "app_mail")
public class AppMail {

    /** Generated as yyyyMMddHHmmssSSS + 4-digit random suffix (length 21). */
    @Id
    @Column(name = "mail_id", length = 25, updatable = false, nullable = false)
    private String mailId;

    @Column(name = "mail_to", length = 2000)
    private String mailTo;

    @Column(name = "mail_cc", length = 2000)
    private String mailCc;

    @Column(name = "mail_bcc", length = 2000)
    private String mailBcc;

    @Column(name = "mail_subject", length = 500, nullable = false)
    private String mailSubject;

    @Column(name = "mail_body", length = 4000, nullable = false)
    private String mailBody;

    @Column(name = "mail_retry", nullable = false)
    private Integer mailRetry = 0;

    @Temporal(TemporalType.TIMESTAMP)
    @Column(name = "mail_sent")
    private Date mailSent;

    @Column(name = "mail_error", length = 4000)
    private String mailError;

    @Column(name = "mail_key", length = 100)
    private String mailKey;

    @Temporal(TemporalType.TIMESTAMP)
    @Column(name = "created_date", updatable = false, nullable = false)
    private Date createdDate;

    @PrePersist
    private void prePersist() {
        if (createdDate == null) {
            createdDate = new Date();
        }
        if (mailId == null) {
            String stamp = new SimpleDateFormat("yyyyMMddHHmmssSSS").format(createdDate);
            int rand = new Random().nextInt(10000);
            mailId = stamp + String.format("%04d", rand);
        }
        if (mailRetry == null) {
            mailRetry = 0;
        }
    }
}
