package com.badaklng.platform.repository.system;

import com.badaklng.platform.entity.system.AppRolePage;
import com.badaklng.platform.entity.system.AppRolePageId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface AppRolePageRepository extends JpaRepository<AppRolePage, AppRolePageId> {

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM AppRolePage rp WHERE rp.role.roleId = :roleId")
    void deleteByRoleId(@Param("roleId") Long roleId);
}
