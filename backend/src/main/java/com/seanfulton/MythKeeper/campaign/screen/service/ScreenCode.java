package com.seanfulton.MythKeeper.campaign.screen.service;

/** Reads "Screen CODE" from an Authorization header, of a request or of the WebSocket's CONNECT. */
public final class ScreenCode {

    private static final String PREFIX = "Screen ";

    private ScreenCode() {}

    public static boolean isIn(String authorization) {
        return authorization != null && authorization.startsWith(PREFIX);
    }

    /** "" when there is none, which no screen has. */
    public static String from(String authorization) {
        return isIn(authorization) ? authorization.substring(PREFIX.length()) : "";
    }
}
