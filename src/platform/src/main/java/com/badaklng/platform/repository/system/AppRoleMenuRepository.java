package com.badaklng.platform.repository.system;

import com.badaklng.platform.entity.system.AppRoleMenu;
import com.badaklng.platform.entity.system.AppRoleMenuId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface AppRoleMenuRepository extends JpaRepository<AppRoleMenu, AppRoleMenuId> {

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM AppRoleMenu rm WHERE rm.role.roleId = :roleId")
    void deleteByRoleId(@Param("roleId") Long roleId);
}
