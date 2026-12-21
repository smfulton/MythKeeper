package com.seanfulton.MythKeeper.user.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Body for POST /users/me/email. */
public record ChangeEmailRequest(

        @NotBlank(message = "Email is required")
        @Email(message = "Email must be valid")
        @Size(max = 255, message = "Email must be valid")
        String newEmail,

        @NotBlank(message = "Your password is required")
        String password

) {}
