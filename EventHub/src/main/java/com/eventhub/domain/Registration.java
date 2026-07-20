package com.eventhub.domain;

import com.eventhub.domain.stat.RegistrationStatus;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.Instant;

@Entity
@Table(name = "registrations", uniqueConstraints = {
        @UniqueConstraint(name = "uk_registration_event_participant", columnNames = {"event_id", "participant_id"})
})
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Registration {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "event_id", nullable = false)
    private Event event;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "participant_id", nullable = false)
    private Participant participant;

    @Column(nullable = false)
    private Instant registeredAt;

    @Column
    private Instant cancelledAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RegistrationStatus status;

    @Version
    private Long version;

    public static Registration open(Event event, Participant participant, Instant now) {
        Registration registration = new Registration();
        registration.event = event;
        registration.participant = participant;
        registration.registeredAt = now;
        registration.cancelledAt = null;
        registration.status = RegistrationStatus.ACTIVE;
        return registration;
    }

    public void reactivate(Instant now) {
        this.status = RegistrationStatus.ACTIVE;
        this.registeredAt = now;
        this.cancelledAt = null;
    }

    public void cancel(Instant now) {
        this.status = RegistrationStatus.CANCELLED;
        this.cancelledAt = now;
    }

    public boolean isActive() {
        return status == RegistrationStatus.ACTIVE;
    }
}