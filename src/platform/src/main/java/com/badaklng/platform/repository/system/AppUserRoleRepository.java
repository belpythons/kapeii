package com.badaklng.platform.repository.system;

import com.badaklng.platform.entity.system.AppUserRole;
import com.badaklng.platform.entity.system.AppUserRoleId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface AppUserRoleRepository extends JpaRepository<AppUserRole, AppUserRoleId> {

    @Modifying
    @Query("DELETE FROM AppUserRole ur WHERE ur.user.userId = :userId")
    void deleteByUserId(@Param("userId") String userId);
}
