package com.seanfulton.MythKeeper.common.exception;

/** 410: the resource existed but is no longer usable (e.g. an expired invite). */
public class GoneException extends RuntimeException {

    public GoneException(String message) {
        super(message);
    }
}
