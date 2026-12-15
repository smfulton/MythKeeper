package com.seanfulton.MythKeeper.auth.service;

import java.nio.charset.StandardCharsets;

import com.seanfulton.MythKeeper.common.exception.BadRequestException;

/** Password rules shared by registration and password changes. */
public final class PasswordPolicy {

    public static final int MIN_LENGTH = 8;

    /** BCrypt only uses the first 72 bytes, and Spring's encoder rejects anything longer. */
    public static final int MAX_BYTES = 72;

    private PasswordPolicy() {}

    /** 400 if the password is too long for BCrypt (the minimum length is checked by bean validation). */
    public static void requireWithinMaxLength(String password) {
        if (password != null && password.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            throw new BadRequestException("Password must be at most " + MAX_BYTES + " bytes (about 72 characters)");
        }
    }
}
