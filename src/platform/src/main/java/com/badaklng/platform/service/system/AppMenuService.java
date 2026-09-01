package com.badaklng.platform.service.system;

import com.badaklng.platform.dto.MenuDto;
import com.badaklng.platform.dto.MenuRow;
import com.badaklng.platform.entity.system.AppMenu;
import com.badaklng.platform.repository.system.AppMenuRepository;
import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AppMenuService {

    private final AppMenuRepository menuRepository;

    public List<AppMenu> findAll() {
        return menuRepository.findAll();
    }

    public List<AppMenu> findTopLevel() {
        return menuRepository.findTopLevelMenus();
    }

    public AppMenu findById(Long id) {
        return menuRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Menu not found: " + id));
    }

    @Transactional
    public AppMenu save(AppMenu menu) {
        return menuRepository.save(menu);
    }

    @Transactional
    public void delete(Long id) {
        AppMenu menu = findById(id);
        menu.setActiveFlag("N");
        menuRepository.save(menu);
    }

    /** Returns all menus in hierarchical order (parent then children) with depth info. */
    public List<MenuRow> findAllInHierarchy() {
        List<AppMenu> all = menuRepository.findAll();
        Map<Long, List<AppMenu>> childrenByParent = new HashMap<>();
        List<AppMenu> roots = new ArrayList<>();
        for (AppMenu m : all) {
            if (m.getParent() == null) {
                roots.add(m);
            } else {
                childrenByParent.computeIfAbsent(m.getParent().getMenuId(), k -> new ArrayList<>()).add(m);
            }
        }
        Comparator<AppMenu> byOrder = Comparator.comparingInt(
                m -> m.getMenuOrder() != null ? m.getMenuOrder() : 0);
        roots.sort(byOrder);
        childrenByParent.values().forEach(list -> list.sort(byOrder));

        List<MenuRow> out = new ArrayList<>();
        for (AppMenu root : roots) {
            appendRecursive(root, 0, childrenByParent, out);
        }
        return out;
    }

    private void appendRecursive(AppMenu node, int depth,
                                 Map<Long, List<AppMenu>> childrenByParent,
                                 List<MenuRow> out) {
        out.add(new MenuRow(node, depth));
        List<AppMenu> kids = childrenByParent.get(node.getMenuId());
        if (kids != null) {
            for (AppMenu k : kids) {
                appendRecursive(k, depth + 1, childrenByParent, out);
            }
        }
    }

    /** Moves a menu up/down within its sibling group by swapping menuOrder with the adjacent sibling. */
    @Transactional
    public boolean move(Long id, String direction) {
        AppMenu target = findById(id);
        Long parentId = target.getParent() != null ? target.getParent().getMenuId() : null;
        List<AppMenu> siblings = new ArrayList<>();
        for (AppMenu m : menuRepository.findAll()) {
            Long pid = m.getParent() != null ? m.getParent().getMenuId() : null;
            if ((pid == null && parentId == null) || (pid != null && pid.equals(parentId))) {
                siblings.add(m);
            }
        }
        siblings.sort(Comparator.comparingInt(m -> m.getMenuOrder() != null ? m.getMenuOrder() : 0));

        // Re-sequence to 1..N so swaps are well-defined even with null/duplicate orders
        for (int i = 0; i < siblings.size(); i++) {
            siblings.get(i).setMenuOrder(i + 1);
        }

        int idx = -1;
        for (int i = 0; i < siblings.size(); i++) {
            if (siblings.get(i).getMenuId().equals(id)) { idx = i; break; }
        }
        if (idx < 0) return false;

        int swapIdx;
        if ("up".equalsIgnoreCase(direction))   swapIdx = idx - 1;
        else if ("down".equalsIgnoreCase(direction)) swapIdx = idx + 1;
        else return false;

        if (swapIdx < 0 || swapIdx >= siblings.size()) return false;

        AppMenu a = siblings.get(idx);
        AppMenu b = siblings.get(swapIdx);
        Integer tmp = a.getMenuOrder();
        a.setMenuOrder(b.getMenuOrder());
        b.setMenuOrder(tmp);

        menuRepository.saveAll(siblings);
        return true;
    }

    public List<MenuDto> getAuthorizedSidebarMenus(String username) {
        List<AppMenu> authorizedMenus = menuRepository.findAuthorizedMenusByUsername(username);

        HashMap<Long, MenuDto> dtoMap = new HashMap<>();
        authorizedMenus.forEach(menu -> {
            MenuDto dto = new MenuDto();
            dto.setMenuId(menu.getMenuId());
            dto.setMenuName(menu.getMenuName());
            dto.setMenuUrl(menu.getMenuUrl());
            dto.setMenuIcon(menu.getMenuIcon());
            dto.setMenuOrder(menu.getMenuOrder());
            dtoMap.put(menu.getMenuId(), dto);
        });

        List<MenuDto> topLevelMenus = new ArrayList<>();

        for (AppMenu menu : authorizedMenus) {
            MenuDto dto = dtoMap.get(menu.getMenuId());
            if (menu.getParent() == null) {
                topLevelMenus.add(dto);
            } else {
                // Parent must be explicitly authorized — children of unauthorized parents are not shown
                MenuDto parentDto = dtoMap.get(menu.getParent().getMenuId());
                if (parentDto != null) {
                    parentDto.getChildren().add(dto);
                }
            }
        }

        Comparator<MenuDto> byOrder = Comparator.comparingInt(
                m -> m.getMenuOrder() != null ? m.getMenuOrder() : 0);

        dtoMap.values().forEach(dto -> dto.getChildren().sort(byOrder));
        topLevelMenus.sort(byOrder);

        return topLevelMenus;
    }
}
