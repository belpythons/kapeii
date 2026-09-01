package com.badaklng.platform.repository.system;

import com.badaklng.platform.entity.system.AppError;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

@Repository
public interface AppErrorRepository
        extends JpaRepository<AppError, String>, JpaSpecificationExecutor<AppError> {
}
