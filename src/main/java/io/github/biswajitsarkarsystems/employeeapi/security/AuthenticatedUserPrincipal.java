package io.github.biswajitsarkarsystems.employeeapi.security;

import io.github.biswajitsarkarsystems.employeeapi.domain.entity.UserAccount;
import io.github.biswajitsarkarsystems.employeeapi.domain.enums.Role;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

public class AuthenticatedUserPrincipal implements UserDetails {

    private final Long id;
    private final String username;
    private final String email;
    private final String passwordHash;
    private final Role role;
    private final Long employeeId;
    private final boolean enabled;
    private final boolean accountNonLocked;

    public AuthenticatedUserPrincipal(
            Long id,
            String username,
            String email,
            String passwordHash,
            Role role,
            Long employeeId,
            boolean enabled,
            boolean accountNonLocked) {
        this.id = id;
        this.username = username;
        this.email = email;
        this.passwordHash = passwordHash;
        this.role = role;
        this.employeeId = employeeId;
        this.enabled = enabled;
        this.accountNonLocked = accountNonLocked;
    }

    public static AuthenticatedUserPrincipal fromEntity(UserAccount account, Instant now) {
        Long linkedEmployeeId = account.getEmployee() != null ? account.getEmployee().getId() : null;
        return new AuthenticatedUserPrincipal(
                account.getId(),
                account.getUsername(),
                account.getEmail(),
                account.getPasswordHash(),
                account.getRole(),
                linkedEmployeeId,
                account.isEnabled(),
                !account.isLockedAt(now));
    }

    public Long getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public Role getRole() {
        return role;
    }

    public Long getEmployeeId() {
        return employeeId;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public String getUsername() {
        return username;
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return accountNonLocked;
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