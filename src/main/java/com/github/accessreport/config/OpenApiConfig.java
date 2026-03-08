package com.github.accessreport.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI 3 (Swagger) documentation configuration.
 * Accessible at: {@code /swagger-ui.html} and {@code /api-docs}.
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI openAPI() {
        final String securityScheme = "bearerAuth";

        return new OpenAPI()
                .info(new Info()
                        .title("GitHub Organization Access Report API")
                        .version("1.0.0")
                        .description("""
                                REST API that reports which users have access to which repositories \
                                within a GitHub organization.
                                
                                **Required GitHub Token scopes:** `repo`, `read:org`
                                """)
                        .contact(new Contact()
                                .name("GitHub Org Access Report")
                                .url("https://github.com/Anujyadav911/github-org-access-report"))
                        .license(new License()
                                .name("MIT")
                                .url("https://opensource.org/licenses/MIT")))
                .addSecurityItem(new SecurityRequirement().addList(securityScheme))
                .components(new Components()
                        .addSecuritySchemes(securityScheme, new SecurityScheme()
                                .name(securityScheme)
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("PAT")
                                .description("GitHub Personal Access Token (configure via GITHUB_TOKEN env variable)")));
    }
}
