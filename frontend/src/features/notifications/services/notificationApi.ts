import { api } from "../../../api/client";

import type { NotificationLevels, NotificationList, NotificationSettings } from "../types/notification";

const ME = "/v1/users/me";

export async function getNotifications(): Promise<NotificationList> {
    return (await api.get<NotificationList>(`${ME}/notifications`)).data;
}

/** Returns the list as it is now. */
export async function markRead(ids: string[]): Promise<NotificationList> {
    return (await api.post<NotificationList>(`${ME}/notifications/read`, { ids })).data;
}

export async function getNotificationSettings(): Promise<NotificationSettings> {
    return (await api.get<NotificationSettings>(`${ME}/notification-settings`)).data;
}

/** Categories that are left out stay as they are. */
export async function saveNotificationLevels(levels: Partial<NotificationLevels>): Promise<NotificationSettings> {
    return (await api.put<NotificationSettings>(`${ME}/notification-settings`, { levels })).data;
}

/** Sends a code to my address. The time zone is kept for emails if my account has none yet. */
export async function sendEmailCode(timeZone: string): Promise<void> {
    await api.post(`${ME}/email-code`, { timeZone });
}

export async function confirmEmail(code: string): Promise<NotificationSettings> {
    return (await api.post<NotificationSettings>(`${ME}/email-code/confirm`, { code })).data;
}
