package com.seanfulton.MythKeeper.auth.service;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.seanfulton.MythKeeper.auth.dto.AuthResponse;
import com.seanfulton.MythKeeper.auth.dto.LoginRequest;
import com.seanfulton.MythKeeper.auth.dto.RegisterRequest;
import com.seanfulton.MythKeeper.common.exception.ConflictException;
import com.seanfulton.MythKeeper.common.exception.UnauthorizedException;
import com.seanfulton.MythKeeper.user.dto.UserResponse;
import com.seanfulton.MythKeeper.user.entity.User;
import com.seanfulton.MythKeeper.user.repository.UserRepository;
import com.seanfulton.MythKeeper.user.service.UserService;

/**
 * Registering, signing in and staying signed in. A sign-in gives a short-lived access token (in
 * the body) and a refresh token (for the httpOnly cookie); refreshing swaps the refresh token for
 * a new pair, and signing out revokes it.
 */
@Service
public class AuthService {

    private final UserRepository userRepository;

    private final PasswordEncoder passwordEncoder;

    private final JwtService jwtService;

    private final RefreshTokenService refreshTokens;

    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            RefreshTokenService refreshTokens
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.refreshTokens = refreshTokens;
    }

    /**
     * What the controller sends back: the body, and the refresh token to put in the cookie
     * (null: leave the cookie as it is).
     */
    public record SignedIn(AuthResponse response, String refreshToken) {}

    public UserResponse register(RegisterRequest request) {
        if (userRepository.existsByUsername(request.username())) {
            throw new ConflictException("username already exists");
        }
        if (userRepository.existsByEmail(request.email())) {
            throw new ConflictException("Email already exists");
        }
        PasswordPolicy.requireWithinMaxLength(request.password());

        User user = new User();
        user.setUsername(request.username());
        user.setEmail(request.email());
        user.setDisplayName(request.displayName());
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setEnabled(true);

        return UserService.toResponse(userRepository.save(user));
    }

    @Transactional
    public SignedIn login(LoginRequest request) {
        User user = userRepository.findByUsername(request.username())
                .orElseThrow(() -> new UnauthorizedException("Invalid username or password"));

        if (!user.isEnabled()) {
            throw new UnauthorizedException("Account is disabled");
        }
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new UnauthorizedException("Invalid username or password");
        }

        return new SignedIn(accessFor(user), refreshTokens.issue(user));
    }

    /** A new access token for the refresh token in the cookie (rotated as a side effect). */
    @Transactional(noRollbackFor = UnauthorizedException.class)
    public SignedIn refresh(String refreshToken) {
        RefreshTokenService.Refreshed refreshed = refreshTokens.refresh(refreshToken);
        return new SignedIn(accessFor(refreshed.user()), refreshed.newToken());
    }

    @Transactional
    public void logout(String refreshToken) {
        refreshTokens.revoke(refreshToken);
    }

    private AuthResponse accessFor(User user) {
        return new AuthResponse(
                jwtService.generateToken(user.getUsername()),
                UserService.toResponse(user),
                jwtService.expiresInSeconds()
        );
    }
}
