package com.seanfulton.MythKeeper.common.exception;

/** 400 for requests that pass bean validation but break a business rule. */
public class BadRequestException extends RuntimeException {

    public BadRequestException(String message) {
        super(message);
    }
}
