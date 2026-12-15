package com.seanfulton.MythKeeper.common.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "Health", description = "Liveness check")
@RestController
@RequestMapping("/api")
// Public endpoint: no JWT needed, so Swagger UI sends no Authorization header here.
@SecurityRequirements
public class HealthController {

    @GetMapping("/health")
    public String health() {
        return "MythKeeper API is running";
    }
}