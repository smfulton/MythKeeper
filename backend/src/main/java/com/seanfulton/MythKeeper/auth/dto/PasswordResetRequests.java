package com.seanfulton.MythKeeper.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class PasswordResetRequests {

    private PasswordResetRequests() {}

    /** Body for POST /auth/password-reset. */
    public record ForgotPasswordRequest(
            @NotBlank(message = "Email is required")
            @Size(max = 255, message = "Email must be 255 characters or fewer")
            String email
    ) {}

    /** Body for POST /auth/password-reset/confirm: the token from the link, and the new password. */
    public record ResetPasswordRequest(
            @NotBlank(message = "The link is incomplete")
            @Size(max = 100, message = "The link is incomplete")
            String token,

            @NotBlank(message = "New password is required")
            @Size(min = 8, message = "New password must be at least 8 characters")
            String newPassword
    ) {}
}
