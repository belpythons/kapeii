package com.badaklng.platform.entity.system;

import com.badaklng.platform.audit.FullAuditEntity;
import lombok.Getter;
import lombok.Setter;

import javax.persistence.*;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@Entity
@Table(name = "app_menu")
public class AppMenu extends FullAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "app_menu_seq")
    @SequenceGenerator(name = "app_menu_seq", sequenceName = "SEQ_APP_MENU", allocationSize = 1)
    @Column(name = "menu_id")
    private Long menuId;

    @Column(name = "menu_name", length = 100, nullable = false)
    private String menuName;

    /** Optional link target — null for group/section menus. */
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "page_id")
    private AppPage page;

    @Column(name = "menu_icon", length = 50)
    private String menuIcon;

    @Column(name = "menu_order")
    private Integer menuOrder;

    @Column(name = "active_flag", length = 1, nullable = false)
    private String activeFlag = "Y";

    /** Self-referencing: null = top-level menu */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_menu_id")
    private AppMenu parent;

    @OneToMany(mappedBy = "parent", fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    @OrderBy("menuOrder ASC")
    private List<AppMenu> children = new ArrayList<>();

    /** Derived from the linked AppPage so URL changes there propagate automatically. */
    @Transient
    public String getMenuUrl() {
        return page != null ? page.getPageUrl() : null;
    }
}
