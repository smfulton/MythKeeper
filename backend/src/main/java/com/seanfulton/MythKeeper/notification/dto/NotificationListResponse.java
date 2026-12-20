package com.seanfulton.MythKeeper.notification.dto;

import java.util.List;

/** Newest first. */
public record NotificationListResponse(int unread, List<NotificationResponse> notifications) {}
