package com.eventhub.domain;

import com.eventhub.domain.stat.Role;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.Instant;

@Entity
@Table(name = "user_accounts", uniqueConstraints = {
        @UniqueConstraint(name = "uk_user_accounts_email", columnNames = "email")
})
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class UserAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 254, unique = true)
    private String email;

    @Column(nullable = false, length = 100)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role;

    @Column(nullable = false)
    private boolean enabled = true;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @OneToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "participant_id")
    private Participant participant;

    public static UserAccount createParticipant(String email, String passwordHash,
                                                Participant participant, Instant now) {
        UserAccount account = new UserAccount();
        account.email = email;
        account.passwordHash = passwordHash;
        account.role = Role.PARTICIPANT;
        account.enabled = true;
        account.participant = participant;
        account.createdAt = now;
        return account;
    }

    public static UserAccount createAdmin(String email, String passwordHash, Instant now) {
        UserAccount account = new UserAccount();
        account.email = email;
        account.passwordHash = passwordHash;
        account.role = Role.EVENT_ADMIN;
        account.enabled = true;
        account.createdAt = now;
        return account;
    }
}