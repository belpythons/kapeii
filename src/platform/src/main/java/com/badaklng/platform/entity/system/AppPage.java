package com.badaklng.platform.entity.system;

import com.badaklng.platform.audit.FullAuditEntity;
import lombok.Getter;
import lombok.Setter;

import javax.persistence.*;

@Getter
@Setter
@Entity
@Table(name = "app_page")
public class AppPage extends FullAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "app_page_seq")
    @SequenceGenerator(name = "app_page_seq", sequenceName = "SEQ_APP_PAGE", allocationSize = 1)
    @Column(name = "page_id")
    private Long pageId;

    @Column(name = "page_name", length = 100, nullable = false)
    private String pageName;

    @Column(name = "page_url", length = 200, nullable = false)
    private String pageUrl;

    @Column(name = "page_desc", length = 300)
    private String pageDesc;

    @Column(name = "active_flag", length = 1, nullable = false)
    private String activeFlag = "Y";
}
