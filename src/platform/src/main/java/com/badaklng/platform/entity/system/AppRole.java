package com.badaklng.platform.entity.system;

import com.badaklng.platform.audit.FullAuditEntity;
import lombok.Getter;
import lombok.Setter;

import javax.persistence.*;
import java.util.HashSet;
import java.util.Set;

@Getter
@Setter
@Entity
@Table(name = "app_role")
public class AppRole extends FullAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "app_role_seq")
    @SequenceGenerator(name = "app_role_seq", sequenceName = "SEQ_APP_ROLE", allocationSize = 1)
    @Column(name = "role_id")
    private Long roleId;

    @Column(name = "role_name", length = 50, nullable = false, unique = true)
    private String roleName;

    @Column(name = "role_desc", length = 200)
    private String roleDesc;

    @Column(name = "active_flag", length = 1, nullable = false)
    private String activeFlag = "Y";

    @OneToMany(mappedBy = "role", fetch = FetchType.EAGER)
    private Set<AppRolePage> rolePages = new HashSet<>();

    @OneToMany(mappedBy = "role", fetch = FetchType.EAGER)
    private Set<AppRoleMenu> roleMenus = new HashSet<>();

    /** Distinct page count — rolePages now holds one row per (page, action). */
    @Transient
    public long getDistinctPageCount() {
        return rolePages.stream()
                .map(rp -> rp.getPage() != null ? rp.getPage().getPageId() : null)
                .distinct()
                .count();
    }
}
