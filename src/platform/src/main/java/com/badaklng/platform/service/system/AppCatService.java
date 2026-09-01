package com.badaklng.platform.service.system;

import com.badaklng.platform.entity.system.AppCat;
import com.badaklng.platform.entity.system.AppCatId;
import com.badaklng.platform.repository.system.AppCatRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.ContextRefreshedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AppCatService {

    private final AppCatRepository repository;

    /** Active entries only, grouped by catType. Refreshed on every save/delete. */
    private volatile Map<String, List<AppCat>> cache = Collections.emptyMap();

    @EventListener(ContextRefreshedEvent.class)
    public void init() {
        reload();
    }

    private synchronized void reload() {
        cache = repository.findAllOrdered().stream()
                .filter(c -> "Y".equals(c.getIsActive()))
                .collect(Collectors.groupingBy(AppCat::getCatType));
    }

    /**
     * Returns active entries for one type, ordered by order_by. Used in templates.
     */
    public List<AppCat> findByType(String catType) {
        return cache.getOrDefault(catType, Collections.emptyList());
    }

    /**
     * Returns all active entries grouped by type. Exposed to templates as
     * ${catMap}.
     */
    public Map<String, List<AppCat>> getAllGroupedByType() {
        return Collections.unmodifiableMap(cache);
    }

    /** Returns all entries including inactive, for the admin list screen. */
    public List<AppCat> findAll() {
        return repository.findAllOrdered();
    }

    public AppCat findById(String catType, String catValue) {
        return repository.findById(new AppCatId(catType, catValue))
                .orElseThrow(() -> new IllegalArgumentException(
                        "Catalog entry not found: " + catType + "/" + catValue));
    }

    @Transactional
    public AppCat save(AppCat cat) {
        AppCat saved = repository.save(cat);
        reload();
        return saved;
    }

    @Transactional
    public void delete(String catType, String catValue) {
        repository.deleteById(new AppCatId(catType, catValue));
        reload();
    }
}
