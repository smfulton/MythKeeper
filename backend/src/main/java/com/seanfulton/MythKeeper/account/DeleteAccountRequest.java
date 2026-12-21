package com.seanfulton.MythKeeper.account;

import java.util.Set;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * Body for POST /users/me/delete.
 *
 * @param campaignIds the campaigns the user was told will go too; if that has changed, nothing is deleted
 */
public record DeleteAccountRequest(

        @NotBlank(message = "Your password is required")
        String password,

        @NotNull(message = "Say which campaigns will be deleted")
        Set<String> campaignIds

) {}
