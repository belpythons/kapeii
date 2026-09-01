package com.badaklng.platform.service.system;

import com.badaklng.platform.entity.system.AppParameter;
import com.badaklng.platform.repository.system.AppParameterRepository;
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
public class AppParameterService {

    private final AppParameterRepository repository;

    private volatile Map<String, String> cache = Collections.emptyMap();

    @EventListener(ContextRefreshedEvent.class)
    public void init() {
        reload();
    }

    private synchronized void reload() {
        cache = repository.findAll().stream()
                .collect(Collectors.toMap(
                        AppParameter::getParamId,
                        p -> p.getParamValue() != null ? p.getParamValue() : ""));
    }

    public String getValue(String paramId, String defaultValue) {
        String val = cache.get(paramId);
        return val != null ? val : defaultValue;
    }

    public Map<String, String> getAllAsMap() {
        return Collections.unmodifiableMap(cache);
    }

    public List<AppParameter> findAll() {
        return repository.findAll();
    }

    public AppParameter findById(String id) {
        return repository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Parameter not found: " + id));
    }

    @Transactional
    public AppParameter save(AppParameter param) {
        AppParameter saved = repository.save(param);
        reload();
        return saved;
    }
}
