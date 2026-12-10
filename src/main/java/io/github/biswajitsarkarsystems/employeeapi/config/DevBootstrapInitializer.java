package io.github.biswajitsarkarsystems.employeeapi.config;

import io.github.biswajitsarkarsystems.employeeapi.domain.entity.UserAccount;
import io.github.biswajitsarkarsystems.employeeapi.domain.enums.Role;
import io.github.biswajitsarkarsystems.employeeapi.repository.EmployeeRepository;
import io.github.biswajitsarkarsystems.employeeapi.repository.UserAccountRepository;
import io.github.biswajitsarkarsystems.employeeapi.security.AppSecurityProperties;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class DevBootstrapInitializer {

    private static final Logger log = LoggerFactory.getLogger(DevBootstrapInitializer.class);

    private final AppSecurityProperties properties;
    private final UserAccountRepository userAccountRepository;
    private final EmployeeRepository employeeRepository;
    private final PasswordEncoder passwordEncoder;

    public DevBootstrapInitializer(
            AppSecurityProperties properties,
            UserAccountRepository userAccountRepository,
            EmployeeRepository employeeRepository,
            PasswordEncoder passwordEncoder) {
        this.properties = properties;
        this.userAccountRepository = userAccountRepository;
        this.employeeRepository = employeeRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void bootstrapAccounts() {
        AppSecurityProperties.Bootstrap bootstrap = properties.getBootstrap();
        if (!bootstrap.isEnabled()) {
            return;
        }

        ensureBootstrapAccount(
                "admin",
                bootstrap.getAdmin().getEmail(),
                bootstrap.getAdmin().getPassword(),
                Role.ADMIN);

        ensureBootstrapAccount(
                "hr.manager",
                bootstrap.getHr().getEmail(),
                bootstrap.getHr().getPassword(),
                Role.HR_MANAGER);
    }

    private void ensureBootstrapAccount(String username, String email, String rawPassword, Role role) {
        if (email == null || email.isBlank() || rawPassword == null || rawPassword.isBlank()) {
            log.warn("Skipping bootstrap for role {} because email or password is not configured.", role);
            return;
        }
        if (rawPassword.startsWith("CHANGE_ME_")) {
            throw new IllegalStateException(
                    "Bootstrap password for " + role + " still uses a CHANGE_ME_ placeholder. Update local config.");
        }

        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        if (userAccountRepository.existsByUsernameIgnoreCase(username)
                || userAccountRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            return;
        }

        UserAccount account = new UserAccount();
        account.setUsername(username);
        account.setEmail(normalizedEmail);
        account.setPasswordHash(passwordEncoder.encode(rawPassword));
        account.setRole(role);
        account.setEnabled(true);

        if (role == Role.HR_MANAGER) {
            employeeRepository.findByWorkEmailIgnoreCaseAndDeletedAtIsNull("kavita.nair@company.local")
                    .filter(emp -> !userAccountRepository.existsByEmployeeId(emp.getId()))
                    .ifPresent(account::setEmployee);
        }

        userAccountRepository.save(account);
        log.info("Bootstrapped {} account '{}' ({})", role, username, normalizedEmail);
    }
}