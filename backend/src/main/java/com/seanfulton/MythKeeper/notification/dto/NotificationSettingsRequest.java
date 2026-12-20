package com.seanfulton.MythKeeper.notification.dto;

import java.util.Map;

import com.seanfulton.MythKeeper.notification.entity.NotificationCategory;
import com.seanfulton.MythKeeper.notification.entity.NotificationLevel;

import jakarta.validation.constraints.NotNull;

/** Categories that are left out stay as they are. */
public record NotificationSettingsRequest(

        @NotNull(message = "Say what to change")
        Map<NotificationCategory, @NotNull(message = "Choose how") NotificationLevel> levels

) {}
