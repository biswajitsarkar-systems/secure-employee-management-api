package io.github.biswajitsarkarsystems.employeeapi.support;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Locale;
import javax.sql.DataSource;

public final class TestDatabaseGuardrail {

    private static final String REQUIRED_TEST_DB_SUFFIX = "_test";

    private TestDatabaseGuardrail() {
    }

    public static void assertSafeTestDatabase(DataSource dataSource) {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement();
             ResultSet rs = statement.executeQuery("SELECT DATABASE()")) {

            String activeDatabase = rs.next() ? rs.getString(1) : null;
            String jdbcUrl = connection.getMetaData().getURL();

            validateDatabaseName(activeDatabase);
            validateJdbcUrl(jdbcUrl);
        } catch (SQLException ex) {
            throw new IllegalStateException(
                    "Unable to verify test database safety guardrail before destructive reset.", ex);
        }
    }

    public static void validateDatabaseName(String databaseName) {
        if (databaseName == null || databaseName.isBlank()) {
            throw new IllegalStateException(
                    "REFUSING DESTRUCTIVE RESET: Active database name is null or blank.");
        }
        String normalized = databaseName.trim().toLowerCase(Locale.ROOT);
        if (!normalized.endsWith(REQUIRED_TEST_DB_SUFFIX)) {
            throw new IllegalStateException(
                    "REFUSING DESTRUCTIVE RESET: Database '" + databaseName
                            + "' does not end with '" + REQUIRED_TEST_DB_SUFFIX
                            + "'. Integration tests may only reset dedicated *_test schemas.");
        }
    }

    public static void validateJdbcUrl(String jdbcUrl) {
        if (jdbcUrl == null || jdbcUrl.isBlank()) {
            throw new IllegalStateException(
                    "REFUSING DESTRUCTIVE RESET: JDBC URL is null or blank.");
        }
        int queryIdx = jdbcUrl.indexOf('?');
        String urlWithoutParams = queryIdx >= 0 ? jdbcUrl.substring(0, queryIdx) : jdbcUrl;
        int lastSlash = urlWithoutParams.lastIndexOf('/');
        String schemaSegment = lastSlash >= 0 ? urlWithoutParams.substring(lastSlash + 1) : "";
        validateDatabaseName(schemaSegment);
    }
}