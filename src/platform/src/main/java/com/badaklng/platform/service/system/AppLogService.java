package com.badaklng.platform.service.system;

import com.badaklng.platform.entity.system.AppLog;
import com.badaklng.platform.model.system.AppLogForm;
import com.badaklng.platform.repository.system.AppLogRepository;
import com.badaklng.platform.util.CommonUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import javax.persistence.criteria.Predicate;
import javax.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AppLogService {

    private final AppLogRepository logRepository;

    public long countTotal() {
        return logRepository.count();
    }

    public Page<AppLog> findFiltered(AppLogForm filter, Pageable pageable) {
        return logRepository.findAll(buildSpec(filter), pageable);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void log(String action, String module, String detail, Long refId, String refType,
            HttpServletRequest request) {
        AppLog log = new AppLog();
        log.setLogAction(action);
        log.setLogModule(module);
        log.setLogDetail(detail);
        log.setRefId(refId);
        log.setRefType(refType);
        log.setLogIp(CommonUtils.getClientIp(request));
        logRepository.save(log);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void log(String action, String module, String detail) {
        log(action, module, detail, null, null, null);
    }

    private Specification<AppLog> buildSpec(AppLogForm filter) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (CommonUtils.hasText(filter.getLogAction())) {
                predicates.add(cb.like(cb.lower(root.get("logAction")),
                        "%" + filter.getLogAction().toLowerCase() + "%"));
            }
            if (CommonUtils.hasText(filter.getLogModule())) {
                predicates.add(cb.like(cb.lower(root.get("logModule")),
                        "%" + filter.getLogModule().toLowerCase() + "%"));
            }
            if (CommonUtils.hasText(filter.getLogDetail())) {
                predicates.add(cb.like(cb.lower(root.get("logDetail")),
                        "%" + filter.getLogDetail().toLowerCase() + "%"));
            }
            if (CommonUtils.hasText(filter.getLogIp())) {
                predicates.add(cb.like(cb.lower(root.get("logIp")),
                        "%" + filter.getLogIp().toLowerCase() + "%"));
            }
            if (CommonUtils.hasText(filter.getAddedBy())) {
                predicates.add(cb.like(cb.lower(root.get("addedBy")),
                        "%" + filter.getAddedBy().toLowerCase() + "%"));
            }
            Date from = CommonUtils.parseDate(filter.getAddedDateFrom());
            if (from != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("addedDate"), from));
            }
            Date to = CommonUtils.endOfDay(CommonUtils.parseDate(filter.getAddedDateTo()));
            if (to != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("addedDate"), to));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
