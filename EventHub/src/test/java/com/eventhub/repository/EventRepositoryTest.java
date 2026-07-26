package com.eventhub.repository;

import com.eventhub.domain.Event;
import com.eventhub.domain.stat.EventStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class EventRepositoryTest {

    @Autowired
    private EventRepository eventRepository;

    @Test
    void search_filtersByKeywordStatusAndStartFrom_withPagination() {
        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);

        Event open1 = Event.create("Spring Boot Workshop", "d", "Room 1", now.plusSeconds(3600), 20, now);
        open1.setStatus(EventStatus.OPEN);
        Event open2 = Event.create("Career Fair", "d", "Room 2", now.plusSeconds(7200), 50, now);
        open2.setStatus(EventStatus.OPEN);
        Event draft = Event.create("Spring Security Talk", "d", "Room 3", now.plusSeconds(10800), 30, now);
        draft.setStatus(EventStatus.DRAFT);

        eventRepository.saveAll(java.util.List.of(open1, open2, draft));

        Page<Event> result = eventRepository.search("spring", EventStatus.OPEN, now,
                PageRequest.of(0, 10, Sort.by("startAt")));

        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent().get(0).getTitle()).isEqualTo("Spring Boot Workshop");
    }

    @Test
    void search_pagesResultsDeterministically() {
        Instant now = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        for (int i = 0; i < 5; i++) {
            Event e = Event.create("Event " + i, "d", "Room", now.plusSeconds(3600L * (i + 1)), 10, now);
            e.setStatus(EventStatus.OPEN);
            eventRepository.save(e);
        }

        Page<Event> firstPage = eventRepository.search(null, null, null,
                PageRequest.of(0, 2, Sort.by("startAt").ascending()));

        assertThat(firstPage.getContent()).hasSize(2);
        assertThat(firstPage.getTotalElements()).isEqualTo(5);
        assertThat(firstPage.getTotalPages()).isEqualTo(3);
    }
}
