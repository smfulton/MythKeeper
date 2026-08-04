package com.seanfulton.MythKeeper.auth;

import com.seanfulton.MythKeeper.entity.User;
import com.seanfulton.MythKeeper.repository.UserRepository;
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


    public void register(RegisterRequest request) {

        if (userRepository.existsByUsername(request.username())) {
            throw new RuntimeException("Username already exists");
        }

        if (userRepository.existsByEmail(request.email())) {
            throw new RuntimeException("Email already exists");
        }


        User user = new User();

        user.setUsername(request.username());
        user.setEmail(request.email());
        user.setDisplayName(request.displayName());
        user.setPasswordHash(
                passwordEncoder.encode(request.password())
        );
        user.setEnabled(true);

        userRepository.save(user);
    }
    public AuthResponse login(LoginRequest request) {

        User user = userRepository.findByUsername(request.username())
            .orElseThrow(() ->
                    new RuntimeException("Invalid username or password")
            );


        if (!passwordEncoder.matches(
                request.password(),
                user.getPasswordHash()
        )) {
            throw new RuntimeException("Invalid username or password");
        }


        String token = jwtService.generateToken(user.getUsername());

        return new AuthResponse(token);
    }
}