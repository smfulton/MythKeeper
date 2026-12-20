package com.seanfulton.MythKeeper.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Body for PUT /users/me. The username can't be changed: it is the login and the JWT subject. */
public record UpdateProfileRequest(

        @NotBlank(message = "Display name is required")
        @Size(max = 100, message = "Display name must be 100 characters or fewer")
        String displayName,

        /** Left out: stays as it is. Empty: none. */
        @Size(max = 50, message = "Unknown time zone")
        String timeZone

) {}
