package io.github.biswajitsarkarsystems.employeeapi.integration;

import com.fasterxml.jackson.databind.JsonNode;
import io.github.biswajitsarkarsystems.employeeapi.domain.enums.EmploymentStatus;
import io.github.biswajitsarkarsystems.employeeapi.domain.enums.Role;
import io.github.biswajitsarkarsystems.employeeapi.dto.employee.EmployeeCreateRequest;
import io.github.biswajitsarkarsystems.employeeapi.dto.employee.EmployeePatchRequest;
import io.github.biswajitsarkarsystems.employeeapi.dto.employee.EmployeeUpdateRequest;
import io.github.biswajitsarkarsystems.employeeapi.support.BaseIntegrationTest;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class EmployeeCrudAndRbacIntegrationTest extends BaseIntegrationTest {

    @Test
    @DisplayName("EMPLOYEE can read own profile via ownership guard, but gets 403 on others and list endpoint")
    void employeeOwnershipAndRbacEnforcement() throws Exception {
        createUserAccount("emp.sneha", "sneha.banerjee@company.local", "Emp#StrongPass2026", Role.EMPLOYEE, 6L);
        AuthTokens empTokens = loginAs("emp.sneha", "Emp#StrongPass2026");

        // Owner access allowed (employeeId = 6)
        mockMvc.perform(get("/api/v1/employees/6")
                        .header(HttpHeaders.AUTHORIZATION, empTokens.bearerHeader()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.employeeCode").value("EMP-1006"))
                .andExpect(jsonPath("$.departmentCode").value("ENG"));

        // Accessing another employee's record -> 403 Forbidden
        mockMvc.perform(get("/api/v1/employees/5")
                        .header(HttpHeaders.AUTHORIZATION, empTokens.bearerHeader()))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        // Listing all employees -> 403 Forbidden
        mockMvc.perform(get("/api/v1/employees")
                        .header(HttpHeaders.AUTHORIZATION, empTokens.bearerHeader()))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("HR_MANAGER can create/update/patch, optimistic lock rejects stale version (409), HR cannot delete (403)")
    void hrCrudAndOptimisticLocking() throws Exception {
        AuthTokens hrTokens = loginAs(TEST_HR_USERNAME, TEST_HR_PASSWORD);

        EmployeeCreateRequest createRequest = new EmployeeCreateRequest(
                "EMP-2001",
                "Nikhil",
                "Bose",
                "nikhil.bose@company.local",
                "+91-9830102001",
                "Backend Engineer",
                EmploymentStatus.ACTIVE,
                new BigDecimal("1650000.00"),
                LocalDate.of(2025, 4, 1),
                1L,
                5L);

        MvcResult createResult = mockMvc.perform(post("/api/v1/employees")
                        .header(HttpHeaders.AUTHORIZATION, hrTokens.bearerHeader())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createRequest)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.employeeCode").value("EMP-2001"))
                .andExpect(jsonPath("$.version").value(0))
                .andExpect(jsonPath("$.createdBy").value(TEST_HR_USERNAME))
                .andReturn();

        JsonNode created = objectMapper.readTree(createResult.getResponse().getContentAsString());
        long employeeId = created.get("id").asLong();

        // First PATCH with version 0 -> succeeds and increments version to 1
        EmployeePatchRequest validPatch = new EmployeePatchRequest(
                null,
                "Senior Backend Engineer",
                null,
                new BigDecimal("1900000.00"),
                null,
                null,
                0L);

        mockMvc.perform(patch("/api/v1/employees/" + employeeId)
                        .header(HttpHeaders.AUTHORIZATION, hrTokens.bearerHeader())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validPatch)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.jobTitle").value("Senior Backend Engineer"))
                .andExpect(jsonPath("$.version").value(1));

        // Stale PUT with old version 0 -> 409 Conflict
        EmployeeUpdateRequest staleUpdate = new EmployeeUpdateRequest(
                "EMP-2001",
                "Nikhil",
                "Bose",
                "nikhil.bose@company.local",
                "+91-9830102001",
                "Staff Engineer",
                EmploymentStatus.ACTIVE,
                new BigDecimal("2100000.00"),
                LocalDate.of(2025, 4, 1),
                1L,
                5L,
                0L);

        mockMvc.perform(put("/api/v1/employees/" + employeeId)
                        .header(HttpHeaders.AUTHORIZATION, hrTokens.bearerHeader())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(staleUpdate)))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail", containsString("version")));

        // HR_MANAGER cannot soft-delete employee (ADMIN only -> 403)
        mockMvc.perform(delete("/api/v1/employees/" + employeeId)
                        .header(HttpHeaders.AUTHORIZATION, hrTokens.bearerHeader()))
                .andExpect(status().isForbidden());

        // HR_MANAGER cannot access audit logs (ADMIN only -> 403)
        mockMvc.perform(get("/api/v1/audit-logs")
                        .header(HttpHeaders.AUTHORIZATION, hrTokens.bearerHeader()))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("ADMIN soft-deletes employee, hides from standard GET, exposes via includeDeleted, and records audit log")
    void adminSoftDeleteAndAuditTrail() throws Exception {
        AuthTokens adminTokens = loginAs(TEST_ADMIN_USERNAME, TEST_ADMIN_PASSWORD);

        mockMvc.perform(delete("/api/v1/employees/7")
                        .header(HttpHeaders.AUTHORIZATION, adminTokens.bearerHeader()))
                .andExpect(status().isNoContent());

        // Soft-deleted employee is hidden from standard lookup
        mockMvc.perform(get("/api/v1/employees/7")
                        .header(HttpHeaders.AUTHORIZATION, adminTokens.bearerHeader()))
                .andExpect(status().isNotFound());

        // Visible when includeDeleted=true
        mockMvc.perform(get("/api/v1/employees")
                        .header(HttpHeaders.AUTHORIZATION, adminTokens.bearerHeader())
                        .param("q", "EMP-1007")
                        .param("includeDeleted", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].employmentStatus").value("TERMINATED"))
                .andExpect(jsonPath("$.content[0].deletedAt", notNullValue()));

        // Audit log contains EMPLOYEE_SOFT_DELETED
        mockMvc.perform(get("/api/v1/audit-logs")
                        .header(HttpHeaders.AUTHORIZATION, adminTokens.bearerHeader())
                        .param("eventType", "EMPLOYEE_SOFT_DELETED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].targetId").value("7"));
    }

    @Test
    @DisplayName("Employee creation rejects invalid payload with 400 ProblemDetail field errors")
    void createEmployeeValidationFailureReturns400() throws Exception {
        AuthTokens adminTokens = loginAs(TEST_ADMIN_USERNAME, TEST_ADMIN_PASSWORD);

        EmployeeCreateRequest invalidRequest = new EmployeeCreateRequest(
                "bad code!",
                "",
                "User",
                "not-an-email",
                null,
                "Engineer",
                EmploymentStatus.ACTIVE,
                new BigDecimal("-500.00"),
                LocalDate.now().plusDays(5),
                1L,
                null);

        mockMvc.perform(post("/api/v1/employees")
                        .header(HttpHeaders.AUTHORIZATION, adminTokens.bearerHeader())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidRequest)))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.errors.employeeCode", notNullValue()))
                .andExpect(jsonPath("$.errors.workEmail", notNullValue()))
                .andExpect(jsonPath("$.errors.salary", notNullValue()))
                .andExpect(jsonPath("$.errors.hireDate", notNullValue()));
    }
}