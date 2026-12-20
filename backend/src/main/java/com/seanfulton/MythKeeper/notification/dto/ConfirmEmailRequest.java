package com.seanfulton.MythKeeper.notification.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ConfirmEmailRequest(

        @NotBlank(message = "Type in the code from the email")
        @Size(max = 20, message = "That code is not right")
        String code

) {}
