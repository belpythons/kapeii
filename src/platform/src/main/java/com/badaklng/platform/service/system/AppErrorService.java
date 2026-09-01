package com.badaklng.platform.service.system;

import com.badaklng.platform.entity.system.AppError;
import com.badaklng.platform.model.system.AppErrorForm;
import com.badaklng.platform.repository.system.AppErrorRepository;
import com.badaklng.platform.security.SecurityUtils;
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
import java.util.NoSuchElementException;

@Service
@RequiredArgsConstructor
public class AppErrorService {

    private final AppErrorRepository errorRepository;

    public long countTotal() {
        return errorRepository.count();
    }

    public Page<AppError> findFiltered(AppErrorForm filter, Pageable pageable) {
        return errorRepository.findAll(buildSpec(filter), pageable);
    }

    public AppError findById(String id) {
        return errorRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Error not found: " + id));
    }

    /**
     * Persist a captured exception as a separate transaction so the caller's
     * transactional state cannot suppress the record.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void log(String type, String detail, String url, HttpServletRequest request) {
        AppError err = new AppError();
        err.setErrorType(type);
        err.setErrorLog(CommonUtils.truncate(detail, 4000));
        err.setErrorUrl(CommonUtils.truncate(url, 500));
        err.setErrorIp(CommonUtils.getClientIp(request));
        err.setAddedBy(SecurityUtils.getCurrentUsername());
        errorRepository.save(err);
    }

    @Transactional
    public void markSolved(String id, String note) {
        AppError err = findById(id);
        err.setIsSolved("Y");
        err.setSolvedBy(SecurityUtils.getCurrentUsername());
        err.setSolvedTime(new Date());
        if (CommonUtils.hasText(note)) {
            err.setSolvedNote(CommonUtils.truncate(note.trim(), 1000));
        }
        errorRepository.save(err);
    }

    @Transactional
    public void reopen(String id) {
        AppError err = findById(id);
        err.setIsSolved("N");
        err.setSolvedBy(null);
        err.setSolvedTime(null);
        err.setSolvedNote(null);
        errorRepository.save(err);
    }

    private Specification<AppError> buildSpec(AppErrorForm filter) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (CommonUtils.hasText(filter.getErrorId())) {
                predicates.add(cb.like(cb.lower(root.get("errorId")),
                        "%" + filter.getErrorId().toLowerCase() + "%"));
            }
            if (CommonUtils.hasText(filter.getErrorType())) {
                predicates.add(cb.like(cb.lower(root.get("errorType")),
                        "%" + filter.getErrorType().toLowerCase() + "%"));
            }
            if (CommonUtils.hasText(filter.getErrorLog())) {
                predicates.add(cb.like(cb.lower(root.get("errorLog")),
                        "%" + filter.getErrorLog().toLowerCase() + "%"));
            }
            if (CommonUtils.hasText(filter.getErrorUrl())) {
                predicates.add(cb.like(cb.lower(root.get("errorUrl")),
                        "%" + filter.getErrorUrl().toLowerCase() + "%"));
            }
            if (CommonUtils.hasText(filter.getErrorIp())) {
                predicates.add(cb.like(cb.lower(root.get("errorIp")),
                        "%" + filter.getErrorIp().toLowerCase() + "%"));
            }
            if (CommonUtils.hasText(filter.getAddedBy())) {
                predicates.add(cb.like(cb.lower(root.get("addedBy")),
                        "%" + filter.getAddedBy().toLowerCase() + "%"));
            }
            if (CommonUtils.hasText(filter.getIsSolved())) {
                predicates.add(cb.equal(root.get("isSolved"), filter.getIsSolved()));
            }
            if (CommonUtils.hasText(filter.getSolvedBy())) {
                predicates.add(cb.like(cb.lower(root.get("solvedBy")),
                        "%" + filter.getSolvedBy().toLowerCase() + "%"));
            }
            Date from = CommonUtils.parseDate(filter.getErrorTimeFrom());
            if (from != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("errorTime"), from));
            }
            Date to = CommonUtils.endOfDay(CommonUtils.parseDate(filter.getErrorTimeTo()));
            if (to != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("errorTime"), to));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
