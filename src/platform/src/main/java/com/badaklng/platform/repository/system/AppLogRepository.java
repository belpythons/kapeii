package com.badaklng.platform.repository.system;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import com.badaklng.platform.entity.system.AppLog;

@Repository
public interface AppLogRepository extends JpaRepository<AppLog, String>, JpaSpecificationExecutor<AppLog> {

    Page<AppLog> findByLogModule(String logModule, Pageable pageable);

    Page<AppLog> findByAddedBy(String addedBy, Pageable pageable);
}
