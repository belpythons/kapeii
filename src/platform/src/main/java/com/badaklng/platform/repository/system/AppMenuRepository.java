package com.badaklng.platform.repository.system;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import org.springframework.data.repository.query.Param;

import com.badaklng.platform.entity.system.AppMenu;

import java.util.List;

@Repository
public interface AppMenuRepository extends JpaRepository<AppMenu, Long> {

    @Query("SELECT m FROM AppMenu m WHERE m.parent IS NULL AND m.activeFlag = 'Y' ORDER BY m.menuOrder")
    List<AppMenu> findTopLevelMenus();

    List<AppMenu> findByParentIsNullOrderByMenuOrder();

    @Query("SELECT DISTINCT m FROM AppMenu m " +
           "JOIN AppRoleMenu rm ON m.menuId = rm.menu.menuId " +
           "JOIN AppUserRole ur ON rm.role.roleId = ur.role.roleId " +
           "JOIN AppUser u ON ur.user.userId = u.userId " +
           "WHERE m.activeFlag = 'Y' AND rm.role.activeFlag = 'Y' AND u.username = :username")
    List<AppMenu> findAuthorizedMenusByUsername(@Param("username") String username);
}
