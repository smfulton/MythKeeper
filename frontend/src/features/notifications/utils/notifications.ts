import { itemPath, livePath, sectionPath } from "../../campaign/utils/campaignPaths";
import type { Notification, NotificationKind } from "../types/notification";

/** What happens at the live table, where the page itself shows it. */
const AT_THE_TABLE: NotificationKind[] = ["HANDOUT_SHOWN", "MENTIONED", "WHISPERED", "YOUR_TURN"];

/** "Thu, Dec 24, 7:00 PM", in the reader's language and time zone (or the given one). */
function when(startsAt: string | null, locale?: string, timeZone?: string): string {
    return startsAt === null ? "" : new Intl.DateTimeFormat(locale, {
        weekday: "short", month: "short", day: "numeric", hour: "numeric", minute: "2-digit", timeZone
    }).format(new Date(startsAt));
}

/** What it says, without the campaign's name. */
export function textOf(notification: Notification, locale?: string, timeZone?: string): string {
    const { kind, title, startsAt, who, text } = notification;
    const date = when(startsAt, locale, timeZone);
    switch (kind) {
        case "SESSION_REMINDER":
            return `Coming up: ${title}, ${date}`;
        case "SESSION_PLANNED":
            return `Planned: ${title}, ${date}. Can you make it?`;
        case "SESSION_MOVED":
            return `New date for ${title}: ${date}. Please answer again.`;
        case "SESSION_CANCELLED":
            return `Cancelled: ${title} on ${date}`;
        case "POLL_OPENED":
            return `Which dates suit you for ${title}?`;
        case "HANDOUT_SHOWN":
            return `You got a handout: ${title}`;
        case "MENTIONED":
            return `${who ?? "Someone"} mentioned you: ${text ?? ""}`;
        case "WHISPERED":
            return `${who ?? "Someone"} whispered to you: ${text ?? ""}`;
        case "YOUR_TURN":
            return `It's ${title}'s turn`;
        case "MEMBER_JOINED":
            return `${who} joined the campaign`;
    }
}

/** Where to see it. */
export function linkOf(notification: Notification): string {
    const campaign = { id: notification.campaignId, name: notification.campaignName };
    switch (notification.kind) {
        case "YOUR_TURN":
            return livePath(campaign);
        case "MENTIONED":
        case "WHISPERED":
            return notification.sessionId === null ? livePath(campaign) : itemPath(campaign, "SESSION", notification.sessionId);
        case "HANDOUT_SHOWN":
            return sectionPath(campaign, "handouts");
        case "MEMBER_JOINED":
            return sectionPath(campaign, "members");
        default:
            return sectionPath(campaign, "schedule");
    }
}

/** The unread ones that the page at this address shows anyway: the live table's own. */
export function seenAt(pathname: string, notifications: Notification[]): string[] {
    const campaignId = /^\/c\/([^/]+)\/[^/]+\/live\/?$/.exec(pathname)?.[1];
    return notifications
        .filter(one => !one.read && one.campaignId === campaignId && one.sessionId === null && AT_THE_TABLE.includes(one.kind))
        .map(one => one.id);
}

/** "just now", "5 min", "3 h" or "2 d" ago. */
export function ago(createdAt: string, now: number): string {
    const minutes = Math.floor((now - new Date(createdAt).getTime()) / 60_000);
    if (minutes < 1) {
        return "just now";
    }
    if (minutes < 60) {
        return `${minutes} min ago`;
    }
    const hours = Math.floor(minutes / 60);
    return hours < 24 ? `${hours} h ago` : `${Math.floor(hours / 24)} d ago`;
}
