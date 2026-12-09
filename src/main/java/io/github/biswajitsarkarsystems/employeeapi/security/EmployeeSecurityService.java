package io.github.biswajitsarkarsystems.employeeapi.security;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

@Component("employeeSecurity")
public class EmployeeSecurityService {

    public boolean isOwner(Long employeeId, Authentication authentication) {
        if (employeeId == null || authentication == null || !authentication.isAuthenticated()) {
            return false;
        }
        Object principal = authentication.getPrincipal();
        if (principal instanceof AuthenticatedUserPrincipal userPrincipal) {
            return employeeId.equals(userPrincipal.getEmployeeId());
        }
        return false;
    }
}