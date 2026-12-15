package com.seanfulton.MythKeeper.common.exception;

public class InviteNotFoundException
        extends RuntimeException {

    public InviteNotFoundException() {
        super("Invalid invite code");
    }
}