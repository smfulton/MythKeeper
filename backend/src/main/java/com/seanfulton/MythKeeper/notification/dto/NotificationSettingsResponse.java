package com.seanfulton.MythKeeper.notification.dto;

import java.util.Map;

import com.seanfulton.MythKeeper.notification.entity.NotificationCategory;
import com.seanfulton.MythKeeper.notification.entity.NotificationLevel;

/** The caller's own. {@code emailAvailable}: whether this server sends email at all. */
public record NotificationSettingsResponse(
        boolean emailAvailable,
        String email,
        boolean emailConfirmed,
        Map<NotificationCategory, NotificationLevel> levels
) {}
