package com.eventhub.repository;

import com.eventhub.domain.Event;
import com.eventhub.domain.stat.EventStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;

public interface EventRepository extends JpaRepository<Event, Long> {

    @Query("""
            select e from Event e
            where (:keyword is null or lower(e.title) like lower(concat('%', :keyword, '%')))
              and (:status is null or e.status = :status)
              and (:startFrom is null or e.startAt >= :startFrom)
            """)
    Page<Event> search(@Param("keyword") String keyword,
                       @Param("status") EventStatus status,
                       @Param("startFrom") Instant startFrom,
                       Pageable pageable);
}