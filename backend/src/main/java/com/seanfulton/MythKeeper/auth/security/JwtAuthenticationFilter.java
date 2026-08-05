package com.seanfulton.MythKeeper.auth.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import lombok.extern.slf4j.Slf4j;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import com.seanfulton.MythKeeper.auth.service.JwtService;

import java.io.IOException;
import java.util.List;


@Slf4j
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtService jwtService;


    public JwtAuthenticationFilter(JwtService jwtService) {
        this.jwtService = jwtService;
    }


    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {


        log.info(
                "JWT FILTER HIT: {}",
                request.getRequestURI()
        );


        String authHeader = request.getHeader("Authorization");


        if (authHeader == null || !authHeader.startsWith("Bearer ")) {

            log.info("No Bearer token found");

            filterChain.doFilter(request, response);
            return;
        }


        String token = authHeader.substring(7);


        try {

            String username = jwtService.extractUsername(token);


            log.info(
                    "JWT username extracted: {}",
                    username
            );


            UsernamePasswordAuthenticationToken authentication =
                    new UsernamePasswordAuthenticationToken(
                            username,
                            null,
                            List.of(
                                    new SimpleGrantedAuthority("ROLE_USER")
                            )
                    );


            SecurityContextHolder
                    .getContext()
                    .setAuthentication(authentication);


            log.info(
                    "Security context set: {}",
                    SecurityContextHolder
                            .getContext()
                            .getAuthentication()
            );


        } catch (Exception e) {

            log.error(
                    "JWT validation failed",
                    e
            );

        }


        filterChain.doFilter(request, response);
    }
}