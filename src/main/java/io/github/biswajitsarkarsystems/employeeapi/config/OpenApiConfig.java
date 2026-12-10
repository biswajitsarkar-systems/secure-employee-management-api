package io.github.biswajitsarkarsystems.employeeapi.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    private static final String BEARER_AUTH_SCHEME = "bearerAuth";

    @Value("${server.port:8081}")
    private int serverPort;

    @Bean
    public OpenAPI employeeManagementOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Secure Employee Management REST API")
                        .version("v1.0.0")
                        .description(
                                "Production-grade Spring Boot 3 REST API featuring Spring Data JPA, MySQL 8 + Flyway, "
                                        + "BCrypt (cost 12), Stateless JWT Access Tokens, Refresh Token Rotation with Reuse Detection, "
                                        + "Brute-Force Account Lockout (423 Locked), RBAC + Ownership Guards, Optimistic Locking, "
                                        + "Dynamic JPA Specifications, and RFC 7807 ProblemDetail Error Responses.")
                        .contact(new Contact()
                                .name("Biswajit Sarkar")
                                .url("https://github.com/biswajitsarkar-systems"))
                        .license(new License()
                                .name("MIT License")
                                .url("https://opensource.org/licenses/MIT")))
                .servers(List.of(
                        new Server()
                                .url("http://localhost:" + serverPort)
                                .description("Local Development Server")))
                .addSecurityItem(new SecurityRequirement().addList(BEARER_AUTH_SCHEME))
                .components(new Components()
                        .addSecuritySchemes(BEARER_AUTH_SCHEME, new SecurityScheme()
                                .name(BEARER_AUTH_SCHEME)
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("Paste the JWT accessToken returned by POST /api/v1/auth/login")));
    }
}