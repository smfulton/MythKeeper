package com.seanfulton.MythKeeper.common.exception;

/** The caller is doing something too often; answered with 429. */
public class TooManyRequestsException
        extends RuntimeException {

    public TooManyRequestsException(String message) {
        super(message);
    }

}
