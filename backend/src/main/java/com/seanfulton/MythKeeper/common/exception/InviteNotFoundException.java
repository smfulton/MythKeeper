package com.seanfulton.MythKeeper.common.exception;

public class InviteNotFoundException
        extends RuntimeException {

    public InviteNotFoundException() {
        super("This code is wrong or has expired. Ask your GM for a new one.");
    }
}