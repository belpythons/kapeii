package com.badaklng.platform.repository.system;

import com.badaklng.platform.entity.system.AppMail;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AppMailRepository
        extends JpaRepository<AppMail, String>, JpaSpecificationExecutor<AppMail> {

    /**
     * Mails that have not yet been sent and have not exhausted their retry budget.
     * Ordered oldest-first so the queue drains FIFO.
     */
    @Query("SELECT m FROM AppMail m "
         + "WHERE m.mailSent IS NULL AND m.mailRetry < :maxRetry "
         + "ORDER BY m.createdDate ASC")
    List<AppMail> findPending(@Param("maxRetry") int maxRetry);
}
