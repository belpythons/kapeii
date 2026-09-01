package com.badaklng.platform.repository.system;

import com.badaklng.platform.entity.system.AppParameter;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface AppParameterRepository extends JpaRepository<AppParameter, String> {
}
