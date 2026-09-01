package com.badaklng.platform.service.system;

import com.badaklng.platform.entity.system.AppMail;
import com.badaklng.platform.model.system.AppMailForm;
import com.badaklng.platform.repository.system.AppMailRepository;
import com.badaklng.platform.util.CommonUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import javax.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.NoSuchElementException;

@Service
@RequiredArgsConstructor
public class AppMailService {

    private final AppMailRepository mailRepository;

    public long countTotal() {
        return mailRepository.count();
    }

    public Page<AppMail> findFiltered(AppMailForm filter, Pageable pageable) {
        return mailRepository.findAll(buildSpec(filter), pageable);
    }

    public AppMail findById(String id) {
        return mailRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Mail not found: " + id));
    }

    /**
     * Persist an outbound mail row (in PENDING state) so a downstream sender
     * can pick it up. Runs in a separate transaction so the caller's
     * transactional state cannot suppress the record.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public AppMail queue(String to, String cc, String bcc, String subject, String body, String key) {
        AppMail m = new AppMail();
        m.setMailTo(CommonUtils.truncate(to, 2000));
        m.setMailCc(CommonUtils.truncate(cc, 2000));
        m.setMailBcc(CommonUtils.truncate(bcc, 2000));
        m.setMailSubject(CommonUtils.truncate(subject, 500));
        m.setMailBody(CommonUtils.truncate(body, 4000));
        m.setMailKey(CommonUtils.truncate(key, 100));
        m.setMailRetry(0);
        return mailRepository.save(m);
    }

    @Transactional
    public void markSent(String id) {
        AppMail m = findById(id);
        m.setMailSent(new Date());
        m.setMailError(null);
        mailRepository.save(m);
    }

    @Transactional
    public void markFailed(String id, String error) {
        AppMail m = findById(id);
        m.setMailRetry(m.getMailRetry() == null ? 1 : m.getMailRetry() + 1);
        m.setMailError(CommonUtils.truncate(error, 4000));
        mailRepository.save(m);
    }

    /**
     * Resets the retry counter so MailJob will pick the row up again on the
     * next tick. Refuses to retry a mail that has already been sent.
     */
    @Transactional
    public void retry(String id) {
        AppMail m = findById(id);
        if (m.getMailSent() != null) {
            throw new IllegalStateException("Mail " + id + " has already been sent.");
        }
        m.setMailRetry(0);
        m.setMailError(null);
        mailRepository.save(m);
    }

    private Specification<AppMail> buildSpec(AppMailForm filter) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (CommonUtils.hasText(filter.getMailId())) {
                predicates.add(cb.like(cb.lower(root.get("mailId")),
                        "%" + filter.getMailId().toLowerCase() + "%"));
            }
            if (CommonUtils.hasText(filter.getMailTo())) {
                predicates.add(cb.like(cb.lower(root.get("mailTo")),
                        "%" + filter.getMailTo().toLowerCase() + "%"));
            }
            if (CommonUtils.hasText(filter.getMailSubject())) {
                predicates.add(cb.like(cb.lower(root.get("mailSubject")),
                        "%" + filter.getMailSubject().toLowerCase() + "%"));
            }
            if (CommonUtils.hasText(filter.getMailKey())) {
                predicates.add(cb.like(cb.lower(root.get("mailKey")),
                        "%" + filter.getMailKey().toLowerCase() + "%"));
            }
            if (CommonUtils.hasText(filter.getStatus())) {
                switch (filter.getStatus()) {
                    case "SENT":
                        predicates.add(cb.isNotNull(root.get("mailSent")));
                        break;
                    case "FAILED":
                        predicates.add(cb.isNull(root.get("mailSent")));
                        predicates.add(cb.greaterThan(root.<Integer>get("mailRetry"), 0));
                        break;
                    case "PENDING":
                        predicates.add(cb.isNull(root.get("mailSent")));
                        predicates.add(cb.equal(root.get("mailRetry"), 0));
                        break;
                    default: // ignore
                }
            }
            Date from = CommonUtils.parseDate(filter.getCreatedFrom());
            if (from != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("createdDate"), from));
            }
            Date to = CommonUtils.endOfDay(CommonUtils.parseDate(filter.getCreatedTo()));
            if (to != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("createdDate"), to));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
