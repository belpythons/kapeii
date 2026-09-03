package com.badaklng.kpi.service;

import com.badaklng.kpi.config.KpiProps;
import com.badaklng.kpi.model.KpiDoc;
import com.badaklng.kpi.repository.KpiDao;
import org.springframework.stereotype.Service;

import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Port of the 30-second in-process docs cache in serve.py (_kpi_docs_cache).
 * Per-year map, guarded by a monitor lock around read+recompute so two
 * concurrent misses cannot both hit Oracle. DB errors still yield HTTP-200
 * data ({@code degraded:true}) via the controller.
 */
@Service
public class KpiDocCacheService {

    private static final DateTimeFormatter GEN_AT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssZ");

    private static final class Entry {
        final Map<String, Object> data;
        final long ts;

        Entry(Map<String, Object> data, long ts) {
            this.data = data;
            this.ts = ts;
        }
    }

    private final KpiDao dao;
    private final KpiProps props;
    private final Map<Integer, Entry> cache = new ConcurrentHashMap<>();

    public KpiDocCacheService(KpiDao dao, KpiProps props) {
        this.dao = dao;
        this.props = props;
    }

    /**
     * Current docs payload for a year. On DB error list_docs degrades to []
     * inside the DAO, so this returns a full HTTP-200-shaped body with
     * degraded:true and never throws.
     */
    public Map<String, Object> getDocs(int year) {
        long ttlMillis = props.getDocsCacheTtlSec() * 1000L;
        long now = System.currentTimeMillis();
        Entry e = cache.get(year);
        if (e != null && now - e.ts < ttlMillis) {
            return e.data;
        }
        synchronized (this) {
            e = cache.get(year);
            if (e != null && now - e.ts < ttlMillis) {
                return e.data;
            }
            Map<String, Object> data = build(year);
            cache.put(year, new Entry(data, System.currentTimeMillis()));
            return data;
        }
    }

    /** Invalidate (after an upload/delete) so the next GET reflects the change. */
    public void invalidate(int year) {
        cache.remove(year);
    }

    private Map<String, Object> build(int year) {
        Map<String, Object> data = new LinkedHashMap<>();
        try {
            List<KpiDoc> docs = dao.listDocs(year);
            List<Map<String, Object>> items = new ArrayList<>();
            for (KpiDoc d : docs) {
                items.add(d.toListMap());
            }
            data.put("year", year);
            data.put("periods", props.periodList());
            data.put("items", items);
            data.put("generated_at", OffsetDateTime.now().format(GEN_AT));
        } catch (Exception ex) {
            data.put("year", year);
            data.put("items", new ArrayList<>());
            data.put("degraded", Boolean.TRUE);
        }
        return data;
    }
}