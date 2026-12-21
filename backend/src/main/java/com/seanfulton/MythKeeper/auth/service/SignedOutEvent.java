package com.seanfulton.MythKeeper.auth.service;

/** One or more of the user's sign-ins ended; their live connections must not outlive them. */
public record SignedOutEvent(String username) {}
