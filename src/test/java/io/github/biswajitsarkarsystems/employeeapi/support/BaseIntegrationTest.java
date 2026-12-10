package io.github.biswajitsarkarsystems.employeeapi.support;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.biswajitsarkarsystems.employeeapi.domain.entity.UserAccount;
import io.github.biswajitsarkarsystems.employeeapi.domain.enums.Role;
import io.github.biswajitsarkarsystems.employeeapi.dto.auth.LoginRequest;
import io.github.biswajitsarkarsystems.employeeapi.repository.EmployeeRepository;
import io.github.biswajitsarkarsystems.employeeapi.repository.UserAccountRepository;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class BaseIntegrationTest {

    protected static final String TEST_ADMIN_USERNAME = "test.admin";
    protected static final String TEST_ADMIN_PASSWORD = "Admin#SecurePass2026";
    protected static final String TEST_HR_USERNAME = "test.hr";
    protected static final String TEST_HR_PASSWORD = "HrMgr#SecurePass2026";

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected ObjectMapper objectMapper;

    @Autowired
    protected DataSource dataSource;

    @Autowired
    protected Flyway flyway;

    @Autowired
    protected UserAccountRepository userAccountRepository;

    @Autowired
    protected EmployeeRepository employeeRepository;

    @Autowired
    protected PasswordEncoder passwordEncoder;

    @BeforeEach
    void resetAndSeedTestDatabase() {
        TestDatabaseGuardrail.assertSafeTestDatabase(dataSource);
        flyway.clean();
        flyway.migrate();

        createUserAccount(TEST_ADMIN_USERNAME, "test.admin@company.local", TEST_ADMIN_PASSWORD, Role.ADMIN, null);
        createUserAccount(TEST_HR_USERNAME, "test.hr@company.local", TEST_HR_PASSWORD, Role.HR_MANAGER, 2L);
    }

    protected UserAccount createUserAccount(
            String username,
            String email,
            String rawPassword,
            Role role,
            Long linkedEmployeeId) {
        UserAccount account = new UserAccount();
        account.setUsername(username);
        account.setEmail(email);
        account.setPasswordHash(passwordEncoder.encode(rawPassword));
        account.setRole(role);
        account.setEnabled(true);
        if (linkedEmployeeId != null) {
            employeeRepository.findById(linkedEmployeeId).ifPresent(account::setEmployee);
        }
        return userAccountRepository.save(account);
    }

    protected AuthTokens loginAs(String usernameOrEmail, String password) throws Exception {
        LoginRequest request = new LoginRequest(usernameOrEmail, password);
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return new AuthTokens(
                json.get("accessToken").asText(),
                json.get("refreshToken").asText());
    }

    protected record AuthTokens(String accessToken, String refreshToken) {
        public String bearerHeader() {
            return "Bearer " + accessToken;
        }
    }
}