package com.seanfulton.MythKeeper.auth.controller;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.seanfulton.MythKeeper.auth.dto.PasswordResetRequests.ForgotPasswordRequest;
import com.seanfulton.MythKeeper.auth.dto.PasswordResetRequests.ResetPasswordRequest;
import com.seanfulton.MythKeeper.auth.dto.AuthResponse;
import com.seanfulton.MythKeeper.auth.dto.LoginRequest;
import com.seanfulton.MythKeeper.auth.dto.RegisterRequest;
import com.seanfulton.MythKeeper.auth.security.RefreshCookies;
import com.seanfulton.MythKeeper.auth.service.PasswordResetService;
import com.seanfulton.MythKeeper.auth.service.AuthService;
import com.seanfulton.MythKeeper.auth.service.AuthService.SignedIn;
import com.seanfulton.MythKeeper.auth.service.RefreshTokenService;
import com.seanfulton.MythKeeper.common.ratelimit.Limit;
import com.seanfulton.MythKeeper.common.ratelimit.RateLimited;
import com.seanfulton.MythKeeper.user.dto.UserResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

@Tag(name = "Auth", description = "Register and log in. Log in, then paste the token into Authorize.")
@RestController
@RequestMapping("/api/v1/auth")
// Public endpoint: no JWT needed, so Swagger UI sends no Authorization header here.
@SecurityRequirements
public class AuthController {

    private final AuthService authService;

    private final RefreshCookies cookies;

    private final RefreshTokenService refreshTokens;

    private final PasswordResetService passwordReset;

    public AuthController(AuthService authService, RefreshCookies cookies, RefreshTokenService refreshTokens,
            PasswordResetService passwordReset) {
        this.authService = authService;
        this.cookies = cookies;
        this.refreshTokens = refreshTokens;
        this.passwordReset = passwordReset;
    }

    @PostMapping("/register")
    @RateLimited(Limit.REGISTER)
    public ResponseEntity<UserResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(request));
    }

    @Operation(summary = "Sign in: an access token in the body (expiresIn seconds) and a refresh token in the httpOnly mk_refresh cookie")
    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request, HttpServletRequest http,
            @RequestHeader(name = HttpHeaders.USER_AGENT, required = false) String userAgent) {
        return respond(authService.login(request, http.getRemoteAddr(), userAgent));
    }

    @Operation(summary = "A new access token for the mk_refresh cookie, which is rotated. 401 when the sign-in has expired or was revoked")
    @PostMapping("/refresh")
    public ResponseEntity<AuthResponse> refresh(
            @CookieValue(name = RefreshCookies.NAME, required = false) String refreshToken,
            @RequestHeader(name = HttpHeaders.USER_AGENT, required = false) String userAgent
    ) {
        return respond(authService.refresh(refreshToken, userAgent));
    }

    @Operation(summary = "Sign out: revokes this sign-in's refresh token and clears the cookie")
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@CookieValue(name = RefreshCookies.NAME, required = false) String refreshToken) {
        authService.logout(refreshToken);
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, cookies.clear().toString())
                .build();
    }

    @Operation(summary = "Forgot my password: emails a link to set a new one to the account with this address, if there is one. "
            + "The answer (202) is the same either way; 409 when this server doesn't send email")
    @PostMapping("/password-reset")
    @RateLimited(Limit.PASSWORD_RESET)
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void requestPasswordReset(@Valid @RequestBody ForgotPasswordRequest request) {
        passwordReset.requestLink(request.email());
    }

    @Operation(summary = "Set a new password with the token from the emailed link (once, within 30 minutes). "
            + "Signs out every device; 400 when the link no longer works")
    @PostMapping("/password-reset/confirm")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        passwordReset.reset(request.token(), request.newPassword());
    }

    private ResponseEntity<AuthResponse> respond(SignedIn signedIn) {
        ResponseEntity.BodyBuilder builder = ResponseEntity.ok();
        if (signedIn.refreshToken() != null) {
            builder.header(HttpHeaders.SET_COOKIE, cookies.create(signedIn.refreshToken(), refreshTokens.lifetime()).toString());
        }
        return builder.body(signedIn.response());
    }
}
