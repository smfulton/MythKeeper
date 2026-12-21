package com.seanfulton.MythKeeper.auth.dto;

import java.time.Instant;
import java.util.UUID;

/**
 * One place the user is signed in.
 *
 * @param id         random, made at sign-in; only good for signing it out
 * @param name       like "Firefox on Windows"; null when unknown
 * @param lastSeenAt when it last renewed its sign-in, which it does every 15 minutes or so while in use
 * @param current    the device asking
 */
public record SignedInDevice(UUID id, String name, Instant signedInAt, Instant lastSeenAt, boolean current) {}
