package com.badaklng.platform.service.system;

import com.badaklng.platform.entity.system.AppJob;
import com.badaklng.platform.repository.system.AppJobRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AppJobService {

    private final AppJobRepository jobRepository;

    public List<AppJob> findAll() {
        return jobRepository.findAll();
    }

    public List<AppJob> findBySchedule(String schedule) {
        return jobRepository.findByJobSchedule(schedule);
    }

    public AppJob findById(Long id) {
        return jobRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Job not found: " + id));
    }

    @Transactional
    public AppJob save(AppJob job) {
        return jobRepository.save(job);
    }

    @Transactional
    public void delete(Long id) {
        jobRepository.deleteById(id);
    }
}
