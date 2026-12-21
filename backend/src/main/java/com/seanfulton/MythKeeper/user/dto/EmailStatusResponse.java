package com.seanfulton.MythKeeper.user.dto;

/**
 * The signed-in user's email address.
 *
 * @param available whether this server sends email at all; without it nothing can be confirmed or changed
 * @param newEmail  the address they are changing to, while its code still works; null otherwise
 */
public record EmailStatusResponse(String email, boolean confirmed, boolean available, String newEmail) {}
