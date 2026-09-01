package com.badaklng.platform.repository.system;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.badaklng.platform.entity.system.AppRole;

import java.util.List;
import java.util.Optional;

@Repository
public interface AppRoleRepository extends JpaRepository<AppRole, Long> {

    List<AppRole> findByActiveFlag(String activeFlag);

    @Query("SELECT DISTINCT r FROM AppRole r LEFT JOIN FETCH r.rolePages rp LEFT JOIN FETCH rp.page LEFT JOIN FETCH r.roleMenus rm LEFT JOIN FETCH rm.menu WHERE r.roleId = :id")
    Optional<AppRole> findByIdWithAssociations(@Param("id") Long id);

    boolean existsByRoleName(String roleName);
}
