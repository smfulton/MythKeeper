package com.seanfulton.MythKeeper.user.controller;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.seanfulton.MythKeeper.common.ratelimit.Limit;
import com.seanfulton.MythKeeper.common.ratelimit.RateLimited;
import com.seanfulton.MythKeeper.notification.dto.ConfirmEmailRequest;
import com.seanfulton.MythKeeper.user.dto.ChangeEmailRequest;
import com.seanfulton.MythKeeper.user.dto.EmailStatusResponse;
import com.seanfulton.MythKeeper.user.service.EmailConfirmationService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@Tag(name = "Users", description = "The signed-in user")
@RestController
@RequestMapping("/api/v1/users/me/email")
@RequiredArgsConstructor
public class EmailController {

    private final EmailConfirmationService emails;

    @Operation(summary = "My email address, whether it is confirmed, and the one I am changing to")
    @GetMapping
    public EmailStatusResponse status(Authentication authentication) {
        return emails.status(authentication.getName());
    }

    @Operation(summary = "Change my email address: sends a code to the new one, which takes over once confirmed. "
            + "Wrong password 400; taken, or no mail server, 409; once a minute and 5 a day, 429")
    @PostMapping
    @RateLimited(Limit.PASSWORD)
    @ResponseStatus(HttpStatus.ACCEPTED)
    public EmailStatusResponse change(@Valid @RequestBody ChangeEmailRequest request, Authentication authentication) {
        emails.requestChange(authentication.getName(), request.password(), request.newEmail());
        return emails.status(authentication.getName());
    }

    @Operation(summary = "Finish the change with the code sent to the new address; tells the old one if it was confirmed")
    @PostMapping("/confirm")
    public EmailStatusResponse confirm(@Valid @RequestBody ConfirmEmailRequest request, Authentication authentication) {
        emails.confirmChange(authentication.getName(), request.code());
        return emails.status(authentication.getName());
    }

    @Operation(summary = "Keep my address after all: the code sent to the new one stops working")
    @DeleteMapping("/change")
    public EmailStatusResponse cancel(Authentication authentication) {
        emails.cancelChange(authentication.getName());
        return emails.status(authentication.getName());
    }
}
