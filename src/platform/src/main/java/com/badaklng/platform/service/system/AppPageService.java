package com.badaklng.platform.service.system;

import com.badaklng.platform.entity.system.AppPage;
import com.badaklng.platform.repository.system.AppPageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AppPageService {

    private final AppPageRepository pageRepository;

    public List<AppPage> findAll() {
        return pageRepository.findAll();
    }

    public AppPage findById(Long id) {
        return pageRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Page not found: " + id));
    }

    @Transactional
    public AppPage save(AppPage page) {
        return pageRepository.save(page);
    }

    @Transactional
    public void delete(Long id) {
        AppPage page = findById(id);
        page.setActiveFlag("N");
        pageRepository.save(page);
    }
}
