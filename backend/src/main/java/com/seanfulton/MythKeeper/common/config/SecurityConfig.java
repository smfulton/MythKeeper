package com.seanfulton.MythKeeper.common.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import org.springframework.http.HttpMethod;

import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer;
import org.springframework.security.web.header.writers.ContentSecurityPolicyHeaderWriter;
import org.springframework.security.web.header.writers.DelegatingRequestMatcherHeaderWriter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;
import org.springframework.security.config.http.SessionCreationPolicy;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import com.seanfulton.MythKeeper.auth.security.JwtAuthenticationFilter;

import jakarta.servlet.http.HttpServletResponse;


@Configuration
public class SecurityConfig {


    private final JwtAuthenticationFilter jwtAuthenticationFilter;


    public SecurityConfig(
            JwtAuthenticationFilter jwtAuthenticationFilter
    ) {
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
    }


    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http
    ) throws Exception {


        return http

                .cors(cors -> {})

                .csrf(csrf -> csrf.disable())

                .headers(SecurityConfig::headers)
                .sessionManagement(session ->
                        session.sessionCreationPolicy(
                                SessionCreationPolicy.STATELESS
                        )
                )

                .exceptionHandling(ex -> ex
                    .authenticationEntryPoint(
                        (request, response, authException) ->
                            response.sendError(
                                HttpServletResponse.SC_UNAUTHORIZED
                            )
                    )
                )
                .authorizeHttpRequests(auth -> auth

                        .requestMatchers(
                                "/api/v1/auth/**",
                                "/api/health",
                                // Who runs the site, for the terms and privacy policy read before signing up
                                "/api/v1/legal",
                                // Errors of the web app, also of its sign-in page
                                "/api/v1/client-errors",
                                // What an invite link is for, read before signing up
                                "/api/v1/invitations",
                                // The table on a TV, for whoever has its link: ScreenController checks the code
                                "/api/v1/screen",
                                "/api/v1/screen/**",
                                "/actuator/health",
                                "/error",
                                // WebSocket handshake; the STOMP CONNECT frame carries the JWT (see LiveStompInterceptor)
                                "/ws",
                                "/ws/**",
                                // API docs; off in production (application.properties, prod profile)
                                "/v3/api-docs/**",
                                "/swagger-ui/**",
                                "/swagger-ui.html"
                        )
                        .permitAll()

                        .requestMatchers(
                                HttpMethod.OPTIONS,
                                "/**"
                        )
                        .permitAll()

                        .anyRequest()
                        .authenticated()
                )

                .addFilterBefore(
                        jwtAuthenticationFilter,
                        UsernamePasswordAuthenticationFilter.class
                )

                .build();
    }


    /**
     * On top of Spring's defaults (nosniff, no framing, no caching, HSTS over HTTPS). The API only
     * sends data, so browsers may load nothing from its responses; only Swagger UI is a real page.
     * The web app's own pages get their headers from whatever serves them.
     */
    private static void headers(HeadersConfigurer<HttpSecurity> headers) {
        headers
                .referrerPolicy(referrer -> referrer.policy(ReferrerPolicy.SAME_ORIGIN))
                .addHeaderWriter(new DelegatingRequestMatcherHeaderWriter(
                        request -> !request.getRequestURI().startsWith("/swagger-ui"),
                        new ContentSecurityPolicyHeaderWriter("default-src 'none'; frame-ancestors 'none'")));
    }

    @Bean
    PasswordEncoder passwordEncoder() {

        return new BCryptPasswordEncoder();

    }
}