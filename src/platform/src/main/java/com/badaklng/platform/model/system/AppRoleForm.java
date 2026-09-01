package com.badaklng.platform.model.system;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import com.badaklng.platform.entity.system.AppRole;
import com.badaklng.platform.model.BaseForm;

@Getter
@Setter
@NoArgsConstructor
public class AppRoleForm extends BaseForm {

    public static final String LIST_URL = "/admin/role";
    public static final String FORM_URL = "/admin/role/form";

    private Long roleId;
    private String roleName;
    private String roleDesc;
    private String activeFlag = "Y";
    private Set<Long> menuIds = new HashSet<>();

    /** Page id → set of granted action codes (e.g. READ, CREATE, UPDATE, ...). */
    private Map<Long, Set<String>> pageActions = new HashMap<>();

    /** True if this role grants any action on the given page. */
    public boolean hasPage(Long pageId) {
        Set<String> set = pageActions.get(pageId);
        return set != null && !set.isEmpty();
    }

    public boolean hasAction(Long pageId, String code) {
        Set<String> set = pageActions.get(pageId);
        return set != null && set.contains(code);
    }

    public static AppRoleForm from(AppRole role) {
        AppRoleForm f = new AppRoleForm();
        f.roleId = role.getRoleId();
        f.roleName = role.getRoleName();
        f.roleDesc = role.getRoleDesc();
        f.activeFlag = role.getActiveFlag();
        f.menuIds = role.getRoleMenus().stream()
                .map(rm -> rm.getMenu().getMenuId())
                .collect(Collectors.toSet());
        f.pageActions = role.getRolePages().stream()
                .collect(Collectors.toMap(
                        rp -> rp.getPage().getPageId(),
                        rp -> new HashSet<>(rp.getActionCodes())));
        return f;
    }

    public AppRole toEntity() {
        AppRole r = new AppRole();
        r.setRoleId(roleId);
        r.setRoleName(roleName);
        r.setRoleDesc(roleDesc);
        r.setActiveFlag(activeFlag);
        return r;
    }
}
