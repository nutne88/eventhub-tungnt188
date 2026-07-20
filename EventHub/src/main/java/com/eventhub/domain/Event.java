package com.eventhub.domain;

import com.eventhub.domain.stat.EventStatus;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "events")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Event {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 150)
    private String title;

    @Column(nullable = false, length = 2000)
    private String description;

    @Column(nullable = false, length = 200)
    private String location;

    @Column(nullable = false)
    private Instant startAt;

    @Column(nullable = false)
    private Integer capacity;

    /** Denormalized remaining-seat counter, mutated only by RegistrationService
     *  inside a transaction together with the owning registration row. */
    @Column(nullable = false)
    private Integer availableSeats;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EventStatus status = EventStatus.DRAFT;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Version
    private Long version;

    public static Event create(String title, String description, String location,
                               Instant startAt, Integer capacity, Instant now) {
        Event event = new Event();
        event.title = title;
        event.description = description;
        event.location = location;
        event.startAt = startAt;
        event.capacity = capacity;
        event.availableSeats = capacity;
        event.status = EventStatus.DRAFT;
        event.createdAt = now;
        return event;
    }

    public void applyUpdate(String title, String description, String location,
                            Instant startAt, Integer capacity, EventStatus status) {
        this.title = title;
        this.description = description;
        this.location = location;
        this.startAt = startAt;
        this.capacity = capacity;
        this.status = status;
    }

    public boolean hasFreeSeat() {
        return availableSeats != null && availableSeats > 0;
    }

    public void decrementAvailableSeats() {
        this.availableSeats = this.availableSeats - 1;
    }

    public void incrementAvailableSeats() {
        if (this.availableSeats < this.capacity) {
            this.availableSeats = this.availableSeats + 1;
        }
    }

    public void cancel() {
        this.status = EventStatus.CANCELLED;
    }
}