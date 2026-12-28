package com.mss.shopsphere_backend.config;

import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;

/**
 * OpenAPI 3 / Swagger UI configuration generated automatically from existing REST controllers.
 * Organizes APIs into clean logical groups without duplicating controller code.
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI shopSphereOpenAPI() {
        String schemeName = "bearerAuth";
        return new OpenAPI()
            .addSecurityItem(new SecurityRequirement().addList(schemeName))
            .components(new Components().addSecuritySchemes(schemeName,
                new SecurityScheme()
                    .name(schemeName)
                    .type(SecurityScheme.Type.HTTP)
                    .scheme("bearer")
                    .bearerFormat("JWT")
                    .description("Paste the JWT accessToken returned by POST /api/v1/auth/login.")))
            .info(new Info()
                .title("ShopSphere E-Commerce REST API")
                .version("0.0.1-SNAPSHOT")
                .description(
                    "Multi-vendor e-commerce backend APIs powered by Spring Boot 4, Java 21, MySQL, "
                    + "Flyway, Cloudinary, Transactional Outbox, and JWT Bearer Authentication (Phase 3)."
                )
                .contact(new Contact().name("ShopSphere Engineering").email("support@shopsphere.demo"))
                .license(new License().name("Internal Development Project")));
    }

    @Bean
    public GroupedOpenApi allApiGroup() {
        return GroupedOpenApi.builder()
            .group("00-all-apis")
            .pathsToMatch("/api/v1/**")
            .build();
    }

    @Bean
    public GroupedOpenApi authGroup() {
        return GroupedOpenApi.builder()
            .group("00-auth")
            .pathsToMatch("/api/v1/auth/**", "/api/v1/me/**")
            .build();
    }

    @Bean
    public GroupedOpenApi productsGroup() {
        return GroupedOpenApi.builder()
            .group("01-products")
            .pathsToMatch("/api/v1/products", "/api/v1/products/{id}", "/api/v1/products/{id}/status", "/api/v1/products/best-sellers")
            .build();
    }

    @Bean
    public GroupedOpenApi productImagesGroup() {
        return GroupedOpenApi.builder()
            .group("02-product-images")
            .pathsToMatch("/api/v1/products/{productId}/images/**", "/api/v1/products/thumbnails")
            .build();
    }

    @Bean
    public GroupedOpenApi categoriesGroup() {
        return GroupedOpenApi.builder()
            .group("03-categories")
            .pathsToMatch("/api/v1/categories/**")
            .build();
    }

    @Bean
    public GroupedOpenApi vendorsGroup() {
        return GroupedOpenApi.builder()
            .group("04-vendors")
            .pathsToMatch("/api/v1/vendors", "/api/v1/vendors/{id}", "/api/v1/vendors/{id}/status", "/api/v1/vendors/{vendorId}/dashboard")
            .build();
    }

    @Bean
    public GroupedOpenApi vendorOrdersGroup() {
        return GroupedOpenApi.builder()
            .group("05-vendor-orders")
            .pathsToMatch("/api/v1/vendors/{vendorId}/orders/**")
            .build();
    }

    @Bean
    public GroupedOpenApi inventoryGroup() {
        return GroupedOpenApi.builder()
            .group("06-inventory")
            .pathsToMatch("/api/v1/inventory/**")
            .build();
    }

    @Bean
    public GroupedOpenApi usersGroup() {
        return GroupedOpenApi.builder()
            .group("07-users")
            .pathsToMatch("/api/v1/users")
            .build();
    }

    @Bean
    public GroupedOpenApi cartGroup() {
        return GroupedOpenApi.builder()
            .group("08-cart")
            .pathsToMatch("/api/v1/users/{userId}/cart/**")
            .build();
    }

    @Bean
    public GroupedOpenApi checkoutGroup() {
        return GroupedOpenApi.builder()
            .group("09-checkout")
            .pathsToMatch("/api/v1/checkout/**")
            .build();
    }

    @Bean
    public GroupedOpenApi ordersGroup() {
        return GroupedOpenApi.builder()
            .group("10-orders")
            .pathsToMatch("/api/v1/orders/**", "/api/v1/users/{userId}/orders/**", "/api/v1/admin/orders/**")
            .build();
    }

    @Bean
    public GroupedOpenApi adminAndAiGroup() {
        return GroupedOpenApi.builder()
            .group("11-admin-outbox-ai")
            .pathsToMatch("/api/v1/admin/dashboard", "/api/v1/admin/outbox/**", "/api/v1/chat/**")
            .build();
    }
}
