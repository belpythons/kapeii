package com.badaklng.platform.repository.system;

import com.badaklng.platform.entity.system.AppUser;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AppUserRepository extends JpaRepository<AppUser, String> {

    Optional<AppUser> findByUsername(String username);

    List<AppUser> findByActiveFlag(String activeFlag);

    @Query("SELECT u FROM AppUser u LEFT JOIN FETCH u.userRoles ur LEFT JOIN FETCH ur.role WHERE u.userId = :id")
    Optional<AppUser> findByIdWithRoles(@Param("id") String id);

    boolean existsByUsername(String username);

    /** Page name when the user has any granted action — used by PageAccessGuard.require(url). */
    @Query("SELECT DISTINCT p.pageName FROM AppUser u JOIN u.userRoles ur JOIN ur.role r JOIN r.rolePages rp JOIN rp.page p " +
            "WHERE u.username = :username AND u.activeFlag = 'Y' " +
            "AND r.activeFlag = 'Y' AND p.pageUrl = :pageUrl AND p.activeFlag = 'Y' " +
            "AND rp.actionCode IS NOT NULL AND LENGTH(rp.actionCode) > 0")
    List<String> findPageName(@Param("username") String username, @Param("pageUrl") String pageUrl);

    /**
     * Page name only when the user has the given action on that page.
     * action_code is comma-joined ("READ,CREATE,UPDATE"); we match the code as
     * a substring with comma delimiters on both sides so e.g. "READ" doesn't
     * match "READONLY". The :wrapped parameter must be ",<code>,".
     */
    @Query("SELECT DISTINCT p.pageName FROM AppUser u JOIN u.userRoles ur JOIN ur.role r JOIN r.rolePages rp JOIN rp.page p " +
            "WHERE u.username = :username AND u.activeFlag = 'Y' " +
            "AND r.activeFlag = 'Y' AND p.pageUrl = :pageUrl AND p.activeFlag = 'Y' " +
            "AND CONCAT(',', rp.actionCode, ',') LIKE :wrapped")
    List<String> findPageNameByAction(@Param("username") String username,
                                      @Param("pageUrl") String pageUrl,
                                      @Param("wrapped") String wrapped);

    /** All (pageUrl, actionCode-csv) pairs granted to the user — keyed for templates. */
    @Query("SELECT DISTINCT p.pageUrl, rp.actionCode FROM AppUser u JOIN u.userRoles ur JOIN ur.role r JOIN r.rolePages rp JOIN rp.page p " +
            "WHERE u.username = :username AND u.activeFlag = 'Y' " +
            "AND r.activeFlag = 'Y' AND p.activeFlag = 'Y'")
    List<Object[]> findUserPageActions(@Param("username") String username);
}
