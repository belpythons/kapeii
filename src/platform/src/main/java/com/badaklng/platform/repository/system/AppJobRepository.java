package com.badaklng.platform.repository.system;

import com.badaklng.platform.entity.system.AppJob;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AppJobRepository extends JpaRepository<AppJob, Long> {

    List<AppJob> findByJobSchedule(String jobSchedule);
}
