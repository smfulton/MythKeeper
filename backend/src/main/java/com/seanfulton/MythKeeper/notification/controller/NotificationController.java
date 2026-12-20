package com.seanfulton.MythKeeper.notification.controller;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.seanfulton.MythKeeper.notification.dto.ConfirmEmailRequest;
import com.seanfulton.MythKeeper.notification.dto.EmailCodeRequest;
import com.seanfulton.MythKeeper.notification.dto.MarkReadRequest;
import com.seanfulton.MythKeeper.notification.dto.NotificationListResponse;
import com.seanfulton.MythKeeper.notification.dto.NotificationSettingsRequest;
import com.seanfulton.MythKeeper.notification.dto.NotificationSettingsResponse;
import com.seanfulton.MythKeeper.notification.service.NotificationService;
import com.seanfulton.MythKeeper.user.entity.User;
import com.seanfulton.MythKeeper.user.service.EmailConfirmationService;
import com.seanfulton.MythKeeper.user.service.UserService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

@Tag(name = "Notifications", description = "The signed-in user's own notifications, and what they want to hear about")
@RestController
@RequestMapping("/api/v1/users/me")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService service;

    private final EmailConfirmationService emailConfirmation;

    private final UserService userService;

    @Operation(summary = "My newest notifications (at most 100) that I may still see, and how many are unread")
    @GetMapping("/notifications")
    public NotificationListResponse list(Authentication authentication) {
        return service.list(user(authentication));
    }

    @Operation(summary = "Mark some of them as read; returns the list")
    @PostMapping("/notifications/read")
    public NotificationListResponse markRead(@Valid @RequestBody MarkReadRequest request, Authentication authentication) {
        return service.markRead(request.ids(), user(authentication));
    }

    @Operation(summary = "What I want to hear about, and how")
    @GetMapping("/notification-settings")
    public NotificationSettingsResponse settings(Authentication authentication) {
        return service.settings(user(authentication));
    }

    @Operation(summary = "Change that, for the categories given. EMAIL needs a confirmed address (409)")
    @PutMapping("/notification-settings")
    public NotificationSettingsResponse change(@Valid @RequestBody NotificationSettingsRequest request, Authentication authentication) {
        return service.change(request.levels(), user(authentication));
    }

    @Operation(summary = "Send a code to my email address, to confirm that it is mine")
    @PostMapping("/email-code")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void sendCode(@Valid @RequestBody EmailCodeRequest request, Authentication authentication) {
        emailConfirmation.sendCode(authentication.getName(), request.timeZone());
    }

    @Operation(summary = "Confirm my email address with that code")
    @PostMapping("/email-code/confirm")
    public NotificationSettingsResponse confirm(@Valid @RequestBody ConfirmEmailRequest request, Authentication authentication) {
        emailConfirmation.confirm(authentication.getName(), request.code());
        return service.settings(user(authentication));
    }

    private User user(Authentication authentication) {
        return userService.getUserEntityByUsername(authentication.getName());
    }
}
