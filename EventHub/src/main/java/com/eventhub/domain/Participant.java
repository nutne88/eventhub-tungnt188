package com.eventhub.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "participants", uniqueConstraints = {
        @UniqueConstraint(name = "uk_participants_email", columnNames = "email")
})
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Participant {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 150)
    private String fullName;

    @Column(nullable = false, length = 254, unique = true)
    private String email;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    public static Participant create(String fullName, String email, Instant now) {
        Participant participant = new Participant();
        participant.fullName = fullName;
        participant.email = email;
        participant.createdAt = now;
        return participant;
    }
}