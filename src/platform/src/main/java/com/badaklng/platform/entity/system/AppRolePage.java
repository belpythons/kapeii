package com.badaklng.platform.entity.system;

import com.badaklng.platform.audit.SimpleAuditEntity;
import lombok.Getter;
import lombok.Setter;

import javax.persistence.*;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

@Getter
@Setter
@Entity
@Table(name = "app_role_page")
@IdClass(AppRolePageId.class)
public class AppRolePage extends SimpleAuditEntity {

    @Id
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "role_id")
    private AppRole role;

    @Id
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "page_id")
    private AppPage page;

    /** Comma-joined list of granted action codes (e.g. "READ,CREATE,UPDATE"). */
    @Column(name = "action_code", length = 500, nullable = false)
    private String actionCode = "";

    /** Parses {@link #actionCode} into a normalized set of codes. */
    @Transient
    public Set<String> getActionCodes() {
        if (actionCode == null || actionCode.isEmpty()) return Collections.emptySet();
        Set<String> out = new LinkedHashSet<>();
        for (String s : actionCode.split(",")) {
            String t = s.trim();
            if (!t.isEmpty()) out.add(t);
        }
        return out;
    }

    /** Sets {@link #actionCode} from a set of codes (joined with commas). */
    public void setActionCodes(Set<String> codes) {
        if (codes == null || codes.isEmpty()) {
            this.actionCode = "";
            return;
        }
        this.actionCode = String.join(",", new LinkedHashSet<>(codes));
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof AppRolePage)) return false;
        AppRolePage that = (AppRolePage) o;
        return Objects.equals(role != null ? role.getRoleId() : null,
                              that.role != null ? that.role.getRoleId() : null)
            && Objects.equals(page != null ? page.getPageId() : null,
                              that.page != null ? that.page.getPageId() : null);
    }

    @Override
    public int hashCode() {
        return Objects.hash(role != null ? role.getRoleId() : null,
                            page != null ? page.getPageId() : null);
    }
}
