package io.github.biswajitsarkarsystems.employeeapi.integration;

import com.fasterxml.jackson.databind.JsonNode;
import io.github.biswajitsarkarsystems.employeeapi.dto.department.DepartmentCreateRequest;
import io.github.biswajitsarkarsystems.employeeapi.dto.department.DepartmentUpdateRequest;
import io.github.biswajitsarkarsystems.employeeapi.support.BaseIntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class EmployeeSearchAndDepartmentIntegrationTest extends BaseIntegrationTest {

    @Test
    @DisplayName("Dynamic Specification filters by department, status, salary range, and keyword search")
    void dynamicEmployeeSearchAndFilters() throws Exception {
        AuthTokens hrTokens = loginAs(TEST_HR_USERNAME, TEST_HR_PASSWORD);

        // ENG (id=1), ACTIVE, salary 18L..25L -> EMP-1005 (24L) and EMP-1006 (18.5L)
        mockMvc.perform(get("/api/v1/employees")
                        .header(HttpHeaders.AUTHORIZATION, hrTokens.bearerHeader())
                        .param("departmentId", "1")
                        .param("status", "ACTIVE")
                        .param("minSalary", "1800000")
                        .param("maxSalary", "2500000")
                        .param("sortBy", "salary")
                        .param("direction", "desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].employeeCode").value("EMP-1005"))
                .andExpect(jsonPath("$.content[1].employeeCode").value("EMP-1006"));

        // Keyword search q=Sneha
        mockMvc.perform(get("/api/v1/employees")
                        .header(HttpHeaders.AUTHORIZATION, hrTokens.bearerHeader())
                        .param("q", "Sneha"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].employeeCode").value("EMP-1006"));
    }

    @Test
    @DisplayName("Search enforces sort-field allowlist (400), salary range validation (400), page size cap (100), and LIKE escaping")
    void searchGuardrailsEnforced() throws Exception {
        AuthTokens hrTokens = loginAs(TEST_HR_USERNAME, TEST_HR_PASSWORD);

        // Unsupported sort field -> 400 Bad Request
        mockMvc.perform(get("/api/v1/employees")
                        .header(HttpHeaders.AUTHORIZATION, hrTokens.bearerHeader())
                        .param("sortBy", "passwordHash"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail", containsString("Unsupported sort field")));

        // Inverted salary range -> 400 Bad Request
        mockMvc.perform(get("/api/v1/employees")
                        .header(HttpHeaders.AUTHORIZATION, hrTokens.bearerHeader())
                        .param("minSalary", "3000000")
                        .param("maxSalary", "1000000"))
                .andExpect(status().isBadRequest());

        // Requested size=500 is capped at 100
        mockMvc.perform(get("/api/v1/employees")
                        .header(HttpHeaders.AUTHORIZATION, hrTokens.bearerHeader())
                        .param("size", "500"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(100));

        // Escaped LIKE wildcard '%' matches literally (0 rows instead of all employees)
        mockMvc.perform(get("/api/v1/employees")
                        .header(HttpHeaders.AUTHORIZATION, hrTokens.bearerHeader())
                        .param("q", "%"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    @DisplayName("Department delete blocks active employees (409); ADMIN manages empty department lifecycle")
    void departmentCrudAndDeleteProtection() throws Exception {
        AuthTokens adminTokens = loginAs(TEST_ADMIN_USERNAME, TEST_ADMIN_PASSWORD);
        AuthTokens hrTokens = loginAs(TEST_HR_USERNAME, TEST_HR_PASSWORD);

        // HR can read departments, cannot create (403)
        mockMvc.perform(get("/api/v1/departments")
                        .header(HttpHeaders.AUTHORIZATION, hrTokens.bearerHeader()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(5));

        DepartmentCreateRequest newDept = new DepartmentCreateRequest(
                "DATA", "Data Platform", "Analytics and data pipelines", "CC-6001");

        mockMvc.perform(post("/api/v1/departments")
                        .header(HttpHeaders.AUTHORIZATION, hrTokens.bearerHeader())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(newDept)))
                .andExpect(status().isForbidden());

        // Deleting ENG (id=1) with active employees -> 409 Conflict
        mockMvc.perform(delete("/api/v1/departments/1")
                        .header(HttpHeaders.AUTHORIZATION, adminTokens.bearerHeader()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail", containsString("active employee")));

        // ADMIN creates, updates, and deletes an empty department
        MvcResult createResult = mockMvc.perform(post("/api/v1/departments")
                        .header(HttpHeaders.AUTHORIZATION, adminTokens.bearerHeader())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(newDept)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("DATA"))
                .andReturn();

        JsonNode created = objectMapper.readTree(createResult.getResponse().getContentAsString());
        long deptId = created.get("id").asLong();

        DepartmentUpdateRequest updateRequest = new DepartmentUpdateRequest(
                "DATA", "Enterprise Data Platform", "Updated description", "CC-6002", 0L);

        mockMvc.perform(put("/api/v1/departments/" + deptId)
                        .header(HttpHeaders.AUTHORIZATION, adminTokens.bearerHeader())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Enterprise Data Platform"))
                .andExpect(jsonPath("$.version").value(1));

        mockMvc.perform(delete("/api/v1/departments/" + deptId)
                        .header(HttpHeaders.AUTHORIZATION, adminTokens.bearerHeader()))
                .andExpect(status().isNoContent());
    }
}