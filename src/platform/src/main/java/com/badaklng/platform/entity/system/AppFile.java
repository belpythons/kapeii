package com.badaklng.platform.entity.system;

import lombok.Getter;
import lombok.Setter;

import javax.persistence.*;
import java.util.UUID;

@Getter
@Setter
@Entity
@Table(name = "app_file")
public class AppFile {

    @Id
    @Column(name = "file_id", length = 36, updatable = false, nullable = false)
    private String fileId;

    @Column(name = "ref_id", length = 100)
    private String refId;

    @Column(name = "file_name", length = 255, nullable = false)
    private String fileName;

    @Column(name = "file_type", length = 100, nullable = false)
    private String fileType;

    @Lob
    @Column(name = "file_data", nullable = false)
    private byte[] fileData;

    @Column(name = "file_size", nullable = false)
    private Double fileSize;

    @PrePersist
    private void generateId() {
        if (fileId == null) {
            fileId = UUID.randomUUID().toString();
        }
    }
}
