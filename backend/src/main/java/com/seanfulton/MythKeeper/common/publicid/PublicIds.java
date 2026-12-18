package com.seanfulton.MythKeeper.common.publicid;

import java.security.SecureRandom;
import java.util.regex.Pattern;

/**
 * Random ids for everything users can see: URLs, API paths, JSON and WebSocket topics. Database
 * numbers stay inside the server, because counting numbers show how many rows exist.
 */
public final class PublicIds {

    /** Letters and digits without the look-alikes 0, O, I and l. V18 uses the same alphabet. */
    static final String ALPHABET = "123456789ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz";

    public static final int LENGTH = 12;

    private static final Pattern VALID = Pattern.compile("[" + ALPHABET + "]{" + LENGTH + "}");

    private static final SecureRandom RANDOM = new SecureRandom();

    private PublicIds() {}

    /** 12 characters, about 70 random bits. */
    public static String newId() {
        char[] id = new char[LENGTH];
        for (int i = 0; i < LENGTH; i++) {
            id[i] = ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length()));
        }
        return new String(id);
    }

    public static boolean isValid(String id) {
        return id != null && VALID.matcher(id).matches();
    }
}
