package com.seanfulton.MythKeeper.common.exception;

import com.fasterxml.jackson.annotation.JsonInclude;

/** {@code code}: only for errors of the server itself, to look one up on the status page. */
public record ApiError(
        String message,
        @JsonInclude(JsonInclude.Include.NON_NULL) String code
) {

    public ApiError(String message) {
        this(message, null);
    }
}
