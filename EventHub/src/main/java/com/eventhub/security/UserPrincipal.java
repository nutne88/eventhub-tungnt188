package com.eventhub.security;

import com.eventhub.domain.UserAccount;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

/**
 * Spring Security principal wrapping the persistent UserAccount. Carries just
 * enough identity for authorization decisions: account id, role authority,
 * and - for PARTICIPANT accounts - the linked participantId used to enforce
 * "act only on your own participant identity".
 */
public class UserPrincipal implements UserDetails {

    private final Long accountId;
    private final String email;
    private final String passwordHash;
    private final String role;
    private final boolean enabled;
    private final Long participantId;

    public UserPrincipal(UserAccount account) {
        this.accountId = account.getId();
        this.email = account.getEmail();
        this.passwordHash = account.getPasswordHash();
        this.role = account.getRole().name();
        this.enabled = account.isEnabled();
        this.participantId = account.getParticipant() != null ? account.getParticipant().getId() : null;
    }

    public Long getAccountId() {
        return accountId;
    }

    public Long getParticipantId() {
        return participantId;
    }

    public String getRole() {
        return role;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority(role));
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }
}
