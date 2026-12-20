package com.seanfulton.MythKeeper.notification.entity;

/** What a person can turn on and off. */
public enum NotificationCategory {
    /** A session is about to start. */
    REMINDERS,
    /** A session was planned, moved or cancelled, or a GM asks for a date. */
    SCHEDULE,
    HANDOUTS,
    /** An @name in the chat, or a whisper. */
    MENTIONS,
    TURNS,
    /** For GMs: someone used an invite code. */
    MEMBERS
}
