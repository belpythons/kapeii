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
@Table(name = "app_error")
public class AppError {

    /** Generated as yyyyMMddHHmmssSSS + 4-digit random suffix (length 21). */
    @Id
    @Column(name = "error_id", length = 25, updatable = false, nullable = false)
    private String errorId;

    @Column(name = "error_type", length = 100)
    private String errorType;

    @Column(name = "error_log", length = 4000)
    private String errorLog;

    @Column(name = "error_url", length = 500)
    private String errorUrl;

    @Column(name = "error_ip", length = 50)
    private String errorIp;

    @Column(name = "added_by", length = 50, updatable = false)
    private String addedBy;

    @Temporal(TemporalType.TIMESTAMP)
    @Column(name = "error_time", updatable = false, nullable = false)
    private Date errorTime;

    @Column(name = "is_solved", length = 1, nullable = false)
    private String isSolved = "N";

    @Column(name = "solved_by", length = 50)
    private String solvedBy;

    @Column(name = "solved_note", length = 1000)
    private String solvedNote;

    @Temporal(TemporalType.TIMESTAMP)
    @Column(name = "solved_time")
    private Date solvedTime;

    @PrePersist
    private void prePersist() {
        if (errorTime == null) {
            errorTime = new Date();
        }
        if (errorId == null) {
            String stamp = new SimpleDateFormat("yyyyMMddHHmmssSSS").format(errorTime);
            int rand = new Random().nextInt(10000);
            errorId = stamp + String.format("%04d", rand);
        }
        if (isSolved == null) {
            isSolved = "N";
        }
    }
}
