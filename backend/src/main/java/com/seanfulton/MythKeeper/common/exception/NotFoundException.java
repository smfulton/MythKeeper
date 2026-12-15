package com.seanfulton.MythKeeper.common.exception;

/** Generic 404 for resources that don't warrant their own exception type. */
public class NotFoundException extends RuntimeException {

    public NotFoundException(String message) {
        super(message);
    }
}
