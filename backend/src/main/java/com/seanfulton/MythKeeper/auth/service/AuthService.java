package com.seanfulton.MythKeeper.auth.service;

import java.util.UUID;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.seanfulton.MythKeeper.auth.dto.AuthResponse;
import com.seanfulton.MythKeeper.auth.dto.LoginRequest;
import com.seanfulton.MythKeeper.auth.dto.RegisterRequest;
import com.seanfulton.MythKeeper.common.exception.ConflictException;
import com.seanfulton.MythKeeper.common.exception.UnauthorizedException;
import com.seanfulton.MythKeeper.monitoring.AdminAccess;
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

    private final LoginThrottle throttle;

    private final AdminAccess admins;

    /** Checked when the username is unknown, so that answer takes as long as a wrong password. */
    private final String dummyHash;

    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            RefreshTokenService refreshTokens,
            LoginThrottle throttle,
            AdminAccess admins
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.refreshTokens = refreshTokens;
        this.throttle = throttle;
        this.admins = admins;
        this.dummyHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    /**
     * What the controller sends back: the body, and the refresh token to put in the cookie
     * (null: leave the cookie as it is).
     */
    public record SignedIn(AuthResponse response, String refreshToken) {}

    public UserResponse register(RegisterRequest request) {
        if (userRepository.existsByUsername(request.username()) || admins.isReserved(request.username())) {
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

    /** {@code address}: where the request came from, for the throttle. {@code userAgent}: names the device. */
    @Transactional
    public SignedIn login(LoginRequest request, String address, String userAgent) {
        throttle.check(request.username(), address);
        User user = userRepository.findByUsername(request.username()).orElse(null);
        boolean passwordMatches = passwordEncoder.matches(
                request.password(), user == null ? dummyHash : user.getPasswordHash());

        if (user == null || !passwordMatches) {
            throttle.failed(request.username(), address);
            throw new UnauthorizedException("Invalid username or password");
        }
        throttle.succeeded(request.username());
        // Only after the password: otherwise anyone could find out that the account exists.
        if (!user.isEnabled()) {
            throw new UnauthorizedException("Account is disabled");
        }

        RefreshTokenService.Issued issued = refreshTokens.issue(user, userAgent);
        return new SignedIn(accessFor(user, issued.signIn()), issued.token());
    }

    /** A new access token for the refresh token in the cookie (rotated as a side effect). */
    @Transactional(noRollbackFor = UnauthorizedException.class)
    public SignedIn refresh(String refreshToken, String userAgent) {
        RefreshTokenService.Refreshed refreshed = refreshTokens.refresh(refreshToken, userAgent);
        return new SignedIn(accessFor(refreshed.user(), refreshed.signIn()), refreshed.newToken());
    }

    @Transactional
    public void logout(String refreshToken) {
        refreshTokens.revoke(refreshToken);
    }

    private AuthResponse accessFor(User user, UUID signIn) {
        return new AuthResponse(
                jwtService.generateToken(user.getUsername(), signIn),
                UserService.toResponse(user),
                jwtService.expiresInSeconds()
        );
    }
}
