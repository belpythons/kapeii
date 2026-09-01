package com.badaklng.platform.repository.system;

import com.badaklng.platform.entity.system.AppFile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AppFileRepository extends JpaRepository<AppFile, String>, JpaSpecificationExecutor<AppFile> {

    List<AppFile> findByRefId(String refId);
}
