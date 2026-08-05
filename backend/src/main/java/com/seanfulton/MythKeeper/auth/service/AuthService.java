package com.seanfulton.MythKeeper.auth.service;

import com.seanfulton.MythKeeper.auth.dto.AuthResponse;
import com.seanfulton.MythKeeper.auth.dto.LoginRequest;
import com.seanfulton.MythKeeper.auth.dto.RegisterRequest;
import com.seanfulton.MythKeeper.common.exception.UnauthorizedException;
import com.seanfulton.MythKeeper.user.dto.UserResponse;
import com.seanfulton.MythKeeper.user.entity.User;
import com.seanfulton.MythKeeper.user.repository.UserRepository;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;


@Service
public class AuthService {


    private final UserRepository userRepository;

    private final PasswordEncoder passwordEncoder;

    private final JwtService jwtService;



    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService
    ) {

        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;

    }



    public UserResponse register(
            RegisterRequest request
    ) {


        if (
            userRepository.existsByUsername(
                request.username()
            )
        ) {

            throw new UnauthorizedException(
                "username already exists"
            );

        }



        if (
            userRepository.existsByEmail(
                request.email()
            )
        ) {

            throw new UnauthorizedException(
                "Email already exists"
            );

        }



        User user = new User();


        user.setUsername(
            request.username()
        );


        user.setEmail(
            request.email()
        );


        user.setDisplayName(
            request.displayName()
        );


        user.setPasswordHash(
            passwordEncoder.encode(
                request.password()
            )
        );


        user.setEnabled(true);



        User savedUser =
                userRepository.save(user);



        return new UserResponse(
                savedUser.getId(),
                savedUser.getUsername(),
                savedUser.getDisplayName()
        );

    }




    public AuthResponse login(
            LoginRequest request
    ) {


        User user =
                userRepository.findByUsername(
                        request.username()
                )
                .orElseThrow(() ->
                        new UnauthorizedException(
                            "Invalid username or password"
                        )
                );



        if (
            !passwordEncoder.matches(
                    request.password(),
                    user.getPasswordHash()
            )
        ) {

            throw new UnauthorizedException(
                "Invalid username or password"
            );

        }

        String token =
                jwtService.generateToken(
                    user.getUsername()
                );


        return new AuthResponse(token);

    }

}