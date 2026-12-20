package com.seanfulton.MythKeeper.notification.entity;

/** How a person hears about a category. */
public enum NotificationLevel {
    OFF,
    /** In the app only: the default. */
    APP,
    /** In the app, and by email if it is still unread after a few minutes. Needs a confirmed address. */
    EMAIL
}
