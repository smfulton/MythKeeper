package com.seanfulton.MythKeeper.common.config;

import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;

/**
 * OpenAPI metadata for Swagger UI (/swagger-ui.html).
 *
 * To call protected endpoints from Swagger UI: POST /api/v1/auth/login, copy the
 * "token" from the response, click "Authorize" and paste it (without "Bearer ").
 */
@Configuration
@OpenAPIDefinition(
        info = @Info(
                title = "MythKeeper API",
                version = "v1",
                description = "Tabletop campaign manager: campaigns, members, invites, characters, "
                        + "sessions, NPCs, locations and quests. Most endpoints need a JWT from /api/v1/auth/login."
        ),
        security = @SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
)
@SecurityScheme(
        name = OpenApiConfig.BEARER_AUTH,
        type = SecuritySchemeType.HTTP,
        scheme = "bearer",
        bearerFormat = "JWT"
)
public class OpenApiConfig {

    public static final String BEARER_AUTH = "bearerAuth";
}
