package io.github.biswajitsarkarsystems.employeeapi.integration;

import io.github.biswajitsarkarsystems.employeeapi.support.TestDatabaseGuardrail;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DatabaseGuardrailUnitTest {

    @Test
    @DisplayName("Guardrail accepts dedicated *_test schema names and JDBC URLs")
    void acceptsValidTestDatabaseNames() {
        assertDoesNotThrow(() -> TestDatabaseGuardrail.validateDatabaseName("employee_mgmt_test"));
        assertDoesNotThrow(() -> TestDatabaseGuardrail.validateJdbcUrl(
                "jdbc:mysql://localhost:3306/employee_mgmt_test?useSSL=false&serverTimezone=UTC"));
    }

    @Test
    @DisplayName("Guardrail refuses destructive reset on dev/prod or blank schemas")
    void rejectsNonTestDatabases() {
        assertThrows(IllegalStateException.class,
                () -> TestDatabaseGuardrail.validateDatabaseName("employee_mgmt"));
        assertThrows(IllegalStateException.class,
                () -> TestDatabaseGuardrail.validateDatabaseName("production"));
        assertThrows(IllegalStateException.class,
                () -> TestDatabaseGuardrail.validateDatabaseName(""));
        assertThrows(IllegalStateException.class,
                () -> TestDatabaseGuardrail.validateJdbcUrl(
                        "jdbc:mysql://localhost:3306/employee_mgmt?useSSL=false"));
    }
}