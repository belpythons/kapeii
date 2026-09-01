package com.badaklng.platform.service.system;

import com.badaklng.platform.entity.system.AppMenu;
import com.badaklng.platform.entity.system.AppPage;
import com.badaklng.platform.entity.system.AppRole;
import com.badaklng.platform.entity.system.AppRoleMenu;
import com.badaklng.platform.entity.system.AppRoleMenuId;
import com.badaklng.platform.entity.system.AppRolePage;
import com.badaklng.platform.repository.system.AppMenuRepository;
import com.badaklng.platform.repository.system.AppPageRepository;
import com.badaklng.platform.repository.system.AppRoleMenuRepository;
import com.badaklng.platform.repository.system.AppRolePageRepository;
import com.badaklng.platform.repository.system.AppRoleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AppRoleService {

    private final AppRoleRepository roleRepository;
    private final AppPageRepository pageRepository;
    private final AppMenuRepository menuRepository;
    private final AppRolePageRepository rolePageRepository;
    private final AppRoleMenuRepository roleMenuRepository;

    public List<AppRole> findAll() {
        return roleRepository.findAll();
    }

    public AppRole findById(Long id) {
        return roleRepository.findByIdWithAssociations(id)
                .orElseThrow(() -> new IllegalArgumentException("Role not found: " + id));
    }

    /**
     * @param pageActions page id → set of granted action codes; empty/null sets
     *                    are treated as "no grants" for that page
     */
    @Transactional
    public AppRole save(AppRole role, Map<Long, Set<String>> pageActions, Set<Long> menuIds) {
        AppRole saved = roleRepository.save(role);
        Long savedId = saved.getRoleId();

        // Delete existing associations — clears L1 cache, preventing stale merge from skipping INSERTs
        if (pageActions != null) rolePageRepository.deleteByRoleId(savedId);
        if (menuIds != null) roleMenuRepository.deleteByRoleId(savedId);

        AppRole roleRef = roleRepository.findById(savedId)
                .orElseThrow(() -> new IllegalArgumentException("Role not found: " + savedId));

        if (pageActions != null) {
            for (Map.Entry<Long, Set<String>> e : pageActions.entrySet()) {
                Set<String> codes = e.getValue();
                if (codes == null || codes.isEmpty()) continue;
                AppPage page = pageRepository.findById(e.getKey())
                        .orElseThrow(() -> new IllegalArgumentException("Page not found: " + e.getKey()));
                AppRolePage rp = new AppRolePage();
                rp.setRole(roleRef);
                rp.setPage(page);
                rp.setActionCodes(codes);
                rolePageRepository.save(rp);
            }
        }
        if (menuIds != null) {
            for (Long menuId : menuIds) {
                AppMenu menu = menuRepository.findById(menuId)
                        .orElseThrow(() -> new IllegalArgumentException("Menu not found: " + menuId));
                AppRoleMenu rm = new AppRoleMenu();
                rm.setRole(roleRef);
                rm.setMenu(menu);
                roleMenuRepository.save(rm);
            }
        }
        return roleRef;
    }

    @Transactional
    public void addMenu(Long roleId, Long menuId) {
        AppRole role = roleRepository.findById(roleId)
                .orElseThrow(() -> new IllegalArgumentException("Role not found: " + roleId));
        AppMenu menu = menuRepository.findById(menuId)
                .orElseThrow(() -> new IllegalArgumentException("Menu not found: " + menuId));
        AppRoleMenu rm = new AppRoleMenu();
        rm.setRole(role);
        rm.setMenu(menu);
        roleMenuRepository.save(rm);
    }

    @Transactional
    public void removeMenu(Long roleId, Long menuId) {
        roleMenuRepository.deleteById(new AppRoleMenuId(roleId, menuId));
    }

    @Transactional
    public void delete(Long id) {
        AppRole role = findById(id);
        role.setActiveFlag("N");
        roleRepository.save(role);
    }
}
