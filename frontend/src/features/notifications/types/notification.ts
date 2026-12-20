export type NotificationKind =
    | "SESSION_REMINDER"
    | "SESSION_PLANNED"
    | "SESSION_MOVED"
    | "SESSION_CANCELLED"
    | "POLL_OPENED"
    | "HANDOUT_SHOWN"
    | "MENTIONED"
    | "WHISPERED"
    | "YOUR_TURN"
    | "MEMBER_JOINED";

/** What it is about, as I may see it now. Which fields are set depends on the kind. */
export interface Notification {
    id: string;
    kind: NotificationKind;
    campaignId: string;
    campaignName: string;
    createdAt: string;
    read: boolean;
    /** The session's, poll's or handout's title, or the character whose turn it is. */
    title: string | null;
    startsAt: string | null;
    /** Who wrote or joined. */
    who: string | null;
    /** The start of a chat line. */
    text: string | null;
    /** The session log entry a chat line belongs to, once the live session has ended. */
    sessionId: string | null;
}

export interface NotificationList {
    unread: number;
    /** Newest first. */
    notifications: Notification[];
}

export type NotificationCategory = "REMINDERS" | "SCHEDULE" | "HANDOUTS" | "MENTIONS" | "TURNS" | "MEMBERS";

/** EMAIL: in the app, and by email if it is still unread after a few minutes. */
export type NotificationLevel = "OFF" | "APP" | "EMAIL";

export type NotificationLevels = Record<NotificationCategory, NotificationLevel>;

export interface NotificationSettings {
    /** Whether this server sends email at all. */
    emailAvailable: boolean;
    email: string;
    emailConfirmed: boolean;
    levels: NotificationLevels;
}
