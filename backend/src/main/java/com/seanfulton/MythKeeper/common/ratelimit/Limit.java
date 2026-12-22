package com.seanfulton.MythKeeper.common.ratelimit;

import java.time.Duration;

/**
 * How often one person (or, before signing in, one network address) may do something. Well above what a table
 * does; they are there for scripts and stuck keys. The number can be set as {@code app.rate-limits.<name>}, with 0
 * for no limit.
 */
public enum Limit {

    /** Chat lines, commands and rolls from the sheet, together. */
    CHAT("chat", 20, Duration.ofSeconds(10), "You're sending messages too fast."),

    /** The same over a longer time: nobody keeps up a burst. */
    CHAT_STEADY("chat-steady", 300, Duration.ofMinutes(10), "You're sending messages too fast."),

    /** Strokes, erasing and undoing on maps; quick hatching is a few a second. */
    DRAW("draw", 300, Duration.ofMinutes(1), "You're drawing very fast."),

    /** Whispers, chat lines with an @, and handouts shown again: each can notify people. */
    NOTIFY("notify", 20, Duration.ofMinutes(1), "That notifies people, so only so many a minute."),

    /** Maps, pictures and handouts, with preparing a whole campaign in one evening in mind. */
    UPLOAD("upload", 150, Duration.ofHours(1), "You've uploaded a lot in the last hour."),

    /** What takes the server a while: exports, imports and copies of whole campaigns. */
    HEAVY("heavy", 10, Duration.ofMinutes(10), "You've done that a few times just now."),

    /** Every try counts, also one that works. */
    JOIN("join", 10, Duration.ofMinutes(15), "Too many invite codes tried."),

    /** Opening an invite link, which a whole table may do from one living room. */
    INVITATION("invitation", 60, Duration.ofMinutes(15), "Too many invite links opened."),

    /** Checks of the password by someone already signed in, who may have found the device unlocked. */
    PASSWORD("password", 10, Duration.ofMinutes(15), "Too many tries."),

    /** By address: a whole table may sign up from one living room. */
    REGISTER("register", 20, Duration.ofHours(1), "Too many sign-ups from your network."),

    /** By address. */
    PASSWORD_RESET("password-reset", 20, Duration.ofHours(1), "Too many requests from your network."),

    /** By address: errors that browsers report. */
    CLIENT_ERROR("client-error", 30, Duration.ofMinutes(10), "Too many error reports from your network.");

    final String setting;
    final int max;
    final Duration window;
    final String message;

    Limit(String setting, int max, Duration window, String message) {
        this.setting = "app.rate-limits." + setting;
        this.max = max;
        this.window = window;
        this.message = message;
    }
}
