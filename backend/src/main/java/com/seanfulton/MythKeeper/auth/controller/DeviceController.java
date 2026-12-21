package com.seanfulton.MythKeeper.auth.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.seanfulton.MythKeeper.auth.dto.SignedInDevice;
import com.seanfulton.MythKeeper.auth.security.RefreshCookies;
import com.seanfulton.MythKeeper.auth.service.RefreshTokenService;
import com.seanfulton.MythKeeper.user.entity.User;
import com.seanfulton.MythKeeper.user.service.UserService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;

@Tag(name = "Devices", description = "Where the signed-in user is signed in")
@RestController
@RequestMapping("/api/v1/users/me/devices")
@RequiredArgsConstructor
public class DeviceController {

    private final RefreshTokenService refreshTokens;

    private final RefreshCookies cookies;

    private final UserService userService;

    @Operation(summary = "My signed-in devices: this one first (told by the cookie), then the most recently used")
    @GetMapping
    public List<SignedInDevice> list(
            @CookieValue(name = RefreshCookies.NAME, required = false) String refreshToken,
            Authentication authentication
    ) {
        return refreshTokens.devices(currentUser(authentication), refreshToken);
    }

    @Operation(summary = "Sign one of my devices out, at once. 404 when it isn't signed in")
    @DeleteMapping("/{deviceId}")
    public ResponseEntity<Void> signOut(@PathVariable UUID deviceId, Authentication authentication) {
        refreshTokens.revokeDevice(currentUser(authentication), deviceId);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Sign out everywhere, at once; with keepThis=true, everywhere but on this device")
    @DeleteMapping
    public ResponseEntity<Void> signOutEverywhere(
            @RequestParam(defaultValue = "false") boolean keepThis,
            @CookieValue(name = RefreshCookies.NAME, required = false) String refreshToken,
            Authentication authentication
    ) {
        User user = currentUser(authentication);
        if (keepThis) {
            refreshTokens.revokeOthers(user, refreshToken);
            return ResponseEntity.noContent().build();
        }
        refreshTokens.revokeAll(user);
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, cookies.clear().toString())
                .build();
    }

    private User currentUser(Authentication authentication) {
        return userService.getUserEntityByUsername(authentication.getName());
    }
}
