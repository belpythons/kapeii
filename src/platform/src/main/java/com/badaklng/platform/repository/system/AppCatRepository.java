package com.badaklng.platform.repository.system;

import com.badaklng.platform.entity.system.AppCat;
import com.badaklng.platform.entity.system.AppCatId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AppCatRepository extends JpaRepository<AppCat, AppCatId> {

    @Query("SELECT c FROM AppCat c ORDER BY c.catType ASC, c.orderBy ASC, c.catValue ASC")
    List<AppCat> findAllOrdered();

    @Query("SELECT c FROM AppCat c WHERE c.catType = :catType AND c.isActive = 'Y' ORDER BY c.orderBy ASC, c.catValue ASC")
    List<AppCat> findActiveByType(String catType);
}
