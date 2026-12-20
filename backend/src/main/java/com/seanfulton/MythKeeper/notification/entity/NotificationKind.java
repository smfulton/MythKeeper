package com.seanfulton.MythKeeper.notification.entity;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * There is none for the X-card or for lines and veils, on purpose: a notification has a time and an order,
 * and those could point at who it was.
 */
@Getter
@RequiredArgsConstructor
public enum NotificationKind {
    SESSION_REMINDER(NotificationCategory.REMINDERS),
    SESSION_PLANNED(NotificationCategory.SCHEDULE),
    SESSION_MOVED(NotificationCategory.SCHEDULE),
    SESSION_CANCELLED(NotificationCategory.SCHEDULE),
    POLL_OPENED(NotificationCategory.SCHEDULE),
    HANDOUT_SHOWN(NotificationCategory.HANDOUTS),
    MENTIONED(NotificationCategory.MENTIONS),
    WHISPERED(NotificationCategory.MENTIONS),
    YOUR_TURN(NotificationCategory.TURNS),
    MEMBER_JOINED(NotificationCategory.MEMBERS);

    private final NotificationCategory category;
}
