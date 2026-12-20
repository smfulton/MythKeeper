export type Attendance = "YES" | "MAYBE" | "NO";

/** One for every member of the campaign; null until they answer. */
export interface MemberAnswer {
    username: string;
    displayName: string;
    answer: Attendance | null;
}

/** What a planned session and a poll have in common. Times are UTC instants (ISO); show them in local time. */
interface Plan {
    id: string;
    title: string;
    durationMinutes: number;
    place: string | null;
    notes: string | null;
}

export interface PlannedSession extends Plan {
    startsAt: string;
    answers: MemberAnswer[];
}

export interface PollOption {
    id: string;
    startsAt: string;
    answers: MemberAnswer[];
}

export interface SchedulePoll extends Plan {
    /** Soonest first. */
    options: PollOption[];
}

export interface Schedule {
    /** The ones that aren't over yet, soonest first. */
    sessions: PlannedSession[];
    polls: SchedulePoll[];
}

export interface PlanRequest {
    title: string;
    durationMinutes: number;
    place: string;
    notes: string;
}

/** On the dashboard; the answer is my own. */
export interface NextSession {
    id: string;
    campaignId: string;
    campaignName: string;
    title: string;
    startsAt: string;
    durationMinutes: number;
    answer: Attendance | null;
}

export interface PollToAnswer {
    id: string;
    campaignId: string;
    campaignName: string;
    title: string;
}

export const MAX_POLL_DATES = 20;
