package com.seanfulton.MythKeeper.auth.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import com.seanfulton.MythKeeper.auth.dto.AuthResponse;
import com.seanfulton.MythKeeper.auth.dto.LoginRequest;
import com.seanfulton.MythKeeper.auth.dto.RegisterRequest;
import com.seanfulton.MythKeeper.auth.service.AuthService;
import com.seanfulton.MythKeeper.user.dto.UserResponse;
import com.seanfulton.MythKeeper.user.service.UserService;

import jakarta.validation.Valid;


@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {


    private final AuthService authService;

    private final UserService userService;


    public AuthController(
            AuthService authService,
            UserService userService
    ) {

        this.authService = authService;
        this.userService = userService;

    }



    @PostMapping("/register")
    public ResponseEntity<UserResponse> register(
            @Valid @RequestBody RegisterRequest request
    ) {

        UserResponse user =
                authService.register(request);


        return ResponseEntity.ok(user);

    }



    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(
            @Valid @RequestBody LoginRequest request
    ) {

        return ResponseEntity.ok(
                authService.login(request)
        );

    }



    @GetMapping("/me")
    public ResponseEntity<UserResponse> getCurrentUser(
            Authentication authentication
    ) {

        String username =
                authentication.getName();


        return ResponseEntity.ok(
                userService.getUserByUsername(username)
        );

    }

}