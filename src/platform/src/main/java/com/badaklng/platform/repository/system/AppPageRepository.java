package com.badaklng.platform.repository.system;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.badaklng.platform.entity.system.AppPage;

import java.util.List;

@Repository
public interface AppPageRepository extends JpaRepository<AppPage, Long> {

    List<AppPage> findByActiveFlag(String activeFlag);

    boolean existsByPageUrl(String pageUrl);
}
