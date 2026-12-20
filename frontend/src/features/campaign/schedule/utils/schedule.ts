import type { Attendance, MemberAnswer } from "../types/schedule";

export const ATTENDANCES: { answer: Attendance; coming: string; suits: string }[] = [
    { answer: "YES", coming: "Coming", suits: "Suits me" },
    { answer: "MAYBE", coming: "Maybe", suits: "If needed" },
    { answer: "NO", coming: "Can't come", suits: "Doesn't suit me" }
];

/** The reader's time zone: "America/New York". Every time is shown, and typed, in it. */
export function zoneName(): string {
    return Intl.DateTimeFormat().resolvedOptions().timeZone.replaceAll("_", " ");
}

/** "Thu, Dec 24, 2026, 7:00 PM – 11:00 PM", in the reader's language and time zone (or the given one). */
export function formatWhen(startsAt: string, durationMinutes: number, locale?: string, timeZone?: string): string {
    const start = new Date(startsAt);
    const end = new Date(start.getTime() + durationMinutes * 60_000);
    return new Intl.DateTimeFormat(locale, {
        weekday: "short", year: "numeric", month: "short", day: "numeric", hour: "numeric", minute: "2-digit", timeZone
    }).formatRange(start, end);
}

/** "today", "tomorrow" or "in 5 days", by the reader's calendar; "now" once it has started. */
export function daysUntil(startsAt: string, now: number): string {
    const start = new Date(startsAt);
    if (start.getTime() <= now) {
        return "now";
    }
    const today = new Date(now);
    const days = Math.round((midnight(start) - midnight(today)) / 86_400_000);
    return days === 0 ? "today" : days === 1 ? "tomorrow" : `in ${days} days`;
}

/** Counts whole days, whatever the clocks do in between. */
function midnight(date: Date): number {
    return Date.UTC(date.getFullYear(), date.getMonth(), date.getDate());
}

/** For a datetime-local input: "2026-12-24T19:00" in the reader's time zone. */
export function toLocalInput(iso: string): string {
    const date = new Date(iso);
    const two = (value: number) => String(value).padStart(2, "0");
    return `${date.getFullYear()}-${two(date.getMonth() + 1)}-${two(date.getDate())}T${two(date.getHours())}:${two(date.getMinutes())}`;
}

/** What was typed there, as an instant; null while it is incomplete. */
export function fromLocalInput(value: string): string | null {
    const date = new Date(value);
    return value === "" || Number.isNaN(date.getTime()) ? null : date.toISOString();
}

/** The members who gave this answer; null: who hasn't answered. */
export function whoAnswered(answers: MemberAnswer[], answer: Attendance | null): string[] {
    return answers.filter(one => one.answer === answer).map(one => one.displayName);
}

/** The whole text as a link, or null when it isn't one (an address, or anything but http). */
export function linkOf(place: string): string | null {
    return /^https?:\/\/\S+$/i.test(place) ? place : null;
}
